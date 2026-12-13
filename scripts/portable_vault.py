"""Portable offline vault. Never pass passphrases as CLI arguments or log plaintext.

Envelope: GARMVLT1 + purpose(D=records/S=signing/R=rollback) + salt16 + nonce12 + ciphertext/tag.
Fixed PBKDF2-HMAC-SHA256/600000; AES-256-GCM authenticates the whole header.
"""
import hashlib
import secrets
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

MAX_PLAIN = 128 * 1024 * 1024
OVERHEAD = 53
MAGIC = b'GARMVLT1'


def valid_password(password):
    try:
        return (isinstance(password, str) and 20 <= len(password.encode('utf-16-le')) // 2 <= 128
                and all(not (ord(c) < 32 or 127 <= ord(c) <= 159) for c in password))
    except UnicodeEncodeError: return False


def _key(password, salt):
    if not valid_password(password): raise ValueError('Use a 20–128 character recovery passphrase')
    return hashlib.pbkdf2_hmac('sha256', password.encode('utf-8'), salt, 600_000, 32)


def encrypt(plain, password, purpose=b'D'):
    if not 1 <= len(plain) <= MAX_PLAIN or purpose not in (b'D', b'S', b'R'): raise ValueError('Invalid vault payload')
    salt, nonce = secrets.token_bytes(16), secrets.token_bytes(12)
    header = MAGIC + purpose + salt + nonce
    return header + AESGCM(_key(password, salt)).encrypt(nonce, plain, header)


def decrypt(sealed, password, purpose=b'D'):
    if (not OVERHEAD < len(sealed) <= MAX_PLAIN + OVERHEAD or purpose not in (b'D', b'S', b'R')
            or sealed[:8] != MAGIC or sealed[8:9] != purpose): raise ValueError('Invalid vault envelope')
    return AESGCM(_key(password, sealed[9:25])).decrypt(sealed[25:37], sealed[37:], sealed[:37])
