"""Server-only Amazon ENTITLED receipt verification foundation.

This module is the RVS transport/legacy ledger. verified_service.py supplies the
separate authenticated WSGI pilot boundary; neither is deployed or app-connected.
Only call after authenticating the app user and binding their Amazon user identity.
Never package the shared secret, ledger or this service in the Android app.
"""
from dataclasses import dataclass
import json
import sqlite3
import time
from urllib.error import HTTPError, URLError
from urllib.parse import quote
from urllib.request import HTTPRedirectHandler, Request, build_opener


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None  # The request URL contains the developer secret; never forward it.


@dataclass(frozen=True)
class ReceiptDecision:
    state: str
    reason: str


def decide(status, body, receipt_id, sku, production, now_ms):
    """Only for a response from the trusted RVS transport, never client-posted JSON."""
    if status == 410:
        return ReceiptDecision('REVOKED', 'RVS_CANCELLED')
    if status != 200:
        return ReceiptDecision('RETRY' if status in {429, 496, 497} or status >= 500 else 'REJECTED', 'RVS_NOT_VALID')
    if not isinstance(body, dict):
        return ReceiptDecision('REJECTED', 'MALFORMED_RESPONSE')
    if body.get('receiptId') != receipt_id or body.get('productId') != sku or body.get('productType') != 'ENTITLED':
        return ReceiptDecision('REJECTED', 'RECEIPT_PRODUCT_MISMATCH')
    if type(body.get('testTransaction')) is not bool or type(body.get('betaProduct')) is not bool:
        return ReceiptDecision('REJECTED', 'MISSING_TEST_MARKERS')
    if production and (body['testTransaction'] or body['betaProduct']):
        return ReceiptDecision('REJECTED', 'TEST_RECEIPT_IN_PRODUCTION')
    purchased = body.get('purchaseDate')
    if type(purchased) is not int or not 0 < purchased <= now_ms:
        return ReceiptDecision('REJECTED', 'INVALID_PURCHASE_DATE')
    if 'cancelDate' not in body:
        return ReceiptDecision('REJECTED', 'MISSING_CANCEL_STATE')
    cancelled = body['cancelDate']
    if cancelled is not None:
        if type(cancelled) is not int or cancelled < 0:
            return ReceiptDecision('REJECTED', 'INVALID_CANCEL_DATE')
        # One-time entitlements only. Future cancellation dates also fail closed.
        return ReceiptDecision('REVOKED', 'RVS_CANCELLED')
    return ReceiptDecision('ACTIVE', 'RVS_VALID_ENTITLEMENT')


class RvsClient:
    def __init__(self, secret, sku, *, production=False, transport=None, environment=None):
        if type(production) is not bool: raise ValueError('Select a boolean RVS environment')
        if not all(isinstance(x, str) and x.strip() and len(x) <= 4096 for x in (secret, sku)):
            raise ValueError('Configure server secret and exact approved SKU')
        self.environment = ('production' if production else 'sandbox') if environment is None else environment
        if self.environment not in {'sandbox', 'lat', 'production'}:
            raise ValueError('Unknown RVS environment')
        if production and self.environment != 'production':
            raise ValueError('Conflicting RVS configuration')
        self._secret, self.sku = secret, sku
        self.production = self.environment == 'production'
        self._transport = transport or self._request

    @staticmethod
    def _request(url):
        request = Request(url, headers={'Accept': 'application/json'})
        try:
            with build_opener(NoRedirect()).open(request, timeout=10) as response:
                if response.status != 200: return response.status, None
                data = response.read(65537)
                if len(data) > 65536: return 502, None
                return response.status, json.loads(data)
        except HTTPError as error:
            # Do not propagate error URL/repr/headers: they can contain the secret.
            return error.code, None
        except (URLError, TimeoutError, OSError, ValueError):
            return 503, None

    def verify(self, amazon_user_id, receipt_id, *, now_ms=None):
        if not all(isinstance(x, str) and x.strip() and len(x) <= 4096 for x in (amazon_user_id, receipt_id)):
            raise ValueError('Missing bound customer or receipt identity')
        base = 'https://appstore-sdk.amazon.com/' + ('sandbox/' if self.environment == 'sandbox' else '')
        url = base + 'version/1.0/verifyReceiptId/developer/' + quote(self._secret, safe='')
        url += '/user/' + quote(amazon_user_id, safe='') + '/receiptId/' + quote(receipt_id, safe='')
        status, body = self._transport(url)
        decision = decide(status, body, receipt_id, self.sku, self.production,
                          int(time.time() * 1000) if now_ms is None else now_ms)
        if self.environment == 'lat' and decision.state == 'ACTIVE' and body.get('betaProduct') is not True:
            return ReceiptDecision('REJECTED', 'LAT_RECEIPT_REQUIRED')
        return decision


