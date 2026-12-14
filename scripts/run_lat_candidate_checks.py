"""Run exact signed LAT guard checks only on the named disposable emulator.

Never installs on Fire, clears data, uninstalls, opens checkout or signs into Amazon.
An existing main-package install must have the exact same pinned certificate.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET
from verify_release_candidate import ROOT, verify, run_tool


def safe_health_xml(raw):
    """Keep diagnostic structure/ANR IDs; never publish screen text or input values."""
    root = ET.fromstring(raw)
    allowed = {'resource-id', 'class', 'package', 'bounds', 'enabled', 'checked', 'clickable', 'focused', 'password'}
    for node in root.iter():
        values = {key: value for key, value in node.attrib.items() if key in allowed}
        node.attrib.clear(); node.attrib.update(values)
        node.text = None; node.tail = None
    return ET.tostring(root, encoding='utf-8', xml_declaration=True) + b'\n'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--sdk', type=Path, required=True)
    parser.add_argument('--certificate', required=True)
    parser.add_argument('--serial', default='emulator-5562')
    parser.add_argument('--avd', choices=['GarmentivaRelease_API36','GarmentivaRollback_API36'],default='GarmentivaRelease_API36')
    parser.add_argument('--configured', action='store_true', help='Also exercise the configured live rejection/relay endpoint')
    parser.add_argument('--live-session', action='store_true', help='Observe an already signed-in real owner; never start or simulate authentication')
    parser.add_argument('--cancel-signin', action='store_true', help='Three anonymous browser cancellation/return cycles; refuses saved owner tokens')
    args = parser.parse_args()
    if args.live_session and args.cancel_signin: parser.error('Choose either existing-session observation or anonymous cancellation')
    if (args.live_session or args.cancel_signin) and not args.configured: parser.error('Authentication checks require --configured')
    installed_target = args.live_session or args.cancel_signin
    if not re.fullmatch(r'emulator-[0-9]+', args.serial): parser.error('Only an explicit emulator is permitted')
    args.certificate = args.certificate.lower().replace(':', '')
    if not re.fullmatch('[0-9a-f]{64}', args.certificate): parser.error('Pinned certificate required')
    output_name = 'main-package-live-auth' if args.live_session else 'main-package-auth-cancel' if args.cancel_signin else 'main-package-lat'
    out = ROOT / 'deliverables/validation' / output_name
    out.mkdir(parents=True, exist_ok=True)
    (out / 'results.json').write_text(json.dumps(dict(scope='Current signed LAT check preflight',complete=False,
        failure='PREFLIGHT_OR_RUN_INCOMPLETE',emulator=args.avd,submission_ready=False),indent=2)+'\n',encoding='utf-8')
    (out / 'instrumentation.txt').write_text('Current invocation: instrumentation has not started.\n',encoding='utf-8')
    adb = args.sdk / 'platform-tools' / ('adb.exe' if os.name == 'nt' else 'adb')
    tools = args.sdk / 'build-tools/35.0.0'
    aapt = tools / ('aapt.exe' if os.name == 'nt' else 'aapt')
    signer = tools / ('apksigner.bat' if os.name == 'nt' else 'apksigner')
    device = [str(adb), '-s', args.serial]
    def command(*parts):
        return subprocess.check_output(device + list(parts), text=True, encoding='utf-8', errors='replace', timeout=60).strip()
    if command('emu', 'avd', 'name').splitlines()[0] != args.avd or command('shell', 'getprop', 'ro.kernel.qemu') != '1':
        raise ValueError('Unexpected device; no installation attempted')
    folder = ROOT / 'deliverables/android/lat-candidate'
    apk = folder / 'Garmentiva-lat-candidate.apk'; tests = folder / 'Garmentiva-lat-checks.apk'
    verification = verify(apk, args.sdk, args.certificate, lat=True)
    if verification['lat_configuration']['configured'] != args.configured:
        raise ValueError('Configured/unconfigured scenario must match the exact artifact')
    if not re.search(r"^package: name='com.garmentiva.app.test' ", run_tool(aapt, 'dump', 'badging', tests), re.M):
        raise ValueError('Unexpected test package')
    manifest = run_tool(aapt, 'dump', 'xmltree', tests, 'AndroidManifest.xml')
    if not re.search(r'android:targetPackage[^=]*="com\.garmentiva\.app"', manifest): raise ValueError('Foreign instrumentation target')
    def certificate(path):
        result = run_tool(signer, 'verify', '--print-certs', path)
        if re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]+)$', result, re.M) != [args.certificate]:
            raise ValueError('Certificate mismatch; preserve existing package/data')
    certificate(tests)
    private = ROOT / 'app/build/lat-candidate'; private.mkdir(parents=True, exist_ok=True)
    preserved = []
    for package in ['com.garmentiva.app', 'com.garmentiva.app.test']:
        if 'package:' + package not in command('shell', 'pm', 'list', 'packages', '-u', package).splitlines():
            continue
        found = command('shell', 'pm', 'path', package)
        if found:
            lines = found.splitlines()
            if len(lines) != 1 or not lines[0].startswith('package:/data/app/') or not lines[0].endswith('/base.apk'):
                raise ValueError('Unexpected installed APK path; preserve existing package')
            local = private / (package + '-before.apk')
            command('pull', lines[0].removeprefix('package:'), str(local))
            certificate(local); preserved.append(package)
            if installed_target and package == 'com.garmentiva.app':
                verification = verify(local, args.sdk, args.certificate, lat=True)
                if not verification['lat_configuration']['configured']:
                    raise ValueError('The installed real-session target must be configured')
    if installed_target and 'com.garmentiva.app' not in preserved:
        raise ValueError('Observe an existing signed-in installation; no target installation attempted')
    # Fail closed before any health check: a failed preflight must never leave
    # a prior run's successful results.json looking like the current outcome.
    (out / 'results.json').write_text(json.dumps(dict(scope='Current signed LAT check preflight',complete=False,
        failure='PREFLIGHT_OR_RUN_INCOMPLETE',apk_sha256=verification['apk_sha256'],
        test_apk_sha256=hashlib.sha256(tests.read_bytes()).hexdigest(),emulator=args.avd,submission_ready=False),indent=2)+'\n',encoding='utf-8')
    (out / 'instrumentation.txt').write_text('Current invocation: instrumentation has not started.\n',encoding='utf-8')
    def health(name):
        command('shell', 'uiautomator', 'dump', '/sdcard/garmentiva-lat-health.xml')
        raw = command('shell', 'cat', '/sdcard/garmentiva-lat-health.xml')
        (private / (output_name + '-' + name + '-private.xml')).write_bytes((raw + '\n').encode())
        (out / (name + '.xml')).write_bytes(safe_health_xml(raw))
        if any(n.get('resource-id', '').endswith(('/aerr_wait', '/aerr_close', '/aerr_restart')) for n in ET.fromstring(raw).iter('node')):
            raise ValueError('Emulator error/ANR dialog; inspect retained health snapshot')
    health('health-before')
    for path in ([tests] if installed_target else [apk, tests]):
        if 'Success' not in command('install', '-r', str(path.resolve())): raise ValueError('Installation did not succeed')
    classes = 'com.garmentiva.app.LatCandidateTest'
    if args.configured: classes += ',com.garmentiva.app.LatConfiguredEndpointTest'
    expected = 7 if args.configured else 6
    if args.live_session:
        classes = 'com.garmentiva.app.LatExistingSessionTest'
        expected = 1
    elif args.cancel_signin:
        classes = 'com.garmentiva.app.LatAuthorizationCancelTest'
        expected = 1
    with (out / 'instrumentation.txt').open('wb') as stream:
        status = subprocess.run(device + ['shell', 'am', 'instrument', '-w', '-r', '-e', 'class',
            classes, 'com.garmentiva.app.test/androidx.test.runner.AndroidJUnitRunner'],
            stdout=stream, stderr=subprocess.STDOUT, timeout=300)
    raw = (out / 'instrumentation.txt').read_text(encoding='utf-8', errors='replace')
    passed = len(re.findall('^INSTRUMENTATION_STATUS_CODE: 0$', raw, re.M))
    health('health-after')
    terminal = 'OK (1 test)' if expected == 1 else f'OK ({expected} tests)'
    complete = status.returncode == 0 and passed == expected and terminal in raw
    report = dict(scope='Signed main-package identity/locale/checkout/report gates; optional hosted negative checks; not live IAP',
        complete=complete, configured=args.configured, expected_tests=expected, terminal_successes=passed, apk_sha256=verification['apk_sha256'],
        test_apk_sha256=hashlib.sha256(tests.read_bytes()).hexdigest(), certificate_sha256=args.certificate,
        device=args.serial, emulator=args.avd, pinned_packages_inspected=preserved,
        pinned_packages_upgraded=[package for package in preserved if not (installed_target and package == 'com.garmentiva.app')],
        clear_or_uninstall_commands_used=False, physical_fire_modified=False, live_purchase_tested=False,
        live_restore_tested=False, live_fulfilment_tested=False, submission_ready=False)
    if args.live_session:
        report.update(scope='Existing real encrypted main-package session and hosted unbound-access checks only; not live IAP',
            real_authenticated_session_observed=complete, target_apk_installed_by_runner=False)
    elif args.cancel_signin:
        report.update(scope='Anonymous real-browser cancel/return responsiveness; no owner login or live IAP',
            anonymous_cancellation_loop_passed=complete, target_apk_installed_by_runner=False)
    (out / 'results.json').write_bytes((json.dumps(report, indent=2) + '\n').encode())
    print(json.dumps(report)); return 0 if complete else 1


if __name__ == '__main__':
    raise SystemExit(main())
