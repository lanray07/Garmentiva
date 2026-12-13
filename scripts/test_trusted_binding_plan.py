import copy
import hashlib
from pathlib import Path
import sqlite3
import unittest
from trusted_binding_plan import plan,fingerprint,validate_in_local_database

class BindingPlanTests(unittest.TestCase):
    client='amzn1.application-oa2-client.synthetic'
    identity='https://www.amazon.com|'+client+'|amzn1.account.synthetic'
    certificate='a'*64
    def evidence(self):
        return dict(environment='lat',package='com.garmentiva.app',account_sha256=hashlib.sha256(self.identity.encode()).hexdigest(),sdk_customer='synthetic-sdk-user',sdk_mode='PRODUCTION',device_certificate_sha256=self.certificate,installed_from_amazon_lat=True,observed_at=1000)
    def approval(self,evidence):return dict(reviewer='Synthetic independent operator',evidence_sha256=fingerprint(evidence),independently_checked_same_account_control=True,approved_at=1001)
    def create(self,evidence=None,approval=None):
        evidence=self.evidence() if evidence is None else evidence
        return plan(evidence,self.identity,self.approval(evidence) if approval is None else approval,self.client,self.certificate,1002)
    def database(self):
        db=sqlite3.connect(':memory:');db.executescript((Path(__file__).resolve().parents[1]/'billing/cloudflare/migrations/0001_billing.sql').read_text());self.addCleanup(db.close);return db
    def test_reviewed_lat_plan_is_idempotent_and_creates_no_grants(self):
        db=self.database();value=self.create();validate_in_local_database(db,value);validate_in_local_database(db,value)
        self.assertEqual(1,db.execute('SELECT COUNT(*) FROM customer_bindings').fetchone()[0]);self.assertEqual(0,db.execute('SELECT COUNT(*) FROM verified_grants').fetchone()[0])
    def test_existing_account_is_never_reassigned(self):
        db=self.database();db.execute('INSERT INTO customer_bindings VALUES (?,?,?)',('lat',self.identity,'different-owner'));db.commit()
        with self.assertRaises(ValueError):validate_in_local_database(db,self.create())
        self.assertEqual('different-owner',db.execute('SELECT customer FROM customer_bindings').fetchone()[0])
    def test_existing_customer_is_never_claimed_by_second_account(self):
        db=self.database();db.execute('INSERT INTO customer_bindings VALUES (?,?,?)',('lat','independent-existing-owner','synthetic-sdk-user'));db.commit()
        with self.assertRaises(ValueError):validate_in_local_database(db,self.create())
        self.assertEqual(1,db.execute('SELECT COUNT(*) FROM customer_bindings').fetchone()[0])
    def test_stale_sandbox_unsigned_and_production_claims_reject(self):
        for key,value in [('observed_at',500),('environment','production'),('package','com.garmentiva.app.qa'),('sdk_mode','SANDBOX'),('installed_from_amazon_lat',False),('device_certificate_sha256','b'*64),('account_sha256','c'*64)]:
            evidence=self.evidence();evidence[key]=value
            with self.assertRaises(ValueError):self.create(evidence)
    def test_no_first_claim_or_email_binding(self):
        evidence=self.evidence();approval=self.approval(evidence);approval['independently_checked_same_account_control']=False
        with self.assertRaises(ValueError):self.create(evidence,approval)
        with self.assertRaises(ValueError):plan(evidence,'person@example.invalid',self.approval(evidence),self.client,self.certificate,1002)
    def test_modified_observation_cannot_reuse_approval(self):
        evidence=self.evidence();approval=self.approval(evidence);evidence['sdk_customer']='changed'
        with self.assertRaises(ValueError):self.create(evidence,approval)
if __name__=='__main__':unittest.main()
