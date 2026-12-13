import { createRemoteJWKSet, customFetch, jwtVerify } from 'jose';
import { limitedJson } from './http.js';
import { lwaIdentity, lwaConfiguration, amazonCallback, LwaIdentityError } from './lwa.js';

const SKU = 'garmentiva_premium_lifetime';
const FRESHNESS = 300_000;
const keySets = new Map();
const validText = (value) => typeof value === 'string' && value.trim().length > 0 && value.length <= 4096;
const validOutboxId = (value) => validText(value) && !/[\x00-\x1f\x7f]/.test(value);
const reply = (status, body) => Response.json(body, { status, headers: { 'Cache-Control': 'no-store' } });


function configuration(env) {
  if (env.AUTH_PROVIDER === 'amazon-lwa') { lwaConfiguration(env); return; }
  if (env.AUTH_PROVIDER !== 'cloudflare-access') throw new Error('Authentication provider required');
  if (!['sandbox', 'lat', 'production'].includes(env.BILLING_ENVIRONMENT) ||
      !/^https:\/\/[a-z0-9-]+\.cloudflareaccess\.com$/.test(env.ACCESS_ISSUER) ||
      !/^[a-f0-9]{64}$/.test(env.ACCESS_AUD) || !env.DB)
    throw new Error('Unconfigured pilot');
}

function remoteKeySet(issuer) {
  if (!keySets.has(issuer)) {
    if (keySets.size >= 2) keySets.clear();
    keySets.set(issuer, createRemoteJWKSet(new URL(issuer + '/cdn-cgi/access/certs'), {
      timeoutDuration: 5000,
      [customFetch]: (url, options) => fetch(url, { ...options, redirect: 'manual' }),
    }));
  }
  return keySets.get(issuer);
}

async function identity(request, env, ctx, keySet, now) {
  // Runtime-provided Access context is mandatory, not a spoofable request header.
  if (!ctx?.access) throw new Error('Access required');
  const token = request.headers.get('Cf-Access-Jwt-Assertion');
  if (!validText(token) || token.length > 4096) throw new Error('Token required');
  const { payload } = await jwtVerify(token, keySet ?? remoteKeySet(env.ACCESS_ISSUER), {
    issuer: env.ACCESS_ISSUER, audience: env.ACCESS_AUD, algorithms: ['RS256'],
    requiredClaims: ['sub', 'email', 'exp', 'iat', 'nbf'], currentDate: new Date(now),
  });
  if (payload.type !== 'app' || !validText(payload.sub) || !validText(payload.email))
    throw new Error('User identity required');
  // Namespace subjects by issuer AND application. Never use email as ownership.
  return `${env.ACCESS_ISSUER}|${env.ACCESS_AUD}|${payload.sub}`;
}

export function receiptDecision(status, body, receipt, environment, now) {
  if (status === 410) return 'REVOKED';
  if (status !== 200) return [429, 496, 497].includes(status) || status >= 500 ? 'RETRY' : 'REJECTED';
  if (!body || body.receiptId !== receipt || body.productId !== SKU || body.productType !== 'ENTITLED' ||
      typeof body.betaProduct !== 'boolean' || typeof body.testTransaction !== 'boolean' ||
      !Number.isSafeInteger(body.purchaseDate) || body.purchaseDate <= 0 || body.purchaseDate > now ||
      !Object.hasOwn(body, 'cancelDate')) return 'REJECTED';
  if (environment === 'production' && (body.betaProduct || body.testTransaction)) return 'REJECTED';
  if (body.cancelDate !== null)
    return Number.isSafeInteger(body.cancelDate) && body.cancelDate >= 0 ? 'REVOKED' : 'REJECTED';
  if (environment === 'lat' && !body.betaProduct) return 'REJECTED';
  return 'ACTIVE';
}

async function verifyReceipt(env, customer, receipt, now, transport) {
  const prefix = env.BILLING_ENVIRONMENT === 'sandbox' ? 'sandbox/' : '';
  const url = 'https://appstore-sdk.amazon.com/' + prefix + 'version/1.0/verifyReceiptId/developer/' +
    encodeURIComponent(env.RVS_SECRET) + '/user/' + encodeURIComponent(customer) + '/receiptId/' + encodeURIComponent(receipt);
  try {
    // Never follow a redirect with a credential-bearing verification URL.
    const response = await transport(url, { headers: { Accept: 'application/json' }, redirect: 'manual',
      signal: AbortSignal.timeout(10_000) });
    const body = response.status === 200 ? await limitedJson(response.body, 65_536) : null;
    if (response.status !== 200) await response.body?.cancel();
    return receiptDecision(response.status, body, receipt, env.BILLING_ENVIRONMENT, now);
  } catch { return 'RETRY'; } // Never log/return exception URLs containing the secret.
}