class EntitlementLedger:
    """Private server DB; one receipt is bound to one Amazon user/SKU forever.

    A revoked one-time receipt cannot be resurrected by a delayed success response.
    A fresh repurchase must have a new receipt ID. No subscription semantics here.
    """
    def __init__(self, database, *, production):
        if type(production) is not bool: raise ValueError('Select a boolean ledger environment')
        self.database, self.production = database, production
        with sqlite3.connect(database) as connection:
            connection.execute('CREATE TABLE IF NOT EXISTS receipts (environment TEXT NOT NULL, receipt TEXT NOT NULL, customer TEXT NOT NULL, sku TEXT NOT NULL, state TEXT NOT NULL CHECK(state IN (\'ACTIVE\',\'REVOKED\')), verified_at INTEGER NOT NULL, PRIMARY KEY(environment,receipt))')

    def verify_and_record(self, client, amazon_user_id, receipt_id, *, now_ms=None):
        if client.production is not self.production or client.environment == 'lat':
            raise ValueError('Sandbox and production ledgers cannot be mixed')
        now_ms = int(time.time() * 1000) if now_ms is None else now_ms
        if type(now_ms) is not int or now_ms <= 0: raise ValueError('Invalid verification time')
        environment = 'production' if self.production else 'sandbox'
        decision = client.verify(amazon_user_id, receipt_id, now_ms=now_ms)
        if decision.state not in {'ACTIVE', 'REVOKED'}: return decision
        with sqlite3.connect(self.database, timeout=10) as connection:
            connection.execute('BEGIN IMMEDIATE')
            previous = connection.execute('SELECT customer,sku,state FROM receipts WHERE environment=? AND receipt=?', (environment, receipt_id)).fetchone()
            if previous and previous[:2] != (amazon_user_id, client.sku):
                return ReceiptDecision('REJECTED', 'RECEIPT_ALREADY_BOUND')
            if previous and previous[2] == 'REVOKED':
                return ReceiptDecision('REVOKED', 'REVOCATION_TOMBSTONE')
            connection.execute('INSERT INTO receipts VALUES (?,?,?,?,?,?) ON CONFLICT(environment,receipt) DO UPDATE SET state=excluded.state,verified_at=excluded.verified_at',
                               (environment, receipt_id, amazon_user_id, client.sku, decision.state, now_ms))
        return decision

    def has_entitlement(self, amazon_user_id, sku, *, verified_after_ms):
        """Caller must supply the cutoff from an approved receipt-freshness policy."""
        if type(verified_after_ms) is not int or verified_after_ms < 0:
            raise ValueError('A verification freshness cutoff is required')
        with sqlite3.connect(self.database) as connection:
            return connection.execute('SELECT 1 FROM receipts WHERE environment=? AND customer=? AND sku=? AND state=\'ACTIVE\' AND verified_at>=? LIMIT 1',
                                      ('production' if self.production else 'sandbox', amazon_user_id, sku, verified_after_ms)).fetchone() is not None
