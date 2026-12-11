"""Run real AndroidJUnitRunner tests only against verified isolated QA APKs.

The raw Android status stream is retained. JSON/JUnit cases are mechanical
translations of terminal per-test statuses; no timings or passes are invented.
Does not upload, submit, sign, modify product records, or certify release readiness.
"""
import argparse, hashlib, json, os, re, subprocess, time
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser()
parser.add_argument('--serial', required=True)
parser.add_argument('--class-filter')
parser.add_argument('--expected-tests', type=int, default=53)
parser.add_argument('--reset-qa', action='store_true')
parser.add_argument('--name', default='primary')
args = parser.parse_args()
if args.expected_tests < 1:
    parser.error('At least one expected test is required')
if args.class_filter and not all(re.fullmatch(r'[A-Za-z_][A-Za-z0-9_.]*(?:#[A-Za-z_][A-Za-z0-9_]*)?', item) for item in args.class_filter.split(',')):
    parser.error('Use only Java class names and optional #method filters')
sdk_hint = os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT')
if not sdk_hint:
    if 'LOCALAPPDATA' not in os.environ: raise SystemExit('Set ANDROID_HOME to the installed Android SDK')
    sdk_hint = str(Path(os.environ['LOCALAPPDATA'])/'Android/Sdk')
sdk = Path(sdk_hint)
suffix = '.exe' if os.name == 'nt' else ''
adb = sdk/('platform-tools/adb'+suffix)
aapt = sdk/('build-tools/35.0.0/aapt'+suffix)
apk = root/'app/build/outputs/apk/qa/app-qa.apk'
runner = root/'app/build/outputs/apk/androidTest/qa/app-qa-androidTest.apk'
def run(command):
    return subprocess.check_output([str(x) for x in command], text=True, encoding='utf-8', errors='replace').strip()

def require(condition, message):
    if not condition: raise SystemExit(message)
badging = run([aapt,'dump','badging',apk])
require(re.search(r"^package: name='com.garmentiva.app.qa' ",badging), 'Refusing non-QA target APK')
build = (root/'app/build.gradle.kts').read_text(encoding='utf-8')
version = re.search(r'versionName = "([^"]+)"',build).group(1)
require(f"versionName='{version}-qa'" in badging, 'Refusing stale QA APK')
require(re.fullmatch(r'[A-Za-z0-9_-]+',args.serial) and re.fullmatch(r'[A-Za-z0-9_-]+',args.name), 'Invalid serial or output name')
require(re.search(r"^package: name='com.garmentiva.app.qa.test' ",run([aapt,'dump','badging',runner])), 'Refusing non-QA runner')
xml = run([aapt,'dump','xmltree',runner,'AndroidManifest.xml'])
require(re.search(r'android:targetPackage[^=]*="com.garmentiva.app.qa"',xml), 'Refusing non-QA instrumentation target')
device = [adb,'-s',args.serial]
require(run(device+['get-state']) == 'device', 'Device is not available')
if args.serial.startswith('emulator-'):
    require(run(device+['emu','avd','name']).splitlines()[0]=='GarmentivaRelease_API36', 'Refusing unexpected AVD')
out = root/'app/build/device-validation'/args.serial/args.name
out.mkdir(parents=True,exist_ok=True)
def health(label):
    if not args.serial.startswith('emulator-'): return True
    remote = '/sdcard/garmentiva-qa-health.xml'
    run(device+['shell','uiautomator','dump',remote])
    data = run(device+['shell','cat',remote])
    (out/f'health-{label}.xml').write_text(data,encoding='utf-8')
    nodes = ET.fromstring(data).iter('node')
    bad = any(n.get('resource-id','').endswith(('/aerr_wait','/aerr_close','/aerr_restart')) for n in nodes)
    if bad:
        (out/f'health-{label}.png').write_bytes(subprocess.check_output([str(x) for x in device+['exec-out','screencap','-p']]))
    return not bad
require(health('before'), 'Owned emulator has an ANR dialog; validation refused')
print(run(device+['install','-r',apk]),flush=True)
print(run(device+['install','-r',runner]),flush=True)
if args.reset_qa:
    require(run(device+['shell','pm','clear','com.garmentiva.app.qa']) == 'Success', 'QA fixture reset failed')
command = device+['shell','am','instrument','-w','-r']
if args.class_filter: command += ['-e','class',args.class_filter]
command += ['com.garmentiva.app.qa.test/androidx.test.runner.AndroidJUnitRunner']
started = time.monotonic()
with (out/'instrumentation.txt').open('wb') as log:
    result = subprocess.run([str(x) for x in command],stdout=log,stderr=subprocess.STDOUT,timeout=600)
raw = (out/'instrumentation.txt').read_text(encoding='utf-8',errors='replace')
block = {}; cases = []
for line in raw.splitlines():
    if line.startswith('INSTRUMENTATION_STATUS: '):
        key,_,value = line[len('INSTRUMENTATION_STATUS: '):].partition('=')
        block[key] = value
    elif line.startswith('INSTRUMENTATION_STATUS_CODE: '):
        code = int(line.split(': ',1)[1])
        if code <= 0 and 'class' in block and 'test' in block:
            cases.append({'class':block['class'],'test':block['test'],'status_code':code,'stack':block.get('stack')})
        block = {}
failure_count = sum(x['status_code'] not in (0,-3,-4) for x in cases)
skips = sum(x['status_code'] in (-3,-4) for x in cases)
healthy = health('after')
complete = (healthy and result.returncode==0 and len(cases)==args.expected_tests and
    len({(x['class'],x['test']) for x in cases})==len(cases) and f'OK ({args.expected_tests} test' in raw and not failure_count and not skips)
report = {'app_version':version,'submission_ready':False,'scope':'Automated QA cases; not full product or store acceptance','serial':args.serial,'runner':'AndroidJUnitRunner raw status adapter','expected_tests':args.expected_tests,
    'device':{key:run(device+['shell','getprop',key]) for key in ['ro.product.model','ro.build.version.sdk','ro.build.fingerprint']},'emulator_health_ok':healthy,'tests':len(cases),'failures':failure_count,'skipped':skips,'complete':complete,
    'app_sha256':hashlib.sha256(apk.read_bytes()).hexdigest(),'test_apk_sha256':hashlib.sha256(runner.read_bytes()).hexdigest(),
    'animation_scales':{k:run(device+['shell','settings','get','global',k]) for k in ['window_animation_scale','transition_animation_scale','animator_duration_scale']},'elapsed_seconds':round(time.monotonic()-started,3),'cases':cases}
(out/'results.json').write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
suite = ET.Element('testsuite',name=args.serial,tests=str(len(cases)),failures=str(failure_count),skipped=str(skips))
for case in cases:
    node = ET.SubElement(suite,'testcase',classname=case['class'],name=case['test'])
    if case['status_code'] in (-3,-4): ET.SubElement(node,'skipped')
    elif case['status_code'] != 0: ET.SubElement(node,'failure').text=case['stack'] or 'See raw instrumentation output'
ET.ElementTree(suite).write(out/'results.xml',encoding='utf-8',xml_declaration=True)
print(json.dumps({k:report[k] for k in ['tests','failures','skipped','complete','elapsed_seconds']}),flush=True)
print(raw[-1800:] if not complete else raw[-150:],flush=True)
raise SystemExit(0 if complete else 1)
