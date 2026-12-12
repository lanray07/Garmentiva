"""Run only the separate network-denied developer OCR probe, never a product APK."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import time
import zipfile
import uuid
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = 'com.garmentiva.ocrprobe'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--name', default='ocr-parity')
    args = parser.parse_args()
    if not re.fullmatch(r'[A-Za-z0-9_-]+', args.serial) or not re.fullmatch(r'[A-Za-z0-9_-]+', args.name):
        parser.error('Explicit safe device/run identifiers required')
    sdk = Path(os.environ.get('ANDROID_HOME', Path(os.environ['LOCALAPPDATA']) / 'Android/Sdk'))
    adb = sdk / 'platform-tools/adb.exe'; aapt = sdk / 'build-tools/35.0.0/aapt.exe'
    device = [str(adb), '-s', args.serial]
    def run(command):
        return subprocess.check_output([str(p) for p in command], text=True, encoding='utf-8', errors='replace').strip()
    def require(value, message):
        if not value: raise SystemExit(message)
    require(run(device + ['get-state']) == 'device', 'Device unavailable')
    if args.serial.startswith('emulator-'):
        require(run(device + ['emu', 'avd', 'name']).splitlines()[0] == 'GarmentivaRelease_API36', 'Unexpected AVD')
    apk = ROOT / 'ocr-probe/build/outputs/apk/debug/ocr-probe-debug.apk'
    test = ROOT / 'ocr-probe/build/outputs/apk/androidTest/debug/ocr-probe-debug-androidTest.apk'
    permissions = {}
    for path, package in [(apk, PACKAGE), (test, PACKAGE + '.test')]:
        require(re.search(r"^package: name='" + re.escape(package) + "' ", run([aapt, 'dump', 'badging', path])), 'Refusing foreign APK')
        permissions[path.name] = run([aapt, 'dump', 'permissions', path])
        require('android.permission.INTERNET' not in permissions[path.name], 'Probe APK must not have Internet permission')
    require(re.search(r'android:targetPackage[^=]*="' + re.escape(PACKAGE) + '"',
                      run([aapt, 'dump', 'xmltree', test, 'AndroidManifest.xml'])), 'Foreign instrumentation target')
    with zipfile.ZipFile(test) as archive:
        manifest = json.loads(archive.read('assets/probe.json'))
        require(manifest.get('runtime_enabled') is False and len(manifest.get('cases', [])) == 8, 'Wrong reference manifest')
        require(hashlib.sha256(archive.read('assets/model.onnx')).hexdigest() == manifest['model_sha256'], 'Wrong model bytes')
    out = ROOT / 'ocr-probe/build/device-validation' / args.serial / args.name
    out.mkdir(parents=True, exist_ok=True)
    def health(label):
        if not args.serial.startswith('emulator-'): return True
        remote = '/sdcard/garmentiva-ocr-probe-health.xml'
        run(device + ['shell', 'uiautomator', 'dump', remote])
        data = run(device + ['shell', 'cat', remote]); (out / ('health-' + label + '.xml')).write_text(data, encoding='utf-8')
        return not any(n.get('resource-id', '').endswith(('/aerr_wait', '/aerr_close', '/aerr_restart'))
                       for n in ET.fromstring(data).iter('node'))
    require(health('before'), 'Emulator ANR; no installation attempted')
    print(run(device + ['install', '-r', apk]), flush=True)
    print(run(device + ['install', '-r', test]), flush=True)
    run_id = uuid.uuid4().hex
    started = time.monotonic()
    with (out / 'instrumentation.txt').open('wb') as log:
        result = subprocess.run(device + ['shell', 'am', 'instrument', '-w', '-r', '-e', 'probe_run_id', run_id, '-e', 'class',
                                PACKAGE + '.OcrParityTest', PACKAGE + '.test/androidx.test.runner.AndroidJUnitRunner'],
                                stdout=log, stderr=subprocess.STDOUT, timeout=300)
    raw = (out / 'instrumentation.txt').read_text(encoding='utf-8', errors='replace')
    body = {}
    try:
        body = json.loads(run(device + ['shell', 'cat', '/sdcard/Android/data/' + PACKAGE + '/files/probe/ocr-parity.json']))
    except (subprocess.CalledProcessError, ValueError): pass
    current_report = body.get('run_id') == run_id
    if not current_report: body = {'current_run_report_missing': True}
    healthy = health('after')
    complete = result.returncode == 0 and len(re.findall(r'^INSTRUMENTATION_STATUS_CODE: 0$', raw, re.M)) == 1 and \
        'OK (1 test)' in raw and body.get('test_completed') is True and len(body.get('cases', [])) == 8 and healthy
    report = {'scope': 'One JUnit probe / eight synthetic text tensors; not care-symbol or garment accuracy',
              'serial': args.serial, 'device': {key: run(device + ['shell', 'getprop', key]) for key in
                  ['ro.product.model', 'ro.build.version.sdk', 'ro.build.fingerprint']},
              'app_sha256': hashlib.sha256(apk.read_bytes()).hexdigest(),
              'test_apk_sha256': hashlib.sha256(test.read_bytes()).hexdigest(),
              'complete': bool(complete), 'run_id': run_id, 'current_run_report_received': current_report, 'expected_junit_tests': 1, 'successful_junit_terminal_statuses': len(re.findall(r'^INSTRUMENTATION_STATUS_CODE: 0$', raw, re.M)), 'synthetic_model_cases': len(body.get('cases', [])),
              'elapsed_seconds': round(time.monotonic() - started, 3), 'runtime_enabled': False,
              'submission_ready': False, 'product_and_qa_packages_modified': False}
    (out / 'results.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
    (out / 'capability.json').write_text(json.dumps(body, indent=2) + '\n', encoding='utf-8')
    (out / 'permissions.json').write_text(json.dumps(permissions, indent=2) + '\n', encoding='utf-8')
    print(json.dumps(report))
    return 0 if complete else 1


if __name__ == '__main__':
    raise SystemExit(main())
