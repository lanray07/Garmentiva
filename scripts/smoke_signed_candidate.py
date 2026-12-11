"""A bounded first-launch check on the named disposable release emulator; never a physical device."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

from verify_release_candidate import ROOT, verify


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--sdk', type=Path, required=True)
    parser.add_argument('--apk', type=Path, required=True)
    parser.add_argument('--certificate', required=True)
    parser.add_argument('--serial', default='emulator-5562')
    args = parser.parse_args()
    if not args.serial.startswith('emulator-'):
        parser.error('Only an emulator may be targeted; physical devices are excluded')
    adb = args.sdk / 'platform-tools' / ('adb.exe' if os.name == 'nt' else 'adb')

    def command(*parts, binary=False):
        result = subprocess.run([str(adb), '-s', args.serial, *parts], capture_output=True, timeout=45)
        if result.returncode:
            raise RuntimeError(f'ADB command failed: {result.stderr.decode(errors="replace")[:500]}')
        return result.stdout if binary else result.stdout.decode('utf-8', errors='replace').strip()

    name = command('emu', 'avd', 'name').splitlines()[0]
    if name != 'GarmentivaRelease_API36' or command('shell', 'getprop', 'ro.kernel.qemu') != '1':
        raise RuntimeError('Not the explicitly named disposable release-check AVD')
    if command('shell', 'getprop', 'sys.boot_completed') != '1':
        raise RuntimeError('Release-check emulator has not booted')
    installed = command('shell', 'pm', 'list', 'packages', '-u', 'com.garmentiva.app').splitlines()
    if 'package:com.garmentiva.app' in installed:
        raise RuntimeError('Product package or retained product data already exists; no installation performed')
    verification = verify(args.apk, args.sdk, args.certificate)
    out = ROOT / 'deliverables/validation/release-candidate-smoke'
    out.mkdir(parents=True, exist_ok=True)
    install = command('install', str(args.apk.resolve()))
    if 'Success' not in install:
        raise RuntimeError('APK installation did not report success')
    launch = command('shell', 'am', 'start', '-W', '-n', 'com.garmentiva.app/.MainActivity')
    (out / 'launch.txt').write_text(launch + '\n', encoding='utf-8', newline='\n')
    if 'Status: ok' not in launch:
        raise RuntimeError('Candidate did not launch successfully')

    def snapshot(label):
        command('shell', 'uiautomator', 'dump', '/sdcard/garmentiva-release-smoke.xml')
        xml = command('exec-out', 'cat', '/sdcard/garmentiva-release-smoke.xml')
        root = ET.fromstring(xml)
        (out / f'{label}.xml').write_text(xml + '\n', encoding='utf-8', newline='\n')
        (out / f'{label}.png').write_bytes(command('exec-out', 'screencap', '-p', binary=True))
        return root

    root = snapshot('01-onboarding')
    buttons = [node for node in root.iter('node') if node.get('text') == 'Start caring' and node.get('package') == 'com.garmentiva.app']
    if len(buttons) != 1:
        raise RuntimeError('The expected fresh-install onboarding button is not visible')
    bounds = re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', buttons[0].get('bounds', ''))
    if not bounds:
        raise RuntimeError('Onboarding button has no valid bounds')
    x1, y1, x2, y2 = map(int, bounds.groups())
    command('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
    for attempt in range(3):
        root = snapshot('02-home')
        texts = [node.get('text') for node in root.iter('node') if node.get('package') == 'com.garmentiva.app']
        if 'Active garments: 0' in texts and 'Garmentiva' in texts:
            break
        if attempt == 2:
            raise RuntimeError('Home screen did not show the expected empty product state')
        time.sleep(1)
    report = {'app_version': verification['app_version'], 'apk_sha256': verification['apk_sha256'],
              'certificate_sha256': args.certificate, 'emulator': name, 'serial': args.serial,
              'api': command('shell', 'getprop', 'ro.build.version.sdk'), 'product_absent_before_install': True,
              'installed': True, 'first_launch_status': 'ok', 'onboarding_completed': True, 'empty_home_visible': True,
              'physical_device_modified': False, 'submission_ready': False,
              'limitations': 'First-launch/onboarding/empty-home smoke only; not full journeys, voice/camera/IAP/recognition or Fire certification.'}
    (out / 'smoke.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8', newline='\n')
    print(json.dumps(report, indent=2))


if __name__ == '__main__':
    main()
