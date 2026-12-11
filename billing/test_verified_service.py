"""Synthetic authentication/RVS/HTTP tests. Not a live receipt certification."""
import io
import json
from pathlib import Path
import sqlite3
import tempfile
import unittest

from amazon_receipts import RvsClient
from verified_service import AuthenticationUnavailable, UserInfoAuthentication, SupabaseAuthentication, VerifiedService


class ServiceTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.path = str(Path(self.temp.name) / 'private.sqlite')
        self.body = dict(receiptId='r', productId='sku', productType='ENTITLED',
                         purchaseDate=100, cancelDate=None, testTransaction=False, betaProduct=True)
        self.calls = []
        def transport(url):
            self.calls.append(url)
            return 200, self.body
        self.client = RvsClient('synthetic-secret', 'sku', environment='lat', transport=transport)
        self.auth = UserInfoAuthentication('https://identity.example/userinfo',
                                           transport=lambda url, token: {'sub': 'account'} if token == 'a'*20 else {})
        self.service = VerifiedService(self.path, self.auth, self.client, environment='lat', freshness_ms=1000)
        self.service.bind_reviewed_customer('account', 'amazon-customer')

    def send(self, path='/v1/receipts/verify', body=None, token=None, now=1000):
        return self.service.dispatch('Bearer ' + ('a'*20 if token is None else token), path,
                                     {'receipt': 'r'} if body is None else body, now_ms=now)

    def test_auth_failure_never_calls_rvs(self):
        self.assertEqual(401, self.send(token='wrong-token-value')[0])
        self.assertFalse(self.calls)

    def test_missing_binding_never_calls_rvs(self):
        self.service.authenticate = lambda _: 'unbound'
        self.assertEqual(403, self.send()[0])
        self.assertFalse(self.calls)

    def test_caller_cannot_select_customer_or_grant(self):
        for key in ('customer', 'sku', 'state', 'entitled', 'environment'):
            self.assertEqual(400, self.send(body={'receipt': 'r', key: 'fake'})[0])
        self.assertFalse(self.calls)

    def test_lat_uses_live_endpoint_and_requires_beta_receipt(self):
        self.assertEqual('ACTIVE', self.send()[1]['state'])
        self.assertNotIn('/sandbox/', self.calls[0])
        self.assertIn('/user/amazon-customer/', self.calls[0])
        self.body['betaProduct'] = False
        self.assertEqual(422, self.send()[0])

    def test_outbox_survives_restart_and_ack_is_idempotent(self):
        self.assertTrue(self.send()[1]['fulfilment_pending'])
        self.service = VerifiedService(self.path, self.auth, self.client, environment='lat', freshness_ms=1000)
        self.assertEqual([{'receipt': 'r', 'sku': 'sku'}], self.send('/v1/fulfilments', {})[1]['receipts'])
        for _ in range(2):
            self.assertEqual('CLIENT_REPORTED', self.send('/v1/fulfilments/ack')[1]['state'])
        self.assertEqual([], self.send('/v1/fulfilments', {})[1]['receipts'])
        self.assertFalse(self.send()[1]['fulfilment_pending'])

    def test_stale_record_cannot_be_fulfilled_without_reverification(self):
        self.send()
        self.assertEqual([], self.send('/v1/fulfilments', {}, now=2001)[1]['receipts'])
        self.assertEqual(409, self.send('/v1/fulfilments/ack', now=2001)[0])
        self.assertTrue(self.send(now=2001)[1]['fulfilment_pending'])

    def test_access_requires_fresh_verified_grant_and_correct_account(self):
        self.assertFalse(self.send('/v1/entitlement', {})[1]['active'])
        self.send()
        self.assertTrue(self.send('/v1/entitlement', {})[1]['active'])
        self.assertFalse(self.send('/v1/entitlement', {}, now=2001)[1]['active'])
        self.service.authenticate = lambda _: 'unbound'
        self.assertFalse(self.send('/v1/entitlement', {})[1]['active'])

    def test_revocation_cancels_outbox_and_cannot_resurrect(self):
        self.send()
        self.body['cancelDate'] = 900
        self.assertEqual('REVOKED', self.send()[1]['state'])
        self.assertEqual([], self.send('/v1/fulfilments', {})[1]['receipts'])
        self.assertEqual(409, self.send('/v1/fulfilments/ack')[0])
        self.body['cancelDate'] = None
        self.assertEqual('REVOKED', self.send()[1]['state'])

    def test_bindings_are_unique_and_immutable(self):
        for account, customer in [('account', 'other'), ('other', 'amazon-customer')]:
            with self.assertRaises(sqlite3.IntegrityError):
                self.service.bind_reviewed_customer(account, customer)

    def test_environment_cannot_be_mixed(self):
        with self.assertRaises(ValueError):
            VerifiedService(self.path, self.auth, self.client, environment='production')
        production = RvsClient('secret', 'sku', production=True, transport=lambda _: (200, self.body))
        self.assertEqual('REJECTED', production.verify('customer', 'r', now_ms=1000).state)

    def test_rate_limit_is_durable(self):
        for _ in range(30):
            self.assertEqual(200, self.send('/v1/fulfilments', {})[0])
        self.assertEqual(429, self.send('/v1/fulfilments', {})[0])
        self.assertEqual(200, self.send('/v1/fulfilments', {}, now=61000)[0])

    def test_rvs_outage_creates_no_grant(self):
        self.client._transport = lambda _: (503, None)
        self.assertEqual(503, self.send()[0])
        self.assertEqual([], self.send('/v1/fulfilments', {})[1]['receipts'])

    def test_failed_durable_commit_does_not_authorize_fulfilment(self):
        with self.service.connection() as db:
            db.execute("CREATE TRIGGER fail_delivery BEFORE INSERT ON verified_grants BEGIN SELECT RAISE(ABORT, 'synthetic storage failure'); END")
        with self.assertRaises(sqlite3.IntegrityError):
            self.send()
        self.assertFalse(self.send('/v1/entitlement', {})[1]['active'])
        self.assertEqual([], self.send('/v1/fulfilments', {})[1]['receipts'])

    def test_cross_account_receipt_cannot_be_claimed(self):
        self.send()
        self.service.bind_reviewed_customer('other', 'other-customer')
        self.service.authenticate = lambda _: 'other'
        self.assertEqual(409, self.send()[0])
        self.assertEqual([], self.send('/v1/fulfilments', {})[1]['receipts'])

    def test_wsgi_rejects_malformed_and_redacts_server_errors(self):
        def request(data, method='POST'):
            captured = []
            environ = dict(REQUEST_METHOD=method, CONTENT_TYPE='application/json',
                           CONTENT_LENGTH=str(len(data)), PATH_INFO='/v1/receipts/verify',
                           HTTP_AUTHORIZATION='Bearer ' + 'a'*20)
            environ['wsgi.input'] = io.BytesIO(data)
            response = b''.join(self.service(environ, lambda status, headers: captured.append((status, headers))))
            self.assertIn(('Cache-Control', 'no-store'), captured[0][1])
            return captured[0][0], response
        self.assertTrue(request(b'{')[0].startswith('400'))
        self.assertTrue(request(b'{}', 'GET')[0].startswith('405'))
        self.client._transport = lambda _: (_ for _ in ()).throw(RuntimeError('synthetic-secret'))
        status, data = request(b'{"receipt":"r"}')
        self.assertTrue(status.startswith('503'))
        self.assertNotIn(b'synthetic-secret', data)

    def test_userinfo_rejects_redirect_insecure_or_unverified_subject(self):
        for endpoint in ('http://id.example/userinfo', 'https://user:pass@id.example/userinfo', 'https://id.example/userinfo?token=x'):
            with self.assertRaises(ValueError):
                UserInfoAuthentication(endpoint)
        for payload in ({}, {'sub': ''}, {'sub': 42}):
            auth = UserInfoAuthentication('https://id.example/userinfo', transport=lambda _, __: payload)
            with self.assertRaises(AuthenticationUnavailable):
                auth('Bearer ' + 'a'*20)

    def test_supabase_uses_pinned_project_and_online_user_id(self):
        captured = []
        def transport(url, token, key):
            captured.append((url, token, key))
            return dict(id='12345678-1234-1234-1234-123456789abc', is_anonymous=False,
                        aud='authenticated', email_confirmed_at='2026-12-11T00:00:00Z',
                        user_metadata={'sub': 'attacker', 'amazon_customer': 'fake'})
        auth = SupabaseAuthentication('a'*20, 'sb_publishable_synthetic', transport=transport)
        self.assertEqual('12345678-1234-1234-1234-123456789abc', auth('Bearer ' + 'x'*20))
        self.assertEqual('https://' + 'a'*20 + '.supabase.co/auth/v1/user', captured[0][0])
        self.assertEqual('sb_publishable_synthetic', captured[0][2])

    def test_supabase_rejects_anonymous_unconfirmed_or_wrong_audience(self):
        base = dict(id='12345678-1234-1234-1234-123456789abc', is_anonymous=False,
                    aud='authenticated', email_confirmed_at='2026-12-11T00:00:00Z')
        for field, value in [('is_anonymous', True), ('email_confirmed_at', None), ('aud', 'service_role'), ('id', 'bad')]:
            auth = SupabaseAuthentication('a'*20, 'sb_publishable_synthetic',
                transport=lambda *_, field=field, value=value: dict(base, **{field: value}))
            with self.assertRaises(AuthenticationUnavailable):
                auth('Bearer ' + 'x'*20)

    def test_supabase_rejects_unpinned_hosts_and_secret_keys(self):
        for project, key in [('https://attacker.example', 'sb_publishable_synthetic'),
                             ('a'*20, 'sb_secret_synthetic'), ('a'*20, 'legacy.jwt.key')]:
            with self.assertRaises(ValueError):
                SupabaseAuthentication(project, key)


if __name__ == '__main__':
    unittest.main()
