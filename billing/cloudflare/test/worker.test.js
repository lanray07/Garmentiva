// Real signed synthetic JWTs + SQLite-backed D1 API shim. No hosted D1/RVS call.
import test from 'node:test';
import assert from 'node:assert/strict';
import { DatabaseSync } from 'node:sqlite';
import { readFileSync } from 'node:fs';
import { createLocalJWKSet, exportJWK, generateKeyPair, SignJWT } from 'jose';
import { createWorker, receiptDecision } from '../src/worker.js';

const keys = await generateKeyPair('RS256');
const publicKey = await exportJWK(keys.publicKey);
const keySet = createLocalJWKSet({ keys: [{ ...publicKey, kid: 'synthetic', alg: 'RS256' }] });
const NOW = Date.UTC(2026, 11, 12);
const ISSUER = 'https://garmentiva-test.cloudflareaccess.com';
const AUD = 'a'.repeat(64);
const SKU = 'garmentiva_premium_lifetime';
const principal = (sub) => `${ISSUER}|${AUD}|${sub}`;

async function token(sub = 'account', changes = {}) {
  return new SignJWT({ sub, email: 'synthetic@example.invalid', type: 'app', iss: ISSUER,
    aud: [AUD], iat: NOW / 1000 - 5, nbf: NOW / 1000 - 5, exp: NOW / 1000 + 60, ...changes })
    .setProtectedHeader({ alg: 'RS256', kid: 'synthetic' }).sign(keys.privateKey);
}

// Actual SQLite transaction rollback/constraints execute each production query.
function d1(sqlite) {
  const prepare = (sql) => ({ bind: (...args) => ({
    async first() { return sqlite.prepare(sql).get(...args) ?? null; },
    async all() { return { results: sqlite.prepare(sql).all(...args) }; },
    async run() { const result = sqlite.prepare(sql).run(...args); return { meta: { changes: result.changes } }; },
    execute() { return { results: sqlite.prepare(sql).all(...args) }; },
  }) });
  const session = { prepare, async batch(statements) {
    sqlite.exec('BEGIN IMMEDIATE');
    try { const results = statements.map((s) => s.execute()); sqlite.exec('COMMIT'); return results; }
    catch (error) { sqlite.exec('ROLLBACK'); throw error; }
  } };
  return { withSession(value) { assert.equal(value, 'first-primary'); return session; } };
}

async function fixture(t) {
  const sqlite = new DatabaseSync(':memory:');
  t.after(() => sqlite.close());
  sqlite.exec(readFileSync(new URL('../migrations/0001_billing.sql', import.meta.url), 'utf8'));
  const state = {
    now: NOW,
    body: { receiptId: 'receipt', productId: SKU, productType: 'ENTITLED', purchaseDate: NOW - 1000,
      cancelDate: null, betaProduct: true, testTransaction: false },
    status: 200, calls: [], sqlite,
  };
  const env = { AUTH_PROVIDER: 'cloudflare-access', BILLING_ENVIRONMENT: 'lat', ACCESS_ISSUER: ISSUER, ACCESS_AUD: AUD,
    RVS_SECRET: 'synthetic-never-real', DB: d1(sqlite) };
  const worker = createWorker({ keySet, now: () => state.now, transport: async (url, options) => {
    state.calls.push({ url, options });
    return state.response ? state.response() : Response.json(state.body, { status: state.status });
  } });
  state.bind = (sub, customer) => sqlite.prepare('INSERT INTO customer_bindings VALUES (?,?,?)')
    .run(env.BILLING_ENVIRONMENT, principal(sub), customer);
  state.bind('account', 'amazon-customer');
  const validToken = await token();
  state.send = async (path = '/v1/receipts/verify', body = { receipt: 'receipt' }, options = {}) => {
    const request = new Request('https://billing.example.invalid' + path, { method: options.method ?? 'POST',
      headers: { 'Content-Type': 'application/json', 'Cf-Access-Jwt-Assertion': options.token ?? validToken },
      body: options.method === 'GET' ? undefined : JSON.stringify(body) });
    const response = await worker.fetch(request, env, options.context ?? { access: {} });
    assert.equal(response.headers.get('Cache-Control'), 'no-store');
    return { status: response.status, body: await response.json() };
  };
  state.env = env;
  return state;
}

