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

ROOT = Path(__file__).resolve().parents[1]


def run_tool(tool, *args):
    result = subprocess.run([str(tool), *map(str, args)], capture_output=True, text=True, encoding='utf-8', errors='replace')
    if result.returncode:
        raise ValueError(f'{tool.name} failed (exit {result.returncode}): {result.stderr.strip()[:1000]}')
    return result.stdout


def verify(apk, sdk, expected_certificate):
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
    expected_code = re.search(r'versionCode = (\d+)', build).group(1)
    if not package or package.groups() != ('com.garmentiva.app', expected_code, expected_version):
        raise ValueError('Wrong product package or version; QA/preview/stale APKs are rejected')
    if 'application-debuggable' in badging:
        raise ValueError('Debuggable APKs are rejected')
    if "uses-permission: name='android.permission.INTERNET'" in badging:
        raise ValueError('Unexpected network permission in this offline candidate')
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
        'artifact': 'Garmentiva-local-signing-candidate.apk', 'bytes': apk.stat().st_size,
        'apk_sha256': hashlib.sha256(apk.read_bytes()).hexdigest(),
        'certificate_sha256': expected_certificate, 'signature_verified': True,
        'debuggable': False, 'internet_permission': False, 'min_api': 26, 'target_api': 35,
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
    args = parser.parse_args()
    try:
        report = verify(args.apk.resolve(), args.sdk.resolve(), args.expected_certificate)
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