async function dispatch(path, body, account, env, now, transport) {
  const mode = env.BILLING_ENVIRONMENT;
  const db = env.DB.withSession('first-primary');
  const stmt = (sql, ...args) => db.prepare(sql).bind(...args);
  const limits = await db.batch([
    stmt(`INSERT INTO request_limits VALUES (?,?,?,1) ON CONFLICT(environment,account) DO UPDATE SET
      count=CASE WHEN request_limits.bucket=excluded.bucket THEN request_limits.count+1 ELSE 1 END,
      bucket=excluded.bucket`, mode, account, Math.floor(now / 60_000)),
    stmt('SELECT count FROM request_limits WHERE environment=? AND account=?', mode, account),
  ]);
  if (limits[1].results[0].count > 30) return reply(429, { state: 'RETRY' });
  if (path === '/v1/test-account/delete') {
    // Test data only. A production retention/deletion policy is not approved.
    if (!['lat', 'sandbox'].includes(mode)) return reply(403, { state: 'TEST_ONLY' });
    if (!body || Array.isArray(body) || Object.keys(body).length !== 1 ||
        body.confirmation !== 'DELETE_TEST_BILLING_DATA') return reply(400, { state: 'CONFIRMATION_REQUIRED' });
    // One primary-session transaction: grant/outbox deletion cannot succeed while
    // leaving ownership intact. In-flight RVS inserts still require this binding.
    await db.batch([
      stmt('DELETE FROM verified_grants WHERE environment=? AND account=?', mode, account),
      stmt('DELETE FROM customer_bindings WHERE environment=? AND account=?', mode, account),
    ]);
    // Keep the minimal rate-limit row so deletion cannot reset the request quota.
    // Its retention cleanup still requires release review; do not promise erasure.
    return reply(200, { state: 'DELETED', environment: mode });
  }
  const binding = await stmt('SELECT customer FROM customer_bindings WHERE environment=? AND account=?', mode, account).first();
  const customer = binding?.customer ?? '';
  // A client may correlate its own authenticated work without receiving the LWA subject.
  const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(account));
  const clientBinding = { account: Array.from(new Uint8Array(digest), x => x.toString(16).padStart(2, '0')).join(''),
    customer: binding?.customer ?? null };
  const fresh = now - FRESHNESS;
  const empty = body && typeof body === 'object' && !Array.isArray(body) && Object.keys(body).length === 0;
  if (path === '/v1/session' && empty) return reply(200, { authenticated: true, environment: mode, ...clientBinding });
  if (path === '/v1/entitlement' && empty) {
    const active = !!await stmt(`SELECT 1 FROM verified_grants WHERE environment=? AND account=? AND customer=?
      AND sku=? AND state='ACTIVE' AND verified_at>=? AND verified_at<=?
      AND EXISTS(SELECT 1 FROM customer_bindings WHERE environment=? AND account=? AND customer=?) LIMIT 1`,
    mode, account, customer, SKU, fresh, now, mode, account, customer).first();
    return reply(200, { environment: mode, active: !!binding && active, ...clientBinding });
  }
  if (path === '/v1/fulfilments') {
    const pageRequest = body && typeof body === 'object' && !Array.isArray(body) &&
      Object.keys(body).length === 1 && Object.hasOwn(body, 'after') && validOutboxId(body.after);
    if (!empty && !pageRequest) return reply(400, { state: 'INVALID_REQUEST' });
    const after = empty ? '' : body.after;
    // Pending rows are recovery hints, including stale rows. Every recovered
    // receipt must pass fresh RVS verification before delivery/acknowledgement.
    // One row per page bounds JSON below the Android 64 KiB response budget even
    // with a repeated receipt cursor and maximum UTF-8 identifiers. Reject control
    // characters to match the Android journal contract. Read one lookahead.
    if (binding && !validOutboxId(customer)) return reply(503, { state: 'RETRY' });
    const rows = binding ? await stmt(`SELECT receipt,sku FROM verified_grants WHERE environment=? AND account=? AND customer=?
      AND state='ACTIVE' AND acknowledgement='PENDING' AND receipt>?
      AND EXISTS(SELECT 1 FROM customer_bindings WHERE environment=? AND account=? AND customer=?)
      ORDER BY receipt COLLATE BINARY LIMIT 2`,
    mode, account, customer, after, mode, account, customer).all() : { results: [] };
    const page = rows.results.slice(0, 1);
    if (page.some(row => !validOutboxId(row.receipt) || row.sku !== SKU)) return reply(503, { state: 'RETRY' });
    const response = { environment: mode, receipts: page, next: rows.results.length > 1 ? page[0].receipt : null,
      requires_verification: true, ...clientBinding };
    // JSON also escapes malformed lone surrogates. Enforce the wire budget rather
    // than relying on a character-count estimate for unusual stored identifiers.
    if (new TextEncoder().encode(JSON.stringify(response)).byteLength > 65_536)
      return reply(503, { state: 'RETRY' });
    return reply(200, response);
  }
  if (!['/v1/receipts/verify', '/v1/fulfilments/ack'].includes(path)) return reply(404, { state: 'NOT_FOUND' });
  if (!body || Array.isArray(body) || Object.keys(body).length !== 1 || !validText(body.receipt))
    return reply(400, { state: 'INVALID_REQUEST' });
  if (!binding) return reply(403, { state: 'CUSTOMER_BINDING_REQUIRED' });
  if (path.endsWith('/ack')) {
    const result = await stmt(`UPDATE verified_grants SET acknowledgement='CLIENT_REPORTED'
      WHERE environment=? AND account=? AND customer=? AND receipt=? AND state='ACTIVE' AND verified_at>=? AND verified_at<=?
      AND EXISTS(SELECT 1 FROM customer_bindings WHERE environment=? AND account=? AND customer=?)`,
    mode, account, customer, body.receipt, fresh, now, mode, account, customer).run();
    return result.meta.changes === 1 ? reply(200, { state: 'CLIENT_REPORTED' }) : reply(409, { state: 'REVERIFY_REQUIRED' });
  }
  if (!validText(env.RVS_SECRET)) return reply(503, { state: 'VERIFICATION_UNAVAILABLE' });
  const state = await verifyReceipt(env, customer, body.receipt, now, transport);
  if (!['ACTIVE', 'REVOKED'].includes(state)) return reply(state === 'RETRY' ? 503 : 422, { state });
  const result = await db.batch([
    stmt(`INSERT INTO verified_grants(environment,receipt,account,customer,sku,state,verified_at,acknowledgement)
      SELECT ?,?,?,?,?,?,?,? FROM customer_bindings WHERE environment=? AND account=? AND customer=?
      ON CONFLICT(environment,receipt) DO UPDATE SET
        state=CASE WHEN verified_grants.state='REVOKED' THEN 'REVOKED' ELSE excluded.state END,
        verified_at=excluded.verified_at,
        acknowledgement=CASE WHEN verified_grants.state='REVOKED' OR excluded.state='REVOKED'
          THEN 'CANCELLED' ELSE verified_grants.acknowledgement END
      WHERE verified_grants.account=excluded.account AND verified_grants.customer=excluded.customer AND verified_grants.sku=excluded.sku`,
    mode, body.receipt, account, customer, SKU, state, now, state === 'ACTIVE' ? 'PENDING' : 'CANCELLED', mode, account, customer),
    stmt(`SELECT state,acknowledgement FROM verified_grants WHERE environment=? AND receipt=? AND account=? AND customer=?
      AND EXISTS(SELECT 1 FROM customer_bindings WHERE environment=? AND account=? AND customer=?)`,
    mode, body.receipt, account, customer, mode, account, customer),
  ]);
  const stored = result[1].results[0];
  if (!stored) return reply(409, { state: 'REJECTED' });
  return reply(200, { state: stored.state, environment: mode, ...clientBinding, receipt: body.receipt, sku: SKU,
    fulfilment_pending: stored.state === 'ACTIVE' && stored.acknowledgement === 'PENDING' });
}

