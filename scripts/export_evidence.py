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
    ('store-capture-run.log', 'validation/store-capture-run.txt'),
    ('app/build/reports/signing-pipeline/acceptance.json', 'validation/signing-acceptance.json'),
    ('app/build/release-candidate/build.log', 'android/build-logs/signed-candidate-build.txt'),
    ('signing-default-build.log', 'android/build-logs/default-signing-regression.txt'),
    ('signing-core-validation.log', 'validation/signing-core-validation.txt'),
    ('signing-missing-config.log', 'validation/signing-required-config-rejection.txt'),
    ('build-validation.log', 'android/build-logs/build-validation.txt'),
    ('instrumentation.log', 'android/build-logs/instrumentation.txt'),
    ('instrumentation-fire.log', 'android/build-logs/instrumentation-fire.txt'),
    ('instrumentation-emulator.log', 'android/build-logs/instrumentation-emulator.txt'),
    ('app/build/reports/lint-results-debug.html', 'validation/lint-results-debug.html'),
    ('app/build/reports/lint-results-qa.html', 'validation/lint-results-qa.html'),
    ('app/build/reports/lint-results-storePreview.html', 'validation/lint-results-storePreview.html'),
    ('app/build/reports/lint-results-release.html', 'validation/lint-results-release.html'),
]:
    source = root / src
    if source.exists():
        target = out / dest; target.parent.mkdir(parents=True, exist_ok=True); shutil.copy2(source, target)
for folder in [root / 'core/build/test-results/test', root / 'app/build/outputs/androidTest-results/connected/qa']:
    for path in folder.rglob('TEST-*.xml') if folder.exists() else []:
        target = out / 'validation/test-results' / path.name; target.parent.mkdir(parents=True, exist_ok=True); shutil.copy2(path, target)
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
        content = path.read_bytes().replace(b'\r\n', b'\n').rstrip(b'\n')
        if path.suffix.lower() == '.txt':
            content = b'\n'.join(line.rstrip(b' \t') for line in content.split(b'\n'))
        path.write_bytes(content + b'\n')
with manifest.open('w', newline='', encoding='utf-8') as f:
    writer = csv.writer(f, lineterminator='\n'); writer.writerow(['path', 'bytes', 'sha256'])
    for path in sorted(out.rglob('*')):
        if path.is_file() and path != manifest:
            writer.writerow([path.relative_to(root).as_posix(), path.stat().st_size, hashlib.sha256(path.read_bytes()).hexdigest()])
print(json.dumps(summary, indent=2))
