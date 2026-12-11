"""Synthetic transport/ledger tests; no Amazon purchases or sandbox certification."""
import copy
from pathlib import Path
import tempfile
import unittest
from urllib.parse import urlparse

from amazon_receipts import EntitlementLedger, NoRedirect, RvsClient, decide

NOW = 2000


class ReceiptTest(unittest.TestCase):
    def setUp(self):
        self.body = dict(receiptId='receipt', productId='synthetic.sku', productType='ENTITLED',
                         purchaseDate=1000, cancelDate=None, testTransaction=False, betaProduct=False)
        self.temp = tempfile.TemporaryDirectory(); self.addCleanup(self.temp.cleanup)
        self.ledger = EntitlementLedger(str(Path(self.temp.name) / 'test.sqlite'), production=True)

    def entitled(self, user='user'):
        return self.ledger.has_entitlement(user, 'synthetic.sku', verified_after_ms=NOW)

    def client(self, status=200, body=None, production=True):
        response = copy.deepcopy(self.body if body is None else body)
        return RvsClient('synthetic secret', 'synthetic.sku', production=production, transport=lambda _: (status, response))

    def record(self, client=None, user='user', receipt='receipt'):
        return self.ledger.verify_and_record(client or self.client(), user, receipt, now_ms=NOW)

    def test_valid_pinned_entitlement(self):
        self.assertEqual('ACTIVE', self.record().state)
        self.assertTrue(self.entitled())
        self.assertFalse(self.entitled('another-user'))

    def test_duplicate_is_idempotent(self):
        self.record(); self.record()
        self.assertTrue(self.entitled())

    def test_cancellation_revokes_and_stale_success_cannot_restore(self):
        self.record()
        self.assertEqual('REVOKED', self.record(self.client(body=dict(self.body, cancelDate=1500))).state)
        self.assertEqual('REVOKED', self.record().state)
        self.assertFalse(self.entitled())

    def test_http410_revokes(self):
        self.record()
        self.assertEqual('REVOKED', self.record(self.client(status=410)).state)
        self.assertFalse(self.entitled())

    def test_other_customer_cannot_claim_receipt(self):
        self.record()
        self.assertEqual('REJECTED', self.record(user='other').state)

    def test_retry_does_not_grant_or_erase_existing_record(self):
        self.assertEqual('RETRY', self.record(self.client(status=429)).state)
        self.assertFalse(self.entitled())
        self.record()
        self.record(self.client(status=500))
        self.assertTrue(self.entitled())

    def test_stale_entitlement_does_not_authorize_access(self):
        self.record()
        self.assertFalse(self.ledger.has_entitlement('user', 'synthetic.sku', verified_after_ms=NOW+1))

    def test_sandbox_cannot_write_production_ledger(self):
        with self.assertRaises(ValueError): self.record(self.client(production=False))
        sandbox = EntitlementLedger(self.ledger.database, production=False)
        sandbox.verify_and_record(self.client(production=False), 'user', 'receipt', now_ms=NOW)
        self.assertFalse(self.entitled())

    def test_wrong_receipt_sku_or_product_type(self):
        for field, value in [('receiptId', 'wrong'), ('productId', 'wrong'), ('productType', 'SUBSCRIPTION'), ('productType', 'CONSUMABLE')]:
            with self.subTest(field=field, value=value):
                self.assertEqual('REJECTED', self.record(self.client(body=dict(self.body, **{field: value}))).state)

    def test_test_and_lat_receipts_never_grant_production(self):
        for flag in ('testTransaction', 'betaProduct'):
            self.assertEqual('REJECTED', self.record(self.client(body=dict(self.body, **{flag: True}))).state)

    def test_missing_and_wrong_type_required_fields(self):
        for field in ('testTransaction', 'betaProduct', 'cancelDate', 'purchaseDate'):
            body = self.body.copy(); del body[field]
            self.assertEqual('REJECTED', self.record(self.client(body=body)).state)
        for field, value in [('testTransaction', 'false'), ('purchaseDate', True), ('purchaseDate', 3000), ('cancelDate', False)]:
            self.assertEqual('REJECTED', self.record(self.client(body=dict(self.body, **{field: value}))).state)

    def test_secret_and_ids_are_encoded_under_fixed_host(self):
        seen = []
        client = RvsClient('secret/with?chars', 'synthetic.sku', transport=lambda url: (seen.append(url) or 503, None))
        self.assertEqual('RETRY', client.verify('user/x', 'receipt?x', now_ms=NOW).state)
        self.assertEqual('appstore-sdk.amazon.com', urlparse(seen[0]).hostname)
        self.assertIn('/sandbox/', seen[0]); self.assertIn('secret%2Fwith%3Fchars', seen[0])
        self.assertNotIn('secret/with?chars', seen[0])

    def test_redirect_is_not_followed(self):
        self.assertIsNone(NoRedirect().redirect_request(None, None, 302, '', {}, 'https://elsewhere.invalid'))

    def test_no_configuration_or_pending_client_status_can_grant(self):
        with self.assertRaises(ValueError): RvsClient('', 'sku')
        self.assertEqual('REJECTED', decide(200, {'purchaseStatus': 'SUCCESSFUL'}, 'receipt', 'synthetic.sku', True, NOW).state)


if __name__ == '__main__': unittest.main()
