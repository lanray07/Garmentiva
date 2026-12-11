"""Preserve Fire App Tester configuration around isolated QA callback checks.

No App Tester app data, other products, personal app records or transactions are cleared.
The optional test class asserts the actual SDK mode before exercising store callbacks.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--name', default='amazon-sandbox')
    args = parser.parse_args()
    if not args.serial.isalnum() or args.serial.startswith('emulator'): raise SystemExit('Specify a physical Fire test device')
    sdk = Path(os.environ.get('ANDROID_HOME', Path(os.environ['LOCALAPPDATA']) / 'Android/Sdk'))
    adb = sdk / 'platform-tools/adb.exe'
    device = [str(adb), '-s', args.serial]
    def command(*parts): return subprocess.check_output(device + list(parts))
    if command('get-state').strip() != b'device': raise SystemExit('Device unavailable')
    if b'package:com.amazon.sdktestclient' not in command('shell', 'pm', 'list', 'packages', 'com.amazon.sdktestclient'):
        raise SystemExit('Amazon App Tester is not installed')
    folder = ROOT / 'app/build/amazon-sandbox-private'
    folder.mkdir(parents=True, exist_ok=True)
    before = folder / 'catalog-before.json'
    # An existing catalog is required so preservation can be checked byte-for-byte.
    command('pull', '/sdcard/amazon.sdktester.json', str(before))
    original = before.read_bytes()
    catalog = json.loads(original)
    additions = json.loads((ROOT / 'store/test-catalog/amazon.sdktester.json').read_text())
    for sku, product in additions.items():
        if sku in catalog and catalog[sku] != product: raise SystemExit('Existing test SKU differs; catalog preserved')
        catalog[sku] = product
    merged = folder / 'catalog-merged.json'
    merged.write_text(json.dumps(catalog), encoding='utf-8')
    property_before = command('shell', 'getprop', 'debug.amazon.sandboxmode').decode().strip()
    if property_before not in {'', 'none', 'debug'}: raise SystemExit('Unexpected sandbox property; no changes made')
    status = None
    try:
        command('push', str(merged), '/sdcard/amazon.sdktester.json')
        command('shell', 'setprop', 'debug.amazon.sandboxmode', 'debug')
        # Fire API28 refuses the SDK's startService call when App Tester is idle.
        # Open the installed tester normally; do not whitelist background execution.
        launch = command('shell', 'am', 'start', '-W', '-n', 'com.amazon.sdktestclient/.MainActivity')
        if b'Status: ok' not in launch: raise RuntimeError('App Tester did not open; no checks run')
        status = subprocess.run([sys.executable, str(ROOT / 'scripts/run_device_validation.py'),
            '--serial', args.serial, '--name', args.name, '--class-filter',
            'com.garmentiva.app.AmazonSandboxTest', '--expected-tests', '3'], cwd=ROOT).returncode
    finally:
        command('push', str(before), '/sdcard/amazon.sdktester.json')
        command('shell', 'setprop debug.amazon.sandboxmode "' + property_before + '"')
        restored = folder / 'catalog-restored.json'
        command('pull', '/sdcard/amazon.sdktester.json', str(restored))
        property_after = command('shell', 'getprop', 'debug.amazon.sandboxmode').decode().strip()
        preserved = original == restored.read_bytes() and property_before == property_after
        receipt = {'catalog_restored_byte_for_byte': original == restored.read_bytes(),
            'catalog_before_sha256': hashlib.sha256(original).hexdigest(),
            'sandbox_property_restored': property_before == property_after,
            'instrumentation_exit_code': status, 'real_money_purchases': 0,
            'scope': 'Actual App Tester discovery, purchase/restore callbacks and purchase-blocking gate; no real purchase, verified entitlement or FULFILLED acknowledgement. Test-only UNAVAILABLE rejects QA receipts.'}
        (folder / 'preservation.json').write_text(json.dumps(receipt, indent=2) + '\n')
        if not preserved: raise SystemExit('App Tester configuration restoration failed; preserve private backup')
    return status or 0

if __name__ == '__main__': raise SystemExit(main())
