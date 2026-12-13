"""Verify an actual local release candidate; a valid signature does not establish store readiness."""
import argparse
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time
import zipfile

ROOT = Path(__file__).resolve().parents[1]


def run_tool(tool, *args):
    result = subprocess.run([str(tool), *map(str, args)], capture_output=True, text=True, encoding='utf-8', errors='replace')
    if result.returncode:
        raise ValueError(f'{tool.name} failed (exit {result.returncode}): {result.stderr.strip()[:1000]}')
    return result.stdout


def verify(apk, sdk, expected_certificate, *, lat=False, lat_checkout=False):
    if lat_checkout and not lat:
        raise ValueError('Checkout verification is LAT-only')
    if not apk.is_file():
        raise ValueError('APK is missing')
    expected_certificate = expected_certificate.lower().replace(':', '')
    if not re.fullmatch('[0-9a-f]{64}', expected_certificate):
        raise ValueError('An explicit SHA-256 certificate fingerprint is required')
    build_tools = sdk / 'build-tools/35.0.0'
    aapt = build_tools / ('aapt.exe' if os.name == 'nt' else 'aapt')
    apksigner = build_tools / ('apksigner.bat' if os.name == 'nt' else 'apksigner')
    badging = run_tool(aapt, 'dump', 'badging', apk)
    package = re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", badging, re.M)
    build = (ROOT / 'app/build.gradle.kts').read_text(encoding='utf-8')
    expected_version = re.search(r'versionName = "([^"]+)"', build).group(1)
    if lat: expected_version += '-lat'
    expected_code = re.search(r'versionCode = (\d+)', build).group(1)
    if not package or package.groups() != ('com.garmentiva.app', expected_code, expected_version):
        raise ValueError('Wrong product package or version; QA/preview/stale APKs are rejected')
    if 'application-debuggable' in badging:
        raise ValueError('Debuggable APKs are rejected')
    internet = "uses-permission: name='android.permission.INTERNET'" in badging
    if internet != lat:
        raise ValueError('Network permission does not match the explicitly selected candidate variant')
    lat_configuration = None
    if lat:
        manifest = run_tool(aapt, 'dump', 'xmltree', apk, 'AndroidManifest.xml')
        if 'com.garmentiva.app.qa' in manifest or 'net.openid.appauth.RedirectUriReceiverActivity' not in manifest or \
                not re.search(r'android:scheme[^=]*="com\.garmentiva\.app"', manifest) or \
                not re.search(r'android:host[^=]*="oauth"', manifest) or '/callback' not in manifest:
            raise ValueError('LAT must contain the exact main-package OAuth callback, not QA')
        with zipfile.ZipFile(apk) as archive:
            public_key = archive.read('assets/AppstoreAuthenticationKey.pem')
        if public_key != (ROOT / 'amazon-iap/src/main/assets/AppstoreAuthenticationKey.pem').read_bytes():
            raise ValueError('LAT Amazon public authentication key mismatch')
        table = run_tool(build_tools / ('aapt2.exe' if os.name == 'nt' else 'aapt2'), 'dump', 'resources', apk)
        def scalar(name):
            found = re.search(r'^    resource \S+ ' + re.escape(name) + r'\r?\n((?:      .*\r?\n)*)', table, re.M)
            if not found: raise ValueError('Missing LAT configuration: ' + name)
            lines = found.group(1).strip().splitlines()
            if len(lines) != 1 or not lines[0].startswith('() '): raise ValueError('Unexpected configuration overrides')
            return lines[0][3:]
        if scalar('bool/commercial_lat') != 'true' or scalar('bool/billing_checkout_enabled') != str(lat_checkout).lower():
            raise ValueError('LAT marker and explicit checkout expectation required')
        pilot_account=json.loads(scalar('string/billing_pilot_account'))
        pilot_customer=json.loads(scalar('string/billing_pilot_customer_hash'))
        pilot_expires=json.loads(scalar('string/billing_pilot_expires'))
        if lat_checkout:
            if (not re.fullmatch('[a-f0-9]{64}',pilot_account) or not re.fullmatch('[a-f0-9]{64}',pilot_customer)
                or not pilot_expires.isdigit() or not 0<int(pilot_expires)-time.time()<=604800):
                raise ValueError('Complete current exact-owner LAT permit required')
        elif pilot_account or pilot_customer or pilot_expires!='0':raise ValueError('Disabled LAT must not retain owner permit')
        client = json.loads(scalar('string/qa_lwa_client_id')); host = json.loads(scalar('string/qa_lat_base_uri'))
        qa_client = 'amzn1.application-oa2-client.46e779fca46e4180bdaa07ec110a111f'
        if client == qa_client or bool(client) != bool(host): raise ValueError('Commercial configuration cannot reuse QA or be partial')
        # Keep public identity metadata in its registration record, separate from
        # artifact fingerprints; report only the verified configuration state here.
        lat_configuration = {'public_client_configured': bool(client),
            'public_client_registration': 'store/commercial-lat-client-proposal.json' if client else None,
            'host': host, 'configured': bool(client and host), 'checkout_enabled': lat_checkout}
        if lat_checkout and not lat_configuration['configured']:raise ValueError('Checkout requires configured host/client')
    if "sdkVersion:'26'" not in badging or "targetSdkVersion:'35'" not in badging:
        raise ValueError('Unexpected minimum/target API values')
    signature = run_tool(apksigner, 'verify', '--verbose', '--print-certs', apk)
    if not re.search(r'^Verified using v2 scheme.*: true$', signature, re.M):
        raise ValueError('APK Signature Scheme v2 is required for this API 26+ candidate')
    digests = re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]+)$', signature, re.M)
    if digests != [expected_certificate]:
        raise ValueError('Signing certificate does not match the pinned candidate fingerprint')
    if 'CN=Android Debug' in signature:
        raise ValueError('Android debug signing keys are rejected')
    return {
        'verified_at_utc': datetime.now(timezone.utc).isoformat(),
        'app_version': expected_version, 'version_code': int(expected_code), 'package': package.group(1),
        'artifact': 'Garmentiva-lat-candidate.apk' if lat else 'Garmentiva-local-signing-candidate.apk', 'bytes': apk.stat().st_size,
        'apk_sha256': hashlib.sha256(apk.read_bytes()).hexdigest(),
        'certificate_sha256': expected_certificate, 'signature_verified': True,
        'debuggable': False, 'internet_permission': internet, 'min_api': 26, 'target_api': 35,
        'variant': 'main-package-lat' if lat else 'offline-release',
        'lat_configuration': lat_configuration,
        'signature_schemes': [line.strip() for line in signature.splitlines() if line.startswith('Verified using')],
        'submission_ready': False, 'certificate_registered_with_store': False,
        'limitations': ['Local candidate key only; owner review and recoverable backup required before adopting it',
                        'Product, recognition, licensing, localization and other documented release gates remain open',
                        'Signature verification is not device testing, export certification or store approval'],
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--apk', type=Path, required=True)
    parser.add_argument('--sdk', type=Path, required=True)
    parser.add_argument('--expected-certificate', required=True)
    parser.add_argument('--output', type=Path)
    parser.add_argument('--lat', action='store_true', help='Explicit network-enabled main-package LAT checks; never weakens the offline default')
    parser.add_argument('--lat-checkout', action='store_true', help='Explicit reviewed expiring owner-permit artifact; never the default')
    args = parser.parse_args()
    try:
        if args.lat_checkout and not args.lat:raise ValueError('Checkout is LAT-only')
        report = verify(args.apk.resolve(), args.sdk.resolve(), args.expected_certificate, lat=args.lat, lat_checkout=args.lat_checkout)
    except (OSError, ValueError) as error:
        print(f'REJECTED: {error}', file=sys.stderr)
        return 1
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8', newline='\n')
    print(json.dumps(report, indent=2))
    return 0


if __name__ == '__main__':
    sys.exit(main())
