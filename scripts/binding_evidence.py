"""Decrypt local pilot evidence into protected operator storage; never prints identifiers.

Recipient private key stays outside Git. This does not establish LAT origin, approve
same-account control, apply a customer binding or create any entitlement.
"""
import argparse
import json
import time
from pathlib import Path
from cryptography.hazmat.primitives import serialization, hashes
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

ROOT=Path(__file__).resolve().parents[1]
FIELDS={'format','environment','package','account_sha256','sdk_customer','sdk_mode',
        'device_certificate_sha256','installed_from_amazon','observed_at'}

def unique(pairs):
    result={}
    for key,value in pairs:
        if key in result:raise ValueError('Duplicate evidence key')
        result[key]=value
    return result

def decrypt(sealed,private_pem,now=None):
    now=int(time.time()) if now is None else now
    if not 422<=len(sealed)<=16_806 or sealed[:8]!=b'GARMBND1' or int.from_bytes(sealed[8:10],'big')!=384:
        raise ValueError('Invalid bounded evidence envelope')
    key=serialization.load_pem_private_key(private_pem,password=None)
    if key.key_size!=3072:raise ValueError('Expected local RSA recipient')
    symmetric=key.decrypt(sealed[10:394],padding.OAEP(mgf=padding.MGF1(hashes.SHA256()),algorithm=hashes.SHA256(),label=None))
    plain=AESGCM(symmetric).decrypt(sealed[394:406],sealed[406:],sealed[:406])
    value=json.loads(plain.decode('utf-8'),object_pairs_hook=unique)
    if (not isinstance(value,dict) or set(value)!=FIELDS or type(value['format']) is not int or value['format']!=1
        or value['environment']!='lat' or value['package']!='com.garmentiva.app'
        or value['sdk_mode']!='PRODUCTION' or value['installed_from_amazon'] is not True
        or type(value['observed_at']) is not int or not 0<=now-value['observed_at']<=300):
        raise ValueError('Fresh exact main-package evidence required')
    import re
    if any(not isinstance(value[k],str) or not re.fullmatch('[a-f0-9]{64}',value[k]) for k in ['account_sha256','device_certificate_sha256']):
        raise ValueError('Invalid fingerprint')
    customer=value['sdk_customer']
    if not isinstance(customer,str) or not 1<=len(customer)<=4096 or any(ord(c)<33 or ord(c)>126 for c in customer):
        raise ValueError('Invalid customer identifier')
    return value

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--encrypted',required=True,type=Path);parser.add_argument('--recipient',required=True,type=Path)
    parser.add_argument('--protected-output',required=True,type=Path);args=parser.parse_args()
    for path in [args.recipient,args.protected_output]:
        if path.resolve().is_relative_to(ROOT):raise ValueError('Private material must remain outside the repository')
    if args.protected_output.exists() or not args.protected_output.parent.is_dir():raise ValueError('New file in existing protected directory required')
    if not 422<=args.encrypted.stat().st_size<=16_806 or not 1<=args.recipient.stat().st_size<=16_384:
        raise ValueError('Bounded local evidence and recipient required')
    value=decrypt(args.encrypted.read_bytes(),args.recipient.read_bytes())
    with args.protected_output.open('x',encoding='utf-8') as target:json.dump(value,target,indent=2);target.write('\n')
    print('Fresh private evidence decrypted locally. Independent LAT/origin/account review still required; no binding applied.')

if __name__=='__main__':
    try:main()
    except Exception:raise SystemExit('Evidence rejected or unavailable; no binding applied. Private details suppressed.')
