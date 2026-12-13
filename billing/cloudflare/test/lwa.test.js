import test from 'node:test';
import assert from 'node:assert/strict';
import { DatabaseSync } from 'node:sqlite';
import { readFileSync } from 'node:fs';
import { createWorker } from '../src/worker.js';

const origin = 'https://garmentiva-billing-lat.synthetic.workers.dev';
const client = 'amzn1.application-oa2-client.synthetic';
const bearer = 'Atza|synthetic-not-a-real-token';
function fixture(t) {
  const sql = new DatabaseSync(':memory:'); t.after(() => sql.close());
  sql.exec(readFileSync(new URL('../migrations/0001_billing.sql', import.meta.url), 'utf8'));
  const prepare = (query) => ({ bind: (...args) => ({
    first: async () => sql.prepare(query).get(...args) ?? null,
    all: async () => ({ results: sql.prepare(query).all(...args) }),
    run: async () => ({ meta: { changes: sql.prepare(query).run(...args).changes } }),
    execute: () => ({ results: sql.prepare(query).all(...args) }),
  }) });
  const session = { prepare, async batch(statements) {
    sql.exec('BEGIN IMMEDIATE');
    try { const results = statements.map(x => x.execute()); sql.exec('COMMIT'); return results; }
    catch (error) { sql.exec('ROLLBACK'); throw error; }
  } };
  const env = { AUTH_PROVIDER: 'amazon-lwa', BILLING_ENVIRONMENT: 'lat', LWA_CLIENT_ID: client,
    PUBLIC_ORIGIN: origin, DB: { withSession(mode) { assert.equal(mode, 'first-primary'); return session; } } };
  const f = { env, sql, calls: [], body: { iss: 'https://www.amazon.com', aud: client,
    user_id: 'amzn1.account.synthetic', exp: 3500 }, status: 200 };
  const worker = createWorker({ transport: async (url, options) => {
    f.calls.push({ url, options });
    if (url.startsWith('https://appstore-sdk.amazon.com/')) return Response.json(f.receipt);
    return f.response ? f.response() : Response.json(f.body, { status: f.status });
  } });
  f.send = async (path = '/v1/session', body = {}, token = bearer) => {
    const response = await worker.fetch(new Request(env.PUBLIC_ORIGIN + path, { method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + token }, body: JSON.stringify(body) }), env, {});
    return { status: response.status, body: await response.json() };
  };
  f.callback = (query, headers = {}) => worker.fetch(new Request(env.PUBLIC_ORIGIN + '/oauth/amazon/callback?' + query, { headers }), env, {});
  f.worker = worker;
  return f;
}

test('LWA identity requires exact audience and grants no Premium without reviewed binding', async t => {
  const f = fixture(t);
  const session = await f.send();
  assert.equal(session.status, 200); assert.equal(session.body.authenticated, true);
  assert.equal(session.body.environment, 'lat'); assert.equal(session.body.customer, null);
  assert.match(session.body.account, /^[a-f0-9]{64}$/);
  assert.ok(!JSON.stringify(session).includes('amzn1.account.synthetic'));
  assert.equal((await f.send('/v1/entitlement')).body.active, false);
  assert.equal((await f.send('/v1/receipts/verify', { receipt: 'synthetic' })).status, 403);
  assert.ok(f.calls.every(c => c.url.startsWith('https://api.amazon.com/auth/o2/tokeninfo?')));
  assert.equal(new URL(f.calls[0].url).searchParams.get('access_token'), bearer);
  assert.equal(f.calls[0].options.redirect, 'manual');
  assert.equal(f.sql.prepare('SELECT count(*) AS n FROM verified_grants').get().n, 0);
});

test('LWA test deletion uses the authenticated namespace without accepting client-selected ownership', async t => {
  const f = fixture(t);
  const account = `https://www.amazon.com|${client}|${f.body.user_id}`;
  // Derive the exact storage namespace through existing session behavior rather
  // than treating a client-provided account handle as an ownership assertion.
  await f.send();
  const stored = f.sql.prepare("SELECT account FROM request_limits WHERE account<>'$lwa-preauth'").get().account;
  assert.equal(stored, account);
  f.sql.prepare('INSERT INTO customer_bindings VALUES (?,?,?)').run('lat', stored, 'synthetic-customer');
  assert.equal((await f.send('/v1/test-account/delete', { confirmation: 'DELETE_TEST_BILLING_DATA', account })).status, 400);
  assert.equal((await f.send('/v1/test-account/delete', { confirmation: 'DELETE_TEST_BILLING_DATA' }, 'forged')).status, 401);
  assert.equal(f.sql.prepare('SELECT count(*) AS n FROM customer_bindings').get().n, 1);
  assert.deepEqual(await f.send('/v1/test-account/delete', { confirmation: 'DELETE_TEST_BILLING_DATA' }),
    { status: 200, body: { state: 'DELETED', environment: 'lat' } });
  assert.equal(f.sql.prepare('SELECT count(*) AS n FROM customer_bindings').get().n, 0);
  assert.ok(f.calls.every(call => new URL(call.url).origin === 'https://api.amazon.com'));
});