test('verified LAT grant, persistent pending outbox and idempotent client acknowledgement', async (t) => {
  const f = await fixture(t);
  assert.equal((await f.send()).body.fulfilment_pending, true);
  assert.equal((await f.send('/v1/entitlement', {})).body.active, true);
  assert.deepEqual((await f.send('/v1/fulfilments', {})).body.receipts, [{ receipt: 'receipt', sku: SKU }]);
  for (let i = 0; i < 2; i++) assert.equal((await f.send('/v1/fulfilments/ack')).body.state, 'CLIENT_REPORTED');
  assert.deepEqual((await f.send('/v1/fulfilments', {})).body.receipts, []);
  assert.equal((await f.send()).body.fulfilment_pending, false);
  assert.ok(!f.calls[0].url.includes('/sandbox/'));
  assert.equal(f.calls[0].options.redirect, 'manual');
});

for (const [name, claims] of [
  ['issuer', { iss: 'https://foreign.cloudflareaccess.com' }],
  ['audience', { aud: 'other' }], ['expiry', { exp: NOW / 1000 - 1 }],
  ['not-before', { nbf: NOW / 1000 + 30 }], ['service identity', { sub: '', email: '' }],
]) test(`rejects invalid ${name} before RVS`, async (t) => {
  const f = await fixture(t);
  assert.equal((await f.send(undefined, undefined, { token: await token('account', claims) })).status, 401);
  assert.equal(f.calls.length, 0);
});

test('requires runtime Access context and cryptographically valid JWT', async (t) => {
  const f = await fixture(t);
  assert.equal((await f.send(undefined, undefined, { context: {} })).status, 401);
  const jwt = await token();
  const parts = jwt.split('.');
  parts[1] = Buffer.from(JSON.stringify({ sub: 'attacker', exp: NOW / 1000 + 600 })).toString('base64url');
  assert.equal((await f.send(undefined, undefined, { token: parts.join('.') })).status, 401);
  assert.equal(f.calls.length, 0);
});

test('unbound account and client-selected customer cannot claim', async (t) => {
  const f = await fixture(t);
  assert.equal((await f.send(undefined, undefined, { token: await token('unbound') })).status, 403);
  assert.equal((await f.send(undefined, { receipt: 'receipt', customer: 'forged' })).status, 400);
  assert.equal(f.calls.length, 0);
});

test('receipt cannot move to a second reviewed account', async (t) => {
  const f = await fixture(t);
  await f.send(); f.bind('other', 'other-customer');
  assert.equal((await f.send(undefined, undefined, { token: await token('other') })).status, 409);
  assert.equal((await f.send('/v1/entitlement', {}, { token: await token('other') })).body.active, false);
});

test('revocation tombstone cancels outbox and survives delayed success', async (t) => {
  const f = await fixture(t);
  await f.send(); f.body.cancelDate = NOW - 100;
  assert.equal((await f.send()).body.state, 'REVOKED');
  assert.equal((await f.send('/v1/entitlement', {})).body.active, false);
  assert.equal((await f.send('/v1/fulfilments/ack')).status, 409);
  f.body.cancelDate = null;
  assert.equal((await f.send()).body.state, 'REVOKED');
});

test('stale grants cannot authorize access or fulfilment', async (t) => {
  const f = await fixture(t); await f.send(); f.now += 300_001;
  const freshToken = await token('account', { exp: f.now / 1000 + 60 });
  const options = { token: freshToken };
  assert.equal((await f.send('/v1/entitlement', {}, options)).body.active, false);
  // Stale pending work remains discoverable, but is only a re-verification hint.
  const recovery = (await f.send('/v1/fulfilments', {}, options)).body;
  assert.deepEqual(recovery.receipts, [{ receipt: 'receipt', sku: SKU }]);
  assert.equal(recovery.requires_verification, true);
  assert.equal((await f.send('/v1/fulfilments/ack', undefined, options)).status, 409);
});

test('future-dated stored grants cannot authorize access or acknowledgement', async (t) => {
  const f = await fixture(t); await f.send();
  f.sqlite.prepare('UPDATE verified_grants SET verified_at=?').run(NOW + 1);
  assert.equal((await f.send('/v1/entitlement', {})).body.active, false);
  assert.equal((await f.send('/v1/fulfilments/ack')).status, 409);
  // Recovery is a hint, never a grant. Actual re-verification repairs freshness.
  assert.equal((await f.send('/v1/fulfilments', {})).body.requires_verification, true);
  assert.equal((await f.send()).body.state, 'ACTIVE');
  assert.equal((await f.send('/v1/entitlement', {})).body.active, true);
});

