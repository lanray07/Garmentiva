"""Verify XML key/placeholder coverage; cannot certify safety translation meaning."""
from pathlib import Path
import re
import json
from datetime import datetime, timezone
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
res = root / 'app/src/main/res'
def read(path):
    tree = ET.parse(path)
    values = {e.attrib['name']: ''.join(e.itertext()) for e in tree.findall('string')}
    assert len(values) == len(tree.findall('string')), f'Duplicate keys: {path}'
    for plural in tree.findall('plurals'):
        quantities = [item.attrib['quantity'] for item in plural.findall('item')]
        assert 'other' in quantities and len(quantities) == len(set(quantities)), f'Invalid plural: {path}'
        for item in plural.findall('item'):
            values[f"{plural.attrib['name']}.{item.attrib['quantity']}"] = ''.join(item.itertext())
    return values
base = read(res / 'values/strings.xml')
placeholder = re.compile(r'%\d+\$[dsf]')
report = {'date': datetime.now(timezone.utc).date().isoformat(), 'safety_semantic_review': 'BLOCKED', 'locales': {}}
for locale in ['en', 'fr', 'es', 'de', 'it', 'pt-BR', 'nl', 'pl', 'ar', 'hi', 'ja', 'ko', 'zh-Hans', 'zh-Hant', 'tr', 'id', 'sv']:
    path = res / ('values' if locale == 'en' else f'values-{locale}') / 'strings.xml'
    values = read(path) if path.exists() else {}
    missing = sorted(set(base) - set(values))
    mismatch = [key for key in set(base) & set(values) if sorted(placeholder.findall(base[key])) != sorted(placeholder.findall(values[key]))]
    report['locales'][locale] = {'translated': len(set(values) & set(base)), 'total': len(base), 'missing': missing, 'placeholder_errors': mismatch, 'status': 'PASS' if not missing and not mismatch else 'BLOCKED'}
    assert not mismatch, f'Broken placeholders in {locale}: {mismatch}'
out = root / 'deliverables/localization/validation/coverage.json'
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding='utf-8')
print(json.dumps({loc: {k: v for k,v in data.items() if k not in ('missing', 'placeholder_errors')} for loc,data in report['locales'].items()}, indent=2))
