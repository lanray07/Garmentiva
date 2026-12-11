"""Server-only pilot boundary. Not deployed or wired into the Android purchase UI.

The identity provider authenticates an app account, NOT an Amazon customer. Customer
bindings are provisioned separately by a trusted operator after ownership review.
No HTTP route creates bindings. Never treat an LWA subject as an IAP customer ID.
"""
import json
import os
import re
import uuid
from contextlib import contextmanager
import sqlite3
import time
from urllib.parse import urlsplit
from urllib.request import Request, build_opener

from amazon_receipts import NoRedirect, RvsClient, ReceiptDecision


class AuthenticationUnavailable(Exception):
    pass


class UserInfoAuthentication:
    """Online validation by a pinned HTTPS OIDC userinfo endpoint, on every request.

    No unverified JWT decoding, redirects, caller-selected issuer, or token logging.
    An identity provider must explicitly document bearer-token support for this URL.
    """
    def __init__(self, endpoint, *, transport=None):
        parsed = urlsplit(endpoint)
        if (parsed.scheme != 'https' or not parsed.hostname or parsed.username or
                parsed.password or parsed.query or parsed.fragment):
            raise ValueError('Pin a clean HTTPS userinfo endpoint')
        self.endpoint = endpoint
        self.transport = transport or self._request

    @staticmethod
    def _request(endpoint, token, api_key=None):
        try:
            headers = {'Authorization': 'Bearer ' + token, 'Accept': 'application/json'}
            if api_key is not None:
                headers['apikey'] = api_key
            request = Request(endpoint, headers=headers)
            with build_opener(NoRedirect()).open(request, timeout=10) as response:
                data = response.read(8193)
                if response.status != 200 or len(data) > 8192:
                    raise AuthenticationUnavailable()
                return json.loads(data)
        except Exception:
            # Includes HTTP errors whose repr could contain sensitive URLs/headers.
            raise AuthenticationUnavailable() from None

    def __call__(self, authorization):
        if not isinstance(authorization, str) or not authorization.startswith('Bearer '):
            raise AuthenticationUnavailable()
        token = authorization[7:]
        if not 16 <= len(token) <= 4096 or any(c.isspace() or ord(c) < 33 or ord(c) > 126 for c in token):
            raise AuthenticationUnavailable()
        try:
            body = self.transport(self.endpoint, token)
            subject = body.get('sub') if isinstance(body, dict) else None
            if not isinstance(subject, str) or not subject.strip() or len(subject) > 256:
                raise AuthenticationUnavailable()
            return subject
        except Exception:
            raise AuthenticationUnavailable() from None


class SupabaseAuthentication(UserInfoAuthentication):
    """Validate with the pinned project's Auth server; never trust JWT metadata.

    Dedicated-project email accounts only. Anonymous, unconfirmed, malformed and
    foreign-project credentials fail closed. No service_role key is accepted.
    This adapter does not create users, send emails or provision a project.
    """
    def __init__(self, project_ref, publishable_key, *, transport=None):
        if not isinstance(project_ref, str) or not re.fullmatch(r'[a-z]{20}', project_ref):
            raise ValueError('Pin the dedicated Supabase project reference')
        if (not isinstance(publishable_key, str) or not publishable_key.startswith('sb_publishable_') or
                not 20 <= len(publishable_key) <= 4096 or any(c.isspace() for c in publishable_key)):
            raise ValueError('Use a publishable key, never a secret/service_role key')
        endpoint = f'https://{project_ref}.supabase.co/auth/v1/user'
        def checked_user(url, token):
            body = (transport or UserInfoAuthentication._request)(url, token, publishable_key)
            if (not isinstance(body, dict) or body.get('is_anonymous') is not False or
                    body.get('aud') != 'authenticated' or
                    not isinstance(body.get('email_confirmed_at'), str) or not body['email_confirmed_at']):
                raise AuthenticationUnavailable()
            try:
                subject = str(uuid.UUID(body['id']))
            except (KeyError, ValueError, TypeError, AttributeError):
                raise AuthenticationUnavailable() from None
            return {'sub': subject}
        super().__init__(endpoint, transport=checked_user)