test('an in-flight successful RVS response cannot undo a newer revocation', async (t) => {
  const f = await fixture(t);
  let release, observed;
  const started = new Promise(resolve => { observed = resolve; });
  const oldBody = structuredClone(f.body);
  f.response = () => { observed(); return new Promise(resolve => { release = resolve; }); };
  const delayed = f.send();
  await started;
  delete f.response;
  f.body.cancelDate = NOW - 100;
  assert.equal((await f.send()).body.state, 'REVOKED');
  release(Response.json(oldBody));
  assert.equal((await delayed).body.state, 'REVOKED');
  assert.equal((await f.send('/v1/entitlement', {})).body.active, false);
  assert.equal((await f.send('/v1/fulfilments/ack')).status, 409);
  assert.deepEqual((await f.send('/v1/fulfilments', {})).body.receipts, []);
});

test('outbox recovery is bounded, ordered and isolated by account and cursor', async (t) => {
  const f = await fixture(t);
  for (const receipt of ['c', 'a', 'b']) {
    f.body.receiptId = receipt;
    assert.equal((await f.send(undefined, { receipt })).status, 200);
  }
  f.bind('other', 'other-customer');
  const other = await f.send('/v1/fulfilments', {}, { token: await token('other') });
  assert.deepEqual(other.body.receipts, []); assert.equal(other.body.next, null);
  let after;
  const found = [];
  for (let i = 0; i < 3; i++) {
    const page = (await f.send('/v1/fulfilments', after ? { after } : {})).body;
    assert.equal(page.requires_verification, true);
    assert.equal(page.receipts.length, 1);
    found.push(page.receipts[0].receipt);
    after = page.next;
  }
  assert.deepEqual(found, ['a', 'b', 'c']); assert.equal(after, null);
  assert.deepEqual((await f.send('/v1/fulfilments', { after: 'z' })).body.receipts, []);
  assert.equal(f.sqlite.prepare("SELECT count(*) AS n FROM verified_grants WHERE acknowledgement='PENDING'").get().n, 3);
  assert.equal(f.calls.length, 3); // Listing recovery hints never calls RVS or acknowledges.
});

test('outbox rejects malformed cursors and hides revoked or acknowledged work', async (t) => {
  const f = await fixture(t); await f.send();
  for (const body of [{ after: '' }, { after: null }, { after: 1 }, { after: 'x\n' }, { after: 'x', customer: 'forged' }, []])
    assert.equal((await f.send('/v1/fulfilments', body)).status, 400);
  f.body.cancelDate = NOW - 1; await f.send();
  const page = (await f.send('/v1/fulfilments', {})).body;
  assert.deepEqual(page.receipts, []); assert.equal(page.next, null);
  assert.equal((await f.send('/v1/fulfilments', {}, { token: await token('unbound') })).body.customer, null);
});

test('maximum escaped identifiers fit the bounded outbox response budget', async (t) => {
  const f = await fixture(t);
  f.sqlite.exec('DELETE FROM customer_bindings');
  const customer = '"'.repeat(4095) + 'x';
  f.bind('account', customer);
  for (const suffix of ['a', 'b']) f.sqlite.prepare('INSERT INTO verified_grants VALUES (?,?,?,?,?,?,?,?)')
    .run('lat', '\\'.repeat(4095) + suffix, principal('account'), customer, SKU, 'ACTIVE', NOW, 'PENDING');
  const page = (await f.send('/v1/fulfilments', {})).body;
  assert.equal(page.receipts.length, 1);
  assert.equal(page.next, page.receipts[0].receipt);
  assert.ok(Buffer.byteLength(JSON.stringify(page)) < 65_536);
});

test('corrupt outbox identifiers fail without exporting malformed recovery work', async (t) => {
  const f = await fixture(t);
  f.sqlite.prepare('INSERT INTO verified_grants VALUES (?,?,?,?,?,?,?,?)')
    .run('lat', 'invalid\nreceipt', principal('account'), 'amazon-customer', SKU, 'ACTIVE', NOW, 'PENDING');
  assert.deepEqual(await f.send('/v1/fulfilments', {}), { status: 503, body: { state: 'RETRY' } });
});

