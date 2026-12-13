"""Prepare a LAT-only operator-reviewed immutable binding plan. Never applies it remotely.

LWA and IAP IDs are app-specific and are not equated. The operator must independently
review control of the same test account on a known Appstore installation. This is
a controlled pilot attestation, not remote device attestation or production enrollment.
"""
import hashlib
import json
import re
import time

HEX=re.compile(r'[0-9a-f]{64}\Z')
CLIENT=re.compile(r'amzn1\.(?:application-oa2-client|o2-client|oa2-client)\.[A-Za-z0-9_-]{1,64}\Z')

def fingerprint(evidence):
    return hashlib.sha256(json.dumps(evidence,sort_keys=True,separators=(',',':'),ensure_ascii=False).encode()).hexdigest()

def plan(evidence,server_identity,approval,registered_client,appstore_certificate,now=None):
    now=int(time.time()) if now is None else now
    required={'environment','package','account_sha256','sdk_customer','sdk_mode','device_certificate_sha256','installed_from_amazon_lat','observed_at'}
    if not isinstance(evidence,dict) or set(evidence)!=required:raise ValueError('Exact private observation required')
    if evidence['environment']!='lat' or evidence['package']!='com.garmentiva.app':raise ValueError('LAT main-package evidence only')
    if (type(evidence['observed_at']) is not int or not 0<=now-evidence['observed_at']<=300
        or evidence['sdk_mode']!='PRODUCTION' or evidence['installed_from_amazon_lat'] is not True):raise ValueError('Fresh actual LAT installation required')
    if not isinstance(appstore_certificate,str) or not HEX.fullmatch(appstore_certificate) or evidence['device_certificate_sha256']!=appstore_certificate:raise ValueError('Verified Amazon Appstore certificate required')
    if not CLIENT.fullmatch(registered_client):raise ValueError('Registered public client required')
    prefix='https://www.amazon.com|'+registered_client+'|'
    if not isinstance(server_identity,str) or not server_identity.startswith(prefix) or not re.fullmatch(r'amzn1\.account\.[A-Za-z0-9_-]{1,200}',server_identity[len(prefix):]):raise ValueError('Independently read server-authenticated identity required')
    if not isinstance(evidence['account_sha256'],str) or not HEX.fullmatch(evidence['account_sha256']) or hashlib.sha256(server_identity.encode()).hexdigest()!=evidence['account_sha256']:raise ValueError('Authenticated account mismatch')
    customer=evidence['sdk_customer']
    if not isinstance(customer,str) or not 1<=len(customer)<=4096 or any(ord(c)<33 or ord(c)>126 for c in customer):raise ValueError('Exact SDK customer required')
    if not isinstance(approval,dict) or set(approval)!={'reviewer','evidence_sha256','independently_checked_same_account_control','approved_at'}:raise ValueError('Independent operator review required')
    if (not isinstance(approval['reviewer'],str) or not approval['reviewer'].strip() or len(approval['reviewer'])>120
        or approval['evidence_sha256']!=fingerprint(evidence) or approval['independently_checked_same_account_control'] is not True
        or type(approval['approved_at']) is not int or not evidence['observed_at']<=approval['approved_at']<=now
        or now-approval['approved_at']>300):raise ValueError('Fresh approval of exact observation required')
    return dict(format=1,scope='LAT_ONLY_OPERATOR_REVIEWED_PLAN_NOT_APPLIED',evidence_sha256=fingerprint(evidence),expires_at=evidence['observed_at']+300,
        statement='INSERT INTO customer_bindings(environment,account,customer) VALUES (?,?,?) ON CONFLICT DO NOTHING',
        parameters=['lat',server_identity,customer],
        verification_statement='SELECT customer FROM customer_bindings WHERE environment=? AND account=?',
        verification_parameters=['lat',server_identity],expected_customer=customer,
        grants_created=False,remote_applied=False,production_enrollment_supported=False)

def validate_in_local_database(connection,reviewed_plan):
    """Synthetic rehearsal only; immutable constraints must be present in the supplied test DB."""
    if reviewed_plan.get('scope')!='LAT_ONLY_OPERATOR_REVIEWED_PLAN_NOT_APPLIED':raise ValueError('Reviewed LAT plan required')
    with connection:
        connection.execute(reviewed_plan['statement'],reviewed_plan['parameters'])
        rows=connection.execute(reviewed_plan['verification_statement'],reviewed_plan['verification_parameters']).fetchall()
        if rows!=[(reviewed_plan['expected_customer'],)]:raise ValueError('Existing ownership conflict; never reassign')
