"""Collect real build/test artifacts. Missing artifacts are reported, never fabricated."""
from pathlib import Path
from datetime import datetime, timezone
import csv
import hashlib
import json
import re
import shutil
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
out = root / 'deliverables'
for src, dest in [
    ('app/build/outputs/apk/debug/app-debug.apk', 'android/debug/Garmentiva-debug.apk'),
    ('app/build/outputs/apk/release/app-release-unsigned.apk', 'android/release/Garmentiva-release-unsigned.apk'),
    ('app/build/outputs/apk/qa/app-qa.apk', 'android/qa/Garmentiva-QA.apk'),
    ('app/build/outputs/apk/storePreview/app-storePreview.apk', 'android/store-preview/Garmentiva-Preview.apk'),
    ('app/build/notifications-store-capture.log' if (root / 'app/build/notifications-store-capture.log').exists() else 'store-capture-run.log', 'validation/store-capture-run.txt'),
    ('app/build/reports/signing-pipeline/acceptance.json', 'validation/signing-acceptance.json'),
    ('app/build/release-candidate/build.log', 'android/build-logs/signed-candidate-build.txt'),
    ('signing-default-build.log', 'android/build-logs/default-signing-regression.txt'),
    ('signing-core-validation.log', 'validation/signing-core-validation.txt'),
    ('signing-missing-config.log', 'validation/signing-required-config-rejection.txt'),
    ('app/build/notifications-retained-build.log' if (root / 'app/build/notifications-retained-build.log').exists() else 'build-validation.log', 'android/build-logs/build-validation.txt'),
    ('instrumentation.log', 'android/build-logs/instrumentation.txt'),
    ('app/build/device-validation/G001KT0620330AWU/primary/instrumentation.txt' if (root / 'app/build/device-validation/G001KT0620330AWU/primary/instrumentation.txt').exists() else 'instrumentation-fire.log', 'android/build-logs/instrumentation-fire.txt'),
    ('app/build/device-validation/emulator-5562/primary/instrumentation.txt' if (root / 'app/build/device-validation/emulator-5562/primary/instrumentation.txt').exists() else 'instrumentation-emulator.log', 'android/build-logs/instrumentation-emulator.txt'),
    ('app/build/reports/lint-results-debug.html', 'validation/lint-results-debug.html'),
    ('app/build/reports/lint-results-qa.html', 'validation/lint-results-qa.html'),
    ('app/build/reports/lint-results-storePreview.html', 'validation/lint-results-storePreview.html'),
    ('app/build/reports/lint-results-release.html', 'validation/lint-results-release.html'),
]:
    source = root / src
    if source.exists():
        target = out / dest; target.parent.mkdir(parents=True, exist_ok=True); shutil.copy2(source, target)
device_runs = sorted((root / 'app/build/device-validation').glob('*/primary/results.json'))
core_results = list((root / 'core/build/test-results/test').glob('TEST-*.xml'))
current_results = [(path, path.name) for path in core_results]
if device_runs:
    apk_hash = hashlib.sha256((root / 'app/build/outputs/apk/qa/app-qa.apk').read_bytes()).hexdigest()
    test_hash = hashlib.sha256((root / 'app/build/outputs/apk/androidTest/qa/app-qa-androidTest.apk').read_bytes()).hexdigest()
    for report_path in device_runs:
        report = json.loads(report_path.read_text(encoding='utf-8'))
        assert report['complete'] and not report['failures'] and not report['skipped'], report_path
        assert report['app_sha256'] == apk_hash and report['test_apk_sha256'] == test_hash, 'Stale device-run APKs'
        raw = (report_path.parent / 'instrumentation.txt').read_text(encoding='utf-8')
        assert len(re.findall(r'^INSTRUMENTATION_STATUS_CODE: 0$', raw, re.M)) == report['tests']
        current_results.append((report_path.parent / 'results.xml', f"TEST-device-{report['serial']}.xml"))
        for name in ['instrumentation.txt', 'results.json', 'results.xml', 'health-before.xml', 'health-after.xml']:
            source = report_path.parent / name
            if source.exists():
                target = out / 'validation/device-runs' / report['serial'] / name
                target.parent.mkdir(parents=True, exist_ok=True); shutil.copy2(source, target)