test('outbox enforces its encoded byte budget for unusual stored Unicode', async (t) => {
  const f = await fixture(t);
  f.sqlite.exec('DELETE FROM customer_bindings');
  // SQLite normalizes lone surrogates, so use valid BMP characters for the
  // real stored query and confirm actual wire bytes including repeated cursor.
  const customer = '\u4e00'.repeat(4096);
  f.bind('account', customer);
  for (const suffix of ['a', 'b']) f.sqlite.prepare('INSERT INTO verified_grants VALUES (?,?,?,?,?,?,?,?)')
    .run('lat', '\u4e01'.repeat(4095) + suffix, principal('account'), customer, SKU, 'ACTIVE', NOW, 'PENDING');
  const result = await f.send('/v1/fulfilments', {});
  assert.equal(result.status, 200);
  assert.equal(result.body.receipts.length, 1);
  assert.equal(result.body.next, result.body.receipts[0].receipt);
  assert.ok(Buffer.byteLength(JSON.stringify(result.body)) <= 65_536);
});

test('failed storage commit never grants access', async (t) => {
  const f = await fixture(t);
  f.sqlite.exec("CREATE TRIGGER fail_commit BEFORE INSERT ON verified_grants BEGIN SELECT RAISE(ABORT,'synthetic'); END");
  assert.equal((await f.send()).status, 503);
  assert.equal((await f.send('/v1/entitlement', {})).body.active, false);
  assert.deepEqual((await f.send('/v1/fulfilments', {})).body.receipts, []);
});

test('binding removed during verification cannot receive a late grant', async (t) => {
  const f = await fixture(t);
  f.response = () => { f.sqlite.exec('DELETE FROM customer_bindings'); return Response.json(f.body); };
  assert.equal((await f.send()).status, 409);
  assert.equal(f.sqlite.prepare('SELECT count(*) AS count FROM verified_grants').get().count, 0);
});

test('rate limit is persisted and bindings immutable', async (t) => {
  const f = await fixture(t);
  for (let i = 0; i < 30; i++) assert.equal((await f.send('/v1/entitlement', {})).status, 200);
  assert.equal((await f.send('/v1/entitlement', {})).status, 429);
  assert.throws(() => f.sqlite.exec("UPDATE customer_bindings SET customer='other'"));
});

test('sandbox uses sandbox endpoint; production and LAT test markers isolated', async (t) => {
  const f = await fixture(t);
  f.body.betaProduct = false;
  assert.equal((await f.send()).status, 422);
  f.env.BILLING_ENVIRONMENT = 'sandbox'; f.bind('account', 'amazon-customer');
  assert.equal((await f.send()).body.state, 'ACTIVE');
  assert.ok(f.calls.at(-1).url.includes('/sandbox/'));
  f.env.BILLING_ENVIRONMENT = 'production'; f.bind('account', 'amazon-customer'); f.body.betaProduct = true;
  assert.equal((await f.send()).status, 422);
});

test('transport errors are redacted and never grant', async (t) => {
  const f = await fixture(t);
  f.response = () => { throw new Error('https://example.invalid/synthetic-never-real'); };
  const result = await f.send();
  assert.equal(result.status, 503);
  assert.equal(JSON.stringify(result).includes('synthetic-never-real'), false);
  assert.equal((await f.send('/v1/entitlement', {})).body.active, false);
});

test('unconfigured Worker and oversized requests fail closed', async (t) => {
  const f = await fixture(t);
  assert.equal((await f.send(undefined, { receipt: 'r'.repeat(9000) })).status, 400);
  assert.equal((await f.send(undefined, undefined, { method: 'GET' })).status, 405);
  f.env.ACCESS_AUD = 'UNCONFIGURED';
  assert.equal((await f.send()).status, 503);
  assert.equal(f.calls.length, 0);
});

test('authenticated session is separate from purchases and does not need an RVS secret', async (t) => {
  const f = await fixture(t);
  delete f.env.RVS_SECRET;
  const session = (await f.send('/v1/session', {})).body;
  assert.equal(session.authenticated, true); assert.equal(session.environment, 'lat');
  assert.match(session.account, /^[a-f0-9]{64}$/);
  assert.equal((await f.send()).status, 503);
  assert.equal((await f.send('/v1/entitlement', {})).body.active, false);
  assert.equal(f.calls.length, 0);
});