class VerifiedService:
    """Durable grant and fulfilment outbox committed in the SAME transaction.

    ack means only that the authenticated client reports calling the void Amazon
    notifyFulfillment API. It is not confirmation from Amazon. Retries are safe.
    An acknowledged receipt still requires periodic RVS checks for revocation.
    """
    def __init__(self, database, authenticate, client, *, environment, freshness_ms=300000):
        if environment not in {'sandbox', 'lat', 'production'}:
            raise ValueError('Explicit environment required')
        if client.environment != environment:
            raise ValueError('RVS environment mismatch')
        if type(freshness_ms) is not int or not 0 < freshness_ms <= 3600000:
            raise ValueError('Bounded verification freshness required')
        self.database, self.authenticate, self.client = database, authenticate, client
        self.environment, self.freshness_ms = environment, freshness_ms
        with self.connection() as db:
            db.executescript('''
                CREATE TABLE IF NOT EXISTS customer_bindings (
                  environment TEXT NOT NULL, account TEXT NOT NULL, customer TEXT NOT NULL,
                  PRIMARY KEY(environment,account), UNIQUE(environment,customer));
                CREATE TABLE IF NOT EXISTS verified_grants (
                  environment TEXT NOT NULL, receipt TEXT NOT NULL, account TEXT NOT NULL,
                  customer TEXT NOT NULL, sku TEXT NOT NULL, state TEXT NOT NULL,
                  verified_at INTEGER NOT NULL, acknowledgement TEXT NOT NULL,
                  PRIMARY KEY(environment,receipt));
                CREATE TABLE IF NOT EXISTS request_limits (
                  environment TEXT NOT NULL, account TEXT NOT NULL, bucket INTEGER NOT NULL,
                  count INTEGER NOT NULL, PRIMARY KEY(environment,account));
            ''')

    @contextmanager
    def connection(self):
        db = sqlite3.connect(self.database, timeout=10)
        try:
            with db:
                yield db
        finally:
            db.close()

    def bind_reviewed_customer(self, account, customer):
        """OFFLINE OPERATOR ONLY, after independent ownership proof. No auto-link.

        Existing bindings are immutable. Account migration needs a separate audited
        recovery procedure; do not expose this method via public HTTP.
        """
        if not all(isinstance(x, str) and x.strip() and len(x) <= 4096 for x in (account, customer)):
            raise ValueError('Reviewed identities required')
        with self.connection() as db:
            db.execute('INSERT INTO customer_bindings VALUES (?,?,?)', (self.environment, account, customer))

    def _bound_customer(self, db, account):
        row = db.execute('SELECT customer FROM customer_bindings WHERE environment=? AND account=?',
                         (self.environment, account)).fetchone()
        return row[0] if row else None

    def _allow_request(self, account, now):
        with self.connection() as db:
            db.execute('BEGIN IMMEDIATE')
            row = db.execute('SELECT bucket,count FROM request_limits WHERE environment=? AND account=?',
                             (self.environment, account)).fetchone()
            bucket = now // 60000
            count = row[1] + 1 if row and row[0] == bucket else 1
            db.execute('INSERT INTO request_limits VALUES (?,?,?,?) ON CONFLICT(environment,account) DO UPDATE SET bucket=excluded.bucket,count=excluded.count',
                       (self.environment, account, bucket, count))
        return count <= 30

    def verify(self, account, receipt, now):
        with self.connection() as db:
            customer = self._bound_customer(db, account)
        if customer is None:
            return 403, {'state': 'BLOCKED', 'reason': 'CUSTOMER_BINDING_REQUIRED'}
        # Never accept customer, sku, price, entitlement or verification JSON from
        # the client. The customer comes ONLY from the server's reviewed binding.
        decision = self.client.verify(customer, receipt, now_ms=now)
        if decision.state not in {'ACTIVE', 'REVOKED'}:
            return (503 if decision.state == 'RETRY' else 422), {'state': decision.state}
        with self.connection() as db:
            db.execute('BEGIN IMMEDIATE')
            if self._bound_customer(db, account) != customer:
                return 403, {'state': 'BLOCKED'}
            old = db.execute('SELECT account,customer,sku,state,acknowledgement FROM verified_grants WHERE environment=? AND receipt=?',
                             (self.environment, receipt)).fetchone()
            if old and old[:3] != (account, customer, self.client.sku):
                return 409, {'state': 'REJECTED'}
            state = 'REVOKED' if old and old[3] == 'REVOKED' else decision.state
            ack = old[4] if old else 'PENDING'
            if state == 'REVOKED':
                ack = 'CANCELLED'
            db.execute('INSERT INTO verified_grants VALUES (?,?,?,?,?,?,?,?) ON CONFLICT(environment,receipt) DO UPDATE SET state=excluded.state,verified_at=excluded.verified_at,acknowledgement=excluded.acknowledgement',
                       (self.environment, receipt, account, customer, self.client.sku, state, now, ack))
        # This response is constructed only AFTER the durable commit succeeds.
        return 200, {'state': state, 'environment': self.environment,
                     'fulfilment_pending': state == 'ACTIVE' and ack == 'PENDING'}

    def pending(self, account, now):
        with self.connection() as db:
            customer = self._bound_customer(db, account)
            rows = db.execute('SELECT receipt,sku FROM verified_grants WHERE environment=? AND account=? AND customer=? AND state=\'ACTIVE\' AND acknowledgement=\'PENDING\' AND verified_at>=?',
                              (self.environment, account, customer, now - self.freshness_ms)).fetchall()
        return 200, {'environment': self.environment,
                     'receipts': [{'receipt': r, 'sku': sku} for r, sku in rows]}

    def entitlement(self, account, now):
        with self.connection() as db:
            customer = self._bound_customer(db, account)
            active = db.execute('SELECT 1 FROM verified_grants WHERE environment=? AND account=? AND customer=? AND sku=? AND state=\'ACTIVE\' AND verified_at>=? LIMIT 1',
                                (self.environment, account, customer, self.client.sku, now - self.freshness_ms)).fetchone() is not None
        return 200, {'environment': self.environment, 'active': active}

    def acknowledge(self, account, receipt, now):
        with self.connection() as db:
            db.execute('BEGIN IMMEDIATE')
            customer = self._bound_customer(db, account)
            result = db.execute('UPDATE verified_grants SET acknowledgement=\'CLIENT_REPORTED\' WHERE environment=? AND account=? AND customer=? AND receipt=? AND state=\'ACTIVE\' AND verified_at>=?',
                                (self.environment, account, customer, receipt, now - self.freshness_ms))
            if result.rowcount != 1:
                return 409, {'state': 'REVERIFY_REQUIRED'}
        return 200, {'state': 'CLIENT_REPORTED'}

    def dispatch(self, authorization, path, body, *, now_ms=None):
        try:
            account = self.authenticate(authorization)
            if not isinstance(account, str) or not account.strip():
                raise AuthenticationUnavailable()
        except Exception:
            return 401, {'state': 'AUTHENTICATION_REQUIRED'}
        now = int(time.time() * 1000) if now_ms is None else now_ms
        if not self._allow_request(account, now):
            return 429, {'state': 'RETRY'}
        if path == '/v1/fulfilments' and body == {}:
            return self.pending(account, now)
        if path == '/v1/entitlement' and body == {}:
            return self.entitlement(account, now)
        if path not in {'/v1/receipts/verify', '/v1/fulfilments/ack'}:
            return 404, {'state': 'NOT_FOUND'}
        if (not isinstance(body, dict) or set(body) != {'receipt'} or
                not isinstance(body['receipt'], str) or not body['receipt'].strip() or len(body['receipt']) > 4096):
            return 400, {'state': 'INVALID_REQUEST'}
        return (self.verify if path.endswith('/verify') else self.acknowledge)(account, body['receipt'], now)

    def __call__(self, environ, start_response):
        status, result = 400, {'state': 'INVALID_REQUEST'}
        try:
            length = int(environ.get('CONTENT_LENGTH', '0'))
            if environ.get('REQUEST_METHOD') != 'POST':
                status, result = 405, {'state': 'POST_REQUIRED'}
            elif environ.get('CONTENT_TYPE', '').split(';')[0] != 'application/json' or not 0 < length <= 8192:
                status, result = 400, {'state': 'INVALID_REQUEST'}
            else:
                raw = environ['wsgi.input'].read(length)
                if len(raw) != length:
                    raise ValueError('Truncated request')
                status, result = self.dispatch(environ.get('HTTP_AUTHORIZATION'), environ.get('PATH_INFO'), json.loads(raw))
        except (ValueError, UnicodeError):
            pass
        except Exception:
            # Never emit SDK identifiers, bearer tokens, RVS URLs or server traces.
            status, result = 503, {'state': 'RETRY'}
        data = json.dumps(result, separators=(',', ':')).encode()
        reason = {200: 'OK', 400: 'Bad Request', 401: 'Unauthorized', 403: 'Forbidden',
                  404: 'Not Found', 405: 'Method Not Allowed', 409: 'Conflict',
                  422: 'Unprocessable Entity', 429: 'Too Many Requests', 503: 'Service Unavailable'}[status]
        start_response(f'{status} {reason}', [('Content-Type', 'application/json'),
                       ('Content-Length', str(len(data))), ('Cache-Control', 'no-store')])
        return [data]


def application_from_environment():
    """Explicit server deployment factory. No default issuer, secret or database.

    Configure TLS, ingress limits, private persistent storage, secret redaction and
    an independently reviewed identity provider before exposing this application.
    Nothing invokes this factory during an Android build or module import.
    """
    environment = os.environ['GARMENTIVA_BILLING_ENVIRONMENT']
    client = RvsClient(os.environ['GARMENTIVA_AMAZON_RVS_SECRET'],
                       'garmentiva_premium_lifetime', environment=environment)
    provider = os.environ['GARMENTIVA_AUTH_PROVIDER']
    if provider == 'supabase':
        auth = SupabaseAuthentication(os.environ['GARMENTIVA_SUPABASE_PROJECT_REF'],
                                      os.environ['GARMENTIVA_SUPABASE_PUBLISHABLE_KEY'])
    elif provider == 'oidc':
        auth = UserInfoAuthentication(os.environ['GARMENTIVA_USERINFO_ENDPOINT'])
    else:
        raise ValueError('Explicit authentication provider required')
    return VerifiedService(os.environ['GARMENTIVA_BILLING_DATABASE'], auth, client,
                           environment=environment)
