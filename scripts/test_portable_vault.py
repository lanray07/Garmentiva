import base64
from pathlib import Path
import unittest
from portable_vault import encrypt, decrypt, valid_password

class PortableVaultTests(unittest.TestCase):
    phrase='Synthetic recovery phrase 2026 é'
    def test_shared_unicode_fixture(self):
        path=Path(__file__).resolve().parents[1]/'core/src/test/resources/portable-vault-fixture.properties'
        data=dict(line.split('=',1) for line in path.read_text().splitlines() if line and not line.startswith('#'))
        self.assertEqual(base64.b64decode(data['plain_b64']),decrypt(bytes.fromhex(data['sealed_hex']),base64.b64decode(data['pass_utf8_b64']).decode()))
    def test_fresh_randomness_and_roundtrip(self):
        first=encrypt(b'synthetic',self.phrase);second=encrypt(b'synthetic',self.phrase)
        self.assertNotEqual(first,second);self.assertEqual(b'synthetic',decrypt(first,self.phrase))
    def test_bad_password_and_corruption_fail(self):
        data=encrypt(b'synthetic',self.phrase)
        with self.assertRaises(Exception):decrypt(data,'Different synthetic phrase 2026')
        for index in (9,25,len(data)-1):
            corrupt=bytearray(data);corrupt[index]^=1
            with self.assertRaises(Exception):decrypt(bytes(corrupt),self.phrase)
    def test_no_cross_purpose_restore(self):
        data=encrypt(b'synthetic',self.phrase,b'S')
        with self.assertRaises(Exception):decrypt(data,self.phrase)
    def test_malformed_bounds_and_passphrases(self):
        with self.assertRaises(Exception):decrypt(b'x'*53,self.phrase)
        with self.assertRaises(Exception):encrypt(b'',self.phrase)
        for phrase in ('short','x'*20+'\n','x'*20+'\ud800'):
            self.assertFalse(valid_password(phrase))
if __name__=='__main__':unittest.main()