test('malformed dates, product identities and missing cancellation state fail closed', () => {
  const valid = { receiptId: 'r', productId: SKU, productType: 'ENTITLED', purchaseDate: NOW - 100,
    cancelDate: null, betaProduct: true, testTransaction: false };
  for (const patch of [{ purchaseDate: NOW + 1 }, { purchaseDate: true }, { productId: 'other' },
    { betaProduct: 'true' }, { cancelDate: -1 }])
    assert.equal(receiptDecision(200, { ...valid, ...patch }, 'r', 'lat', NOW), 'REJECTED');
  delete valid.cancelDate;
  assert.equal(receiptDecision(200, valid, 'r', 'lat', NOW), 'REJECTED');
});

test('confirmed test deletion is atomic, idempotent and isolates other owners and environments', async t => {
  const f = await fixture(t); await f.send();
  f.bind('other', 'other-customer');
  f.sqlite.prepare('INSERT INTO customer_bindings VALUES (?,?,?)').run('production', principal('account'), 'production-customer');
  f.sqlite.prepare('INSERT INTO verified_grants VALUES (?,?,?,?,?,?,?,?)')
    .run('lat', 'foreign', principal('other'), 'other-customer', SKU, 'ACTIVE', NOW, 'PENDING');
  const body = { confirmation: 'DELETE_TEST_BILLING_DATA' };
  for (let i = 0; i < 2; i++) assert.deepEqual(await f.send('/v1/test-account/delete', body),
    { status: 200, body: { state: 'DELETED', environment: 'lat' } });
  assert.equal(f.sqlite.prepare('SELECT count(*) AS n FROM verified_grants WHERE account=?').get(principal('account')).n, 0);
  assert.equal(f.sqlite.prepare('SELECT count(*) AS n FROM verified_grants').get().n, 1);
  assert.equal(f.sqlite.prepare('SELECT count(*) AS n FROM customer_bindings').get().n, 2);
  assert.equal(f.sqlite.prepare('SELECT count FROM request_limits WHERE environment=? AND account=?').get('lat', principal('account')).count, 3);
  assert.equal((await f.send('/v1/entitlement', {})).body.active, false);
  assert.equal((await f.send('/v1/session', {})).body.customer, null);
  assert.equal((await f.send()).status, 403);
  assert.equal(f.calls.length, 1);
});

test('test deletion requires authentication and exact confirmation; production is refused', async t => {
  const f = await fixture(t);
  const path = '/v1/test-account/delete';
  assert.equal((await f.send(path, { confirmation: 'DELETE_TEST_BILLING_DATA' }, { token: 'forged' })).status, 401);
  for (const body of [{}, [], null, { confirmation: true }, { confirmation: 'DELETE_TEST_BILLING_DATA', account: principal('other') }])
    assert.equal((await f.send(path, body)).status, 400);
  assert.equal(f.sqlite.prepare('SELECT count(*) AS n FROM customer_bindings').get().n, 1);
  f.env.BILLING_ENVIRONMENT = 'production';
  assert.deepEqual(await f.send(path, { confirmation: 'DELETE_TEST_BILLING_DATA' }),
    { status: 403, body: { state: 'TEST_ONLY' } });
  assert.equal(f.calls.length, 0);
});

test('failed test deletion rolls back grants and binding together', async t => {
  const f = await fixture(t); await f.send();
  f.sqlite.exec("CREATE TRIGGER fail_delete BEFORE DELETE ON customer_bindings BEGIN SELECT RAISE(ABORT,'synthetic'); END");
  assert.equal((await f.send('/v1/test-account/delete', { confirmation: 'DELETE_TEST_BILLING_DATA' })).status, 503);
  assert.equal((await f.send('/v1/entitlement', {})).body.active, true);
  assert.equal((await f.send('/v1/fulfilments', {})).body.receipts.length, 1);
});

test('late RVS success cannot resurrect a deleted test account or grant', async t => {
  const f = await fixture(t);
  let release, observed;
  const started = new Promise(resolve => { observed = resolve; });
  const original = structuredClone(f.body);
  f.response = () => { observed(); return new Promise(resolve => { release = resolve; }); };
  const delayed = f.send(); await started;
  assert.equal((await f.send('/v1/test-account/delete', { confirmation: 'DELETE_TEST_BILLING_DATA' })).status, 200);
  release(Response.json(original));
  assert.equal((await delayed).status, 409);
  assert.equal(f.sqlite.prepare('SELECT count(*) AS n FROM verified_grants').get().n, 0);
  assert.equal(f.sqlite.prepare('SELECT count(*) AS n FROM customer_bindings').get().n, 0);
});