test('default runtime transport preserves the global fetch receiver', async t => {
  const f = fixture(t); const original = globalThis.fetch;
  try {
    globalThis.fetch = function (url, options) {
      assert.equal(this, globalThis);
      assert.equal(new URL(url).origin, 'https://api.amazon.com');
      assert.equal(options.redirect, 'manual');
      return Promise.resolve(Response.json(f.body));
    };
    const response = await createWorker().fetch(new Request(origin + '/v1/session', {
      method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + bearer }, body: '{}',
    }), f.env, {});
    assert.equal(response.status, 200);
    assert.equal((await response.json()).authenticated, true);
  } finally { globalThis.fetch = original; }
});

test('client account handle is stable, issuer-bound and changes with authenticated owner', async t => {
  const f = fixture(t); const first = (await f.send()).body;
  assert.equal((await f.send()).body.account, first.account);
  f.body.user_id = 'amzn1.account.different';
  const different = (await f.send()).body;
  assert.notEqual(different.account, first.account);
  assert.equal(different.customer, null);
  assert.equal((await f.send('/v1/entitlement')).body.active, false);
});
for (const [name, changes] of [
  ['audience', { aud: 'foreign' }], ['issuer', { iss: 'https://foreign.example' }],
  ['expired', { exp: 0 }], ['string expiry', { exp: '3500' }], ['unbounded expiry', { exp: 9999999999 }],
  ['subject', { user_id: '' }], ['provider error', { error: 'invalid_token' }],
]) test(`LWA rejects ${name}`, async t => {
  const f = fixture(t); Object.assign(f.body, changes);
  const result = await f.send(); assert.equal(result.status, 401);
  assert.ok(!JSON.stringify(result).includes(bearer));
});
test('LWA transport errors, redirects, oversized bodies and forged bearer fail closed', async t => {
  const f = fixture(t);
  for (const [response, status] of [[() => { throw new Error('secret URL ' + bearer); }, 503],
    [() => new Response('', { status: 302 }), 503], [() => new Response('x'.repeat(16_385)), 401]]) {
    f.response = response; const result = await f.send(); assert.equal(result.status, status);
    assert.ok(!JSON.stringify(result).includes(bearer));
  }
  const before = f.calls.length; assert.equal((await f.send(undefined, {}, 'forged')).status, 401);
  assert.equal(f.calls.length, before);
});

test('provider outage is retryable without leaking response bodies or credential URLs', async t => {
  const f = fixture(t); f.status = 403; f.body = { secret: bearer };
  assert.deepEqual(await f.send(), { status: 503, body: { state: 'RETRY', reason: 'PROVIDER_HTTP' } });
  f.status = 400;
  assert.deepEqual(await f.send(), { status: 401, body: { state: 'AUTHENTICATION_REQUIRED' } });
});
test('LWA provider/configuration/production switch cannot bypass validation', async t => {
  const f = fixture(t);
  for (const changes of [{ AUTH_PROVIDER: '' }, { LWA_CLIENT_ID: '' }, { PUBLIC_ORIGIN: 'https://foreign.example' }, { BILLING_ENVIRONMENT: 'production' }]) {
    const original = { ...f.env }; Object.assign(f.env, changes);
    assert.equal((await f.send()).status, 503); assert.equal(f.calls.length, 0); Object.assign(f.env, original);
  }
});
test('production LWA requires distinct client, explicit activation and matching host', async t => {
  const f = fixture(t);
  const lat = await f.send();
  const productionClient = 'amzn1.application-oa2-client.synthetic-production';
  Object.assign(f.env, { APP_VARIANT: 'commercial', BILLING_ENVIRONMENT: 'production', PUBLIC_ORIGIN: 'https://garmentiva-billing.synthetic.workers.dev',
    LWA_CLIENT_ID: productionClient, LWA_QA_CLIENT_ID: client });
  assert.equal((await f.send()).status, 503);
  f.env.PRODUCTION_AUTH_READY = 'true';
  assert.equal((await f.send()).status, 401); // A QA-audience token is still not a production identity.
  f.body.aud = productionClient;
  const production = await f.send();
  assert.equal(production.status, 200); assert.equal(production.body.environment, 'production');
  assert.notEqual(production.body.account, lat.body.account);
  assert.equal((await f.send('/v1/entitlement')).body.active, false);
  assert.equal((await f.send('/v1/receipts/verify', { receipt: 'synthetic' })).status, 403);
  assert.ok(f.sql.prepare("SELECT count FROM request_limits WHERE environment='production' AND account='$lwa-preauth'").get().count > 0);
  const response = await f.callback('code=synthetic-code-12345678&state=' + 's'.repeat(32));
  const html = await response.text();
  assert.match(html, /com\.garmentiva\.app:\/\/oauth\/callback/);
  assert.ok(!html.includes('com.garmentiva.app.qa:'));
  f.env.LWA_QA_CLIENT_ID = productionClient;
  assert.equal((await f.send()).status, 503);
});

