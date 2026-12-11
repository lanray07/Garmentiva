"""Bounded same-certificate update smoke on the owned AVD; never clears product data."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

from verify_release_candidate import ROOT, verify, run_tool


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--sdk', type=Path, required=True)
    parser.add_argument('--apk', type=Path, required=True)
    parser.add_argument('--certificate', required=True)
    parser.add_argument('--expected-installed-sha256', required=True)
    parser.add_argument('--serial', default='emulator-5562')
    args = parser.parse_args()
    if not re.fullmatch(r'emulator-\d+', args.serial):
        parser.error('Only an explicitly identified emulator may be used')
    if not re.fullmatch(r'[0-9a-f]{64}', args.expected_installed_sha256):
        parser.error('Pin the exact previously verified installed APK SHA-256')
    adb = args.sdk / 'platform-tools' / ('adb.exe' if os.name == 'nt' else 'adb')

    def command(*parts, binary=False):
        result = subprocess.run([str(adb), '-s', args.serial, *map(str, parts)], capture_output=True, timeout=60)
        if result.returncode:
            raise RuntimeError(result.stderr.decode(errors='replace')[:500])
        return result.stdout if binary else result.stdout.decode('utf-8', errors='replace').strip()

    if command('emu', 'avd', 'name').splitlines()[0] != 'GarmentivaRelease_API36':
        raise RuntimeError('Not the owned release-test AVD; no installation performed')
    if command('shell', 'getprop', 'ro.kernel.qemu') != '1' or command('shell', 'getprop', 'sys.boot_completed') != '1':
        raise RuntimeError('Owned emulator must be fully booted')
    verification = verify(args.apk, args.sdk, args.certificate)
    out = ROOT / 'deliverables/validation/release-candidate-upgrade' / verification['app_version']
    out.mkdir(parents=True, exist_ok=True)
    paths = command('shell', 'pm', 'path', 'com.garmentiva.app').splitlines()
    if len(paths) != 1 or not paths[0].startswith('package:'):
        raise RuntimeError('Expected one installed product base APK; use the separate fresh-install harness otherwise')
    previous = command('exec-out', 'cat', paths[0][8:], binary=True)
    if hashlib.sha256(previous).hexdigest() != args.expected_installed_sha256:
        raise RuntimeError('Installed APK differs from the explicitly pinned fixture; no update performed')
    installed_copy = ROOT / 'app/build/release-candidate/installed-before-upgrade.apk'
    installed_copy.parent.mkdir(parents=True, exist_ok=True); installed_copy.write_bytes(previous)
    apksigner = args.sdk / 'build-tools/35.0.0' / ('apksigner.bat' if os.name == 'nt' else 'apksigner')
    signature = run_tool(apksigner, 'verify', '--print-certs', installed_copy)
    if re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]+)$', signature, re.M) != [args.certificate]:
        raise RuntimeError('Installed fixture certificate differs; no update performed')

    def uid():
        match = re.search(r'^package:com\.garmentiva\.app\s+uid:(\d+)$',
                          command('shell', 'pm', 'list', 'packages', '-U', 'com.garmentiva.app'), re.M)
        if not match: raise RuntimeError('Product UID is unavailable')
        return match.group(1)

    previous_uid = uid()
    if 'Success' not in command('install', '-r', args.apk.resolve()):
        raise RuntimeError('Same-certificate update failed; no uninstall/clear is attempted')
    if uid() != previous_uid: raise RuntimeError('Package UID changed unexpectedly')
    current_path = command('shell', 'pm', 'path', 'com.garmentiva.app').removeprefix('package:')
    if hashlib.sha256(command('exec-out', 'cat', current_path, binary=True)).hexdigest() != verification['apk_sha256']:
        raise RuntimeError('Installed APK does not match the verified candidate')
    launch = command('shell', 'am', 'start', '-W', '-n', 'com.garmentiva.app/.MainActivity')
    (out / 'launch.txt').write_text(launch + '\n', encoding='utf-8')
    if 'Status: ok' not in launch: raise RuntimeError('Updated candidate did not launch')

    def snapshot(label):
        command('shell', 'uiautomator', 'dump', '/sdcard/garmentiva-upgrade-smoke.xml')
        xml = command('exec-out', 'cat', '/sdcard/garmentiva-upgrade-smoke.xml')
        tree = ET.fromstring(xml)
        if any(node.get('resource-id', '').endswith(('/aerr_wait', '/aerr_close')) for node in tree.iter('node')):
            raise RuntimeError('OS ANR dialog invalidates this smoke check')
        (out / f'{label}.xml').write_text(xml + '\n', encoding='utf-8')
        (out / f'{label}.png').write_bytes(command('exec-out', 'screencap', '-p', binary=True))
        return tree

    tree = snapshot('01-upgraded-home')
    buttons = [node for node in tree.iter('node') if node.get('package') == 'com.garmentiva.app' and node.get('text') == 'More']
    if len(buttons) != 1: raise RuntimeError('Expected fixture language/navigation is unavailable')
    bounds = re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', buttons[0].get('bounds', ''))
    if not bounds: raise RuntimeError('More control has no visible bounds')
    x1, y1, x2, y2 = map(int, bounds.groups())
    if x2 <= x1 or y2 <= y1: raise RuntimeError('More control has empty bounds')
    command('shell', 'input', 'tap', (x1+x2)//2, (y1+y2)//2)
    for attempt in range(3):
        tree = snapshot('02-notification-settings')
        if any(node.get('text') == 'Laundry notifications' and node.get('package') == 'com.garmentiva.app' for node in tree.iter('node')): break
        if attempt == 2: raise RuntimeError('Current notification settings did not render')
        time.sleep(1)
    report = dict(verification, serial=args.serial, emulator='GarmentivaRelease_API36',
                  previous_apk_sha256=args.expected_installed_sha256, package_uid_preserved=True,
                  install_mode='same-certificate replace; no clear or uninstall', data_reset_requested=False,
                  updated_candidate_launched=True, current_notification_settings_visible=True,
                  physical_device_modified=False,
                  scope='Upgrade/launch/navigation smoke only; not complete data-preservation, product, Fire or feature acceptance')
    (out / 'smoke.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
    print(json.dumps(report, indent=2))


if __name__ == '__main__':
    main()
