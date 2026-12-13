from datetime import datetime,timedelta,timezone
import hashlib
import unittest
from cryptography import x509
from cryptography.x509.oid import NameOID
from cryptography.hazmat.primitives import serialization,hashes
from cryptography.hazmat.primitives.asymmetric import rsa
from signing_recovery import protect_signing,signing_proof
from portable_vault import decrypt

class SigningRecoveryTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        key=rsa.generate_private_key(public_exponent=65537,key_size=2048)
        name=x509.Name([x509.NameAttribute(NameOID.COMMON_NAME,'Synthetic test identity')]);now=datetime.now(timezone.utc)
        certificate=x509.CertificateBuilder().subject_name(name).issuer_name(name).public_key(key.public_key()).serial_number(x509.random_serial_number()).not_valid_before(now-timedelta(minutes=1)).not_valid_after(now+timedelta(days=1)).sign(key,hashes.SHA256())
        cls.password='synthetic-keystore-only';cls.phrase='Synthetic portable recovery phrase'
        cls.raw=serialization.pkcs12.serialize_key_and_certificates(b'test',key,certificate,None,serialization.BestAvailableEncryption(cls.password.encode()))
        cls.fingerprint=hashlib.sha256(certificate.public_bytes(serialization.Encoding.DER)).hexdigest()
    def test_recovery_challenge_needs_no_original_dpapi_configuration(self):
        sealed,report=protect_signing(self.raw,self.password,'test',self.fingerprint,self.phrase)
        self.assertTrue(report['recovery_challenge_verified']);self.assertFalse(report['windows_dpapi_required_for_recovery'])
        self.assertNotIn(self.password.encode(),sealed);self.assertNotIn(self.raw,sealed)
        with self.assertRaises(Exception):decrypt(sealed,self.phrase,b'D')
    def test_wrong_existing_password_and_foreign_certificate_are_refused(self):
        with self.assertRaises(Exception):signing_proof(self.raw,'wrong',self.fingerprint)
        with self.assertRaises(Exception):signing_proof(self.raw,self.password,'0'*64)
if __name__=='__main__':unittest.main()
