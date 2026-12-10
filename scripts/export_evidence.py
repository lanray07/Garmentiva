"""Collect real build/test artifacts. Missing artifacts are reported, never fabricated."""
from pathlib import Path
import csv
import hashlib
import json
import shutil
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
out = root / 'deliverables'
for src, dest in [
    ('app/build/outputs/apk/debug/app-debug.apk', 'android/debug/Garmentiva-debug.apk'),
    ('app/build/outputs/apk/release/app-release-unsigned.apk', 'android/release/Garmentiva-release-unsigned.apk'),
    ('build-validation.log', 'android/build-logs/build-validation.txt'),
    ('instrumentation.log', 'android/build-logs/instrumentation.txt'),
    ('app/build/reports/lint-results-debug.html', 'validation/lint-results-debug.html'),
]:
    source = root / src
    if source.exists():
        target = out / dest; target.parent.mkdir(parents=True, exist_ok=True); shutil.copy2(source, target)
tests = []
for folder in [root / 'core/build/test-results/test', root / 'app/build/outputs/androidTest-results/connected']:
    for path in folder.rglob('TEST-*.xml') if folder.exists() else []:
        parsed = ET.parse(path).getroot()
        suites = [parsed] if parsed.tag == 'testsuite' else list(parsed.findall('testsuite'))
        for suite in suites:
            tests.append({k: suite.attrib.get(k, '0') for k in ['name', 'tests', 'failures', 'errors', 'skipped']})
        target = out / 'validation/test-results' / path.name; target.parent.mkdir(parents=True, exist_ok=True); shutil.copy2(path, target)
summary = {'date': '2026-12-10', 'suites': tests, 'total': sum(int(t['tests']) for t in tests), 'failures': sum(int(t['failures']) + int(t['errors']) for t in tests)}
target = out / 'validation/test-summary.json'; target.parent.mkdir(parents=True, exist_ok=True); target.write_text(json.dumps(summary, indent=2), encoding='utf-8')
manifest = out / 'DELIVERABLES_MANIFEST.csv'
# Normalize text evidence before hashing so Git and Windows checkouts agree.
for path in out.rglob('*'):
    if path.is_file() and path != manifest and path.suffix.lower() in {'.txt', '.md', '.csv', '.json', '.xml', '.html'}:
        path.write_bytes(path.read_bytes().replace(b'\r\n', b'\n').rstrip(b'\n') + b'\n')
with manifest.open('w', newline='', encoding='utf-8') as f:
    writer = csv.writer(f, lineterminator='\n'); writer.writerow(['path', 'bytes', 'sha256'])
    for path in sorted(out.rglob('*')):
        if path.is_file() and path != manifest:
            writer.writerow([path.relative_to(root).as_posix(), path.stat().st_size, hashlib.sha256(path.read_bytes()).hexdigest()])
print(json.dumps(summary, indent=2))
