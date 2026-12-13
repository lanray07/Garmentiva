"""Offline signing recovery proof. Private payload exists only inside a purpose-S vault."""
import base64
import hashlib
import json
import secrets
from cryptography.hazmat.primitives.serialization import pkcs12, Encoding, PublicFormat
from cryptography.hazmat.primitives.asymmetric import rsa, padding
from cryptography.hazmat.primitives import hashes
from portable_vault import encrypt,decrypt

def signing_proof(raw,password,expected_certificate):
    key,certificate,_=pkcs12.load_key_and_certificates(raw,password.encode('utf-8'))
    if not isinstance(key,rsa.RSAPrivateKey) or certificate is None:raise ValueError('Expected the existing RSA signing key')
    fingerprint=hashlib.sha256(certificate.public_bytes(Encoding.DER)).hexdigest()
    if fingerprint!=expected_certificate:raise ValueError('Unexpected signing identity')
    if key.public_key().public_bytes(Encoding.DER,PublicFormat.SubjectPublicKeyInfo)!=certificate.public_key().public_bytes(Encoding.DER,PublicFormat.SubjectPublicKeyInfo):raise ValueError('Key/certificate mismatch')
    challenge=secrets.token_bytes(32)
    signature=key.sign(challenge,padding.PKCS1v15(),hashes.SHA256())
    certificate.public_key().verify(signature,challenge,padding.PKCS1v15(),hashes.SHA256())
    return fingerprint

def protect_signing(raw,store_password,alias,expected_certificate,recovery_phrase):
    signing_proof(raw,store_password,expected_certificate)
    if not isinstance(alias,str) or not 1<=len(alias)<=100:raise ValueError('Invalid alias')
    payload=json.dumps(dict(format=1,kind='garmentiva-signing-recovery',applicationId='com.garmentiva.app',alias=alias,certificateSha256=expected_certificate,pkcs12=base64.b64encode(raw).decode(),storePassword=store_password),separators=(',',':')).encode()
    sealed=encrypt(payload,recovery_phrase,b'S')
    # Recovery deliberately needs only this vault + owner phrase, not DPAPI or source paths.
    recovered=json.loads(decrypt(sealed,recovery_phrase,b'S'))
    signing_proof(base64.b64decode(recovered['pkcs12'],validate=True),recovered['storePassword'],expected_certificate)
    return sealed,dict(scope='Local portable signing-key recovery challenge; not key adoption or store registration',certificate_sha256=expected_certificate,recovery_challenge_verified=True,windows_dpapi_required_for_recovery=False,private_key_exported_to_git_or_chat=False,signing_identity_changed=False,owner_adopted_release_identity=False,independent_offline_copy_verified=False)
