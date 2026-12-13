import json
import unittest
from cryptography.hazmat.primitives import serialization,hashes
from cryptography.hazmat.primitives.asymmetric import rsa,padding
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from binding_evidence import decrypt

class EvidenceTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.key=rsa.generate_private_key(public_exponent=65537,key_size=3072)
        cls.pem=cls.key.private_bytes(serialization.Encoding.PEM,serialization.PrivateFormat.PKCS8,serialization.NoEncryption())
    def value(self):return dict(format=1,environment='lat',package='com.garmentiva.app',account_sha256='a'*64,sdk_customer='synthetic-owner',sdk_mode='PRODUCTION',device_certificate_sha256='b'*64,installed_from_amazon=True,observed_at=1000)
    def seal(self,value):
        symmetric=AESGCM.generate_key(bit_length=256);nonce=b'\x01'*12
        wrapped=self.key.public_key().encrypt(symmetric,padding.OAEP(mgf=padding.MGF1(hashes.SHA256()),algorithm=hashes.SHA256(),label=None))
        header=b'GARMBND1'+len(wrapped).to_bytes(2,'big')+wrapped+nonce
        return header+AESGCM(symmetric).encrypt(nonce,json.dumps(value).encode(),header)
    def test_exact_local_roundtrip(self):self.assertEqual(self.value(),decrypt(self.seal(self.value()),self.pem,1001))
    def test_stale_sandbox_and_extra_credentials_reject(self):
        for key,value in [('observed_at',500),('sdk_mode','UNKNOWN'),('environment','production'),('installed_from_amazon',False),('access_token','synthetic-forbidden'),('account_sha256','malformed')]:
            row=self.value();row[key]=value
            with self.assertRaises(ValueError):decrypt(self.seal(row),self.pem,1001)
    def test_tamper_truncate_and_wrong_recipient_reject(self):
        raw=self.seal(self.value())
        for modified in [raw[:-1],raw[:-1]+bytes([raw[-1]^1]),b'GARMVLT1'+raw[8:]]:
            with self.assertRaises(Exception):decrypt(modified,self.pem,1001)
        other=rsa.generate_private_key(public_exponent=65537,key_size=3072).private_bytes(serialization.Encoding.PEM,serialization.PrivateFormat.PKCS8,serialization.NoEncryption())
        with self.assertRaises(Exception):decrypt(raw,other,1001)

if __name__=='__main__':unittest.main()