test('LWA rejects a request on a foreign host before identity-provider work', async t => {
  const f = fixture(t);
  const response = await f.worker.fetch(new Request('https://foreign.example/v1/session', { method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + bearer }, body: '{}' }), f.env, {});
  assert.equal(response.status, 400); assert.equal(f.calls.length, 0);
});

test('production LWA cannot grant from LAT or App Tester receipt markers', async t => {
  const f = fixture(t);
  const productionClient = 'amzn1.application-oa2-client.synthetic-production';
  Object.assign(f.env, { APP_VARIANT: 'commercial', BILLING_ENVIRONMENT: 'production', PUBLIC_ORIGIN: 'https://garmentiva-billing.synthetic.workers.dev',
    LWA_CLIENT_ID: productionClient, LWA_QA_CLIENT_ID: client, PRODUCTION_AUTH_READY: 'true', RVS_SECRET: 'synthetic-not-real' });
  f.body.aud = productionClient;
  f.sql.prepare('INSERT INTO customer_bindings VALUES (?,?,?)').run('production',
    `https://www.amazon.com|${productionClient}|amzn1.account.synthetic`, 'synthetic-customer');
  f.receipt = { receiptId: 'receipt', productId: 'garmentiva_premium_lifetime', productType: 'ENTITLED',
    purchaseDate: 1, cancelDate: null, betaProduct: true, testTransaction: false };
  assert.equal((await f.send('/v1/receipts/verify', { receipt: 'receipt' })).status, 422);
  f.receipt.betaProduct = false; f.receipt.testTransaction = true;
  assert.equal((await f.send('/v1/receipts/verify', { receipt: 'receipt' })).status, 422);
  assert.equal((await f.send('/v1/entitlement')).body.active, false);
  f.receipt.testTransaction = false;
  assert.equal((await f.send('/v1/receipts/verify', { receipt: 'receipt' })).body.state, 'ACTIVE');
});

test('commercial LAT uses main package callback while retaining strict LAT receipt rules', async t => {
  const f = fixture(t);
  const commercialClient = 'amzn1.application-oa2-client.synthetic-commercial';
  Object.assign(f.env, { APP_VARIANT: 'commercial', LWA_CLIENT_ID: commercialClient, LWA_QA_CLIENT_ID: client });
  assert.equal((await f.send()).status, 503);
  f.env.PRODUCTION_AUTH_READY = 'true'; f.body.aud = commercialClient;
  assert.equal((await f.send()).body.environment, 'lat');
  const html = await (await f.callback('code=synthetic-code-12345678&state=' + 's'.repeat(32))).text();
  assert.match(html, /com\.garmentiva\.app:\/\/oauth\/callback/);
  assert.ok(!html.includes('com.garmentiva.app.qa:'));
  f.sql.prepare('INSERT INTO customer_bindings VALUES (?,?,?)').run('lat',
    `https://www.amazon.com|${commercialClient}|amzn1.account.synthetic`, 'synthetic-commercial-customer');
  f.env.RVS_SECRET = 'synthetic-not-real';
  f.receipt = { receiptId: 'receipt', productId: 'garmentiva_premium_lifetime', productType: 'ENTITLED',
    purchaseDate: 1, cancelDate: null, betaProduct: false, testTransaction: false };
  assert.equal((await f.send('/v1/receipts/verify', { receipt: 'receipt' })).status, 422);
  f.receipt.betaProduct = true;
  assert.equal((await f.send('/v1/receipts/verify', { receipt: 'receipt' })).body.state, 'ACTIVE');
});

