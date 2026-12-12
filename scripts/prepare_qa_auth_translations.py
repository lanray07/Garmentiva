"""Generate QA-only auth copy, never release-language approval."""
import argparse
from pathlib import Path
import xml.etree.ElementTree as ET
from evaluate_recognition import read_json
from prepare_translation_drafts import android_text
from validate_localization import LOCALES

ROOT = Path(__file__).resolve().parents[1]

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    source = read_json(ROOT / 'localization/qa-auth-copy.json')
    keys, locales = source['keys'], source['locales']
    if (source['status'] != 'QA_ONLY_UNREVIEWED' or len(keys) != 11 or len(set(keys)) != len(keys)
            or set(locales) != set(LOCALES)):
        raise ValueError('Expected exact 17-locale QA-only copy set')
    for locale, strings in locales.items():
        if len(strings) != len(keys) or any(not isinstance(x, str) or not x.strip() or '%' in x for x in strings):
            raise ValueError('Invalid QA auth copy: ' + locale)
        root = ET.Element('resources')
        for key, value in zip(keys, strings):
            ET.SubElement(root, 'string', name=key).text = android_text(value)
        ET.indent(root, space='    ')
        content = ET.tostring(root, encoding='utf-8', xml_declaration=True) + b'\n'
        base = ROOT / ('app/src/qa/res' if locale in {'en', 'fr'} else 'localization/qa-auth-res')
        target = base / LOCALES[locale] / 'auth.xml'
        if args.check:
            if not target.exists() or target.read_bytes().replace(b'\r\n', b'\n') != content:
                raise ValueError('Stale QA auth resource: ' + locale)
        else:
            target.parent.mkdir(parents=True, exist_ok=True); target.write_bytes(content)
    print('17 QA auth locales / 187 strings current; independent review remains required.')

if __name__ == '__main__':
    main()