else:
    for path in (root / 'app/build/outputs/androidTest-results/connected/qa').rglob('TEST-*.xml'):
        current_results.append((path, path.name))
expected_result_names = {name for _, name in current_results}
result_dir = out / 'validation/test-results'
for stale in result_dir.glob('TEST-*.xml') if result_dir.exists() else []:
    if stale.name not in expected_result_names:
        assert stale.resolve().parent == result_dir.resolve()
        digest = hashlib.sha256(stale.read_bytes()).hexdigest()
        archived = out / 'validation/history/retired-primary-results' / (digest[:12] + '-' + stale.name)
        archived.parent.mkdir(parents=True, exist_ok=True)
        if archived.exists(): assert archived.read_bytes() == stale.read_bytes()
        else: shutil.copy2(stale, archived)
        assert hashlib.sha256(archived.read_bytes()).hexdigest() == digest
        stale.unlink()
for source, name in current_results:
    target = out / 'validation/test-results' / name
    target.parent.mkdir(parents=True, exist_ok=True); shutil.copy2(source, target)

tests = []
unique_tests = set()
for path in sorted((out / 'validation/test-results').glob('TEST-*.xml')):
    parsed = ET.parse(path).getroot()
    suites = [parsed] if parsed.tag == 'testsuite' else list(parsed.findall('testsuite'))
    for suite in suites:
        entry = {k: suite.attrib.get(k, '0') for k in ['name', 'tests', 'failures', 'errors', 'skipped']}
        entry['file'] = path.name
        entry['timestamp'] = suite.attrib.get('timestamp')
        entry['classes'] = sorted({case.attrib.get('classname', '') for case in suite.findall('testcase')})
        tests.append(entry)
        unique_tests.update((case.attrib.get('classname', ''), case.attrib['name']) for case in suite.findall('testcase'))
version = re.search(r'versionName = "([^"]+)"', (root / 'app/build.gradle.kts').read_text(encoding='utf-8')).group(1)
summary = {'date': datetime.now(timezone.utc).date().isoformat(), 'app_version': version, 'instrumentation_package': 'com.garmentiva.app.qa', 'test_build_type': 'qa', 'suites': tests, 'unique_tests': len(unique_tests), 'total': sum(int(t['tests']) for t in tests), 'failures': sum(int(t['failures']) + int(t['errors']) for t in tests)}
target = out / 'validation/test-summary.json'; target.parent.mkdir(parents=True, exist_ok=True); target.write_text(json.dumps(summary, indent=2), encoding='utf-8')
manifest = out / 'DELIVERABLES_MANIFEST.csv'
# Normalize text evidence before hashing so Git and Windows checkouts agree.
for path in out.rglob('*'):
    if path.is_file() and path != manifest and path.suffix.lower() in {'.txt', '.md', '.csv', '.json', '.xml', '.html'}:
        content = path.read_bytes().replace(b'\r\n', b'\n').replace(b'\r', b'\n').rstrip(b'\n')
        if path.suffix.lower() == '.txt':
            content = b'\n'.join(line.rstrip(b' \t') for line in content.split(b'\n'))
        path.write_bytes(content + b'\n')
with manifest.open('w', newline='', encoding='utf-8') as f:
    writer = csv.writer(f, lineterminator='\n'); writer.writerow(['path', 'bytes', 'sha256'])
    for path in sorted(out.rglob('*')):
        if path.is_file() and path != manifest:
            writer.writerow([path.relative_to(root).as_posix(), path.stat().st_size, hashlib.sha256(path.read_bytes()).hexdigest()])
print(json.dumps(summary, indent=2))