test('LWA pre-provider pilot throttle stops calls even for otherwise valid tokens', async t => {
  const f = fixture(t); await f.send();
  f.sql.prepare('UPDATE request_limits SET count=300 WHERE account=?').run('$lwa-preauth');
  assert.equal((await f.send()).status, 401); assert.equal(f.calls.length, 1);
});
test('reviewed LWA account still needs RVS verification before durable grant and acknowledgement', async t => {
  const f = fixture(t);
  f.sql.prepare('INSERT INTO customer_bindings VALUES (?,?,?)').run('lat',
    `https://www.amazon.com|${client}|amzn1.account.synthetic`, 'independently-reviewed-iap-customer');
  assert.equal((await f.send('/v1/receipts/verify', { receipt: 'receipt' })).status, 503);
  f.env.RVS_SECRET = 'synthetic-not-real';
  f.receipt = { receiptId: 'receipt', productId: 'garmentiva_premium_lifetime', productType: 'ENTITLED',
    purchaseDate: Date.now() - 1000, cancelDate: null, betaProduct: true, testTransaction: false };
  const session = (await f.send()).body;
  const verified = (await f.send('/v1/receipts/verify', { receipt: 'receipt' })).body;
  assert.equal(verified.state, 'ACTIVE'); assert.equal(verified.account, session.account);
  assert.equal(verified.customer, 'independently-reviewed-iap-customer');
  assert.equal(verified.receipt, 'receipt'); assert.equal(verified.sku, 'garmentiva_premium_lifetime');
  assert.equal((await f.send('/v1/entitlement')).body.active, true);
  assert.equal((await f.send('/v1/fulfilments')).body.receipts.length, 1);
  assert.equal((await f.send('/v1/fulfilments/ack', { receipt: 'receipt' })).body.state, 'CLIENT_REPORTED');
  assert.equal((await f.send('/v1/fulfilments')).body.receipts.length, 0);
});
test('malformed JSON is rejected before spending provider work', async t => {
  const f = fixture(t);
  assert.equal((await f.send(undefined, 'x'.repeat(8193))).status, 400);
  assert.equal(f.calls.length, 0);
});
test('HTTPS relay contains only fixed app link, localized text and no external content', async t => {
  const f = fixture(t); const response = await f.callback('code=synthetic-code-12345678&state=' + 's'.repeat(32), { 'Accept-Language': 'fr-FR' });
  assert.equal(response.status, 200); const html = await response.text();
  assert.match(html, /Revenir à Garmentiva/); assert.match(html, /com\.garmentiva\.app\.qa:\/\/oauth\/callback/);
  assert.equal(response.headers.get('Referrer-Policy'), 'no-referrer');
  assert.match(response.headers.get('Content-Security-Policy'), /default-src 'none'/);
  assert.equal(response.headers.get('Cache-Control'), 'no-store');
  assert.equal(f.calls.length, 0);
  const arabic = await (await f.callback('error=access_denied&state=' + 's'.repeat(32), { 'Accept-Language': 'ar' })).text();
  assert.match(arabic, /dir="rtl"/); assert.ok(!arabic.includes(bearer));
});
test('HTTPS relay rejects duplicate, injected, unsolicited and open-redirect parameters', async t => {
  const f = fixture(t); const base = 'code=synthetic-code-12345678&state=' + 's'.repeat(32);
  for (const query of [base + '&state=other', base + '&redirect_uri=https://evil.example',
    'code=%22%3E%3Cscript%3E&state=' + 's'.repeat(32), 'code=synthetic-code-12345678', base + '&error=denied'])
    assert.equal((await f.callback(query)).status, 400);
});
test('relay return/error copy covers 17 locales with RTL and reliable fallback', async t => {
  const f = fixture(t);
  for (const locale of ['en','fr','es','de','it','pt-BR','nl','pl','ar','hi','ja','ko','zh-Hans','zh-Hant','tr','id','sv']) {
    const headers = { 'Accept-Language': locale };
    const html = await (await f.callback('code=synthetic-code-12345678&state=' + 's'.repeat(32), headers)).text();
    const error = await (await f.callback('code=invalid', headers)).text();
    assert.match(html, /Garmentiva/); assert.ok(error.length > 10);
    if (locale !== 'en') { assert.ok(!html.includes('Return to Garmentiva')); assert.ok(!error.includes('Sign-in could not be verified')); }
    if (locale === 'ar') assert.match(html, /dir="rtl"/);
    if (locale === 'zh-Hant') assert.ok(error.includes('登入'));
  }
  const unknown = await (await f.callback('code=invalid', { 'Accept-Language': 'unknown' })).text();
  assert.match(unknown, /Sign-in could not be verified/);
});
