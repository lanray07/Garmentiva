"""Validate/generate report copy for EN/FR and 15 QA-only unreviewed drafts."""
import argparse
import xml.etree.ElementTree as ET
from pathlib import Path
from evaluate_recognition import read_json
from prepare_translation_drafts import android_text
from validate_localization import LOCALES

ROOT = Path(__file__).resolve().parents[1]

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    source = read_json(ROOT / 'localization/report-copy.json')
    keys, locales = source['keys'], source['locales']
    if source['status'] != 'UNREVIEWED_DRAFTS' or len(keys) != 14 or len(set(keys)) != 14 or set(locales) != set(LOCALES):
        raise ValueError('Expected exact 17-locale report set')
    if any(not key.startswith('reports_') for key in keys): raise ValueError('Unexpected report key')
    for locale, strings in locales.items():
        if len(strings) != len(keys) or any(not isinstance(x, str) or not x.strip() or '%' in x for x in strings):
            raise ValueError('Invalid report copy: ' + locale)
        root = ET.Element('resources')
        for key, value in zip(keys, strings): ET.SubElement(root, 'string', name=key).text = android_text(value)
        ET.indent(root, space='    ')
        content = ET.tostring(root, encoding='utf-8', xml_declaration=True) + b'\n'
        base = ROOT / ('app/src/main/res' if locale in {'en', 'fr'} else 'localization/report-res')
        target = base / LOCALES[locale] / 'reports.xml'
        if args.check:
            if not target.exists() or target.read_bytes().replace(b'\r\n', b'\n') != content:
                raise ValueError('Stale report resource: ' + locale)
        else:
            target.parent.mkdir(parents=True, exist_ok=True); target.write_bytes(content)
    print('17 report locales / 238 strings current; drafts are not human-approved.')

if __name__ == '__main__': main()