// Injection is code-only for synthetic tests. No HTTP/env switch can bypass auth/RVS.
export function createWorker({ keySet, transport = (url, options) => globalThis.fetch(url, options), now = Date.now } = {}) {
  return {
    async fetch(request, env, ctx) {
      try {
        configuration(env);
        if (env.AUTH_PROVIDER === 'amazon-lwa' && new URL(request.url).origin !== env.PUBLIC_ORIGIN)
          return reply(400, { state: 'INVALID_REQUEST' });
        if (env.AUTH_PROVIDER === 'amazon-lwa' && new URL(request.url).pathname === '/oauth/amazon/callback') return amazonCallback(request, env);
        if (request.method !== 'POST') return reply(405, { state: 'POST_REQUIRED' });
        const time = now();
        if (request.headers.get('Content-Type')?.split(';')[0] !== 'application/json')
          return reply(400, { state: 'INVALID_REQUEST' });
        let body;
        try { body = await limitedJson(request.body, 8192); }
        catch { return reply(400, { state: 'INVALID_REQUEST' }); }
        let account;
        try { account = env.AUTH_PROVIDER === 'amazon-lwa'
          ? await lwaIdentity(request, env, time, transport)
          : await identity(request, env, ctx, keySet, time); }
        catch (error) {
          if (error instanceof LwaIdentityError) return reply(503, { state: 'RETRY', reason: error.reason });
          return reply(401, { state: 'AUTHENTICATION_REQUIRED' });
        }
        return await dispatch(new URL(request.url).pathname, body, account, env, time, transport);
      } catch { return reply(503, { state: 'RETRY' }); }
    },
  };
}

export default createWorker();
