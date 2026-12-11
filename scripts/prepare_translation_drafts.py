"""Generate complete QA-only Android resources from unreviewed translation drafts."""
import argparse
import copy
import hashlib
import json
import re
from pathlib import Path
import tempfile
import xml.etree.ElementTree as ET

from validate_localization import LOCALES, compare, read_resources, placeholders
from evaluate_recognition import read_json

ROOT = Path(__file__).resolve().parents[1]
PLURAL_FORMS = {
    'ar': ['zero', 'one', 'two', 'few', 'many', 'other'],
    'pl': ['one', 'few', 'many', 'other'],
    **{locale: ['one', 'many', 'other'] for locale in ['es', 'it', 'pt-BR']},
    **{locale: ['other'] for locale in ['id', 'ja', 'ko', 'zh-Hans', 'zh-Hant']},
}

def android_text(text):
    # XML escaping does not escape Android's resource quote syntax.
    return re.sub(r'''(?<!\\)(['"])''', r'\\\1', text)


def render(source, translations, locale):
    tree = copy.deepcopy(source)
    keys = set()
    for node in tree:
        if node.tag == 'string':
            key = node.attrib['name']; keys.add(key)
            if '%' in translations[key] and not placeholders(node.text or '', node.get('formatted') != 'false'):
                node.set('formatted', 'false')  # Literal percent text, never a formatter argument.
            node.text = android_text(translations[key])
        elif node.tag == 'plurals':
            for item in node:
                key = node.attrib['name'] + '.' + item.attrib['quantity']; keys.add(key)
            forms = PLURAL_FORMS.get(locale, ['one', 'other'])
            name = node.attrib['name']
            node[:] = []
            for quantity in forms:
                text = translations[name + '.' + (quantity if quantity in {'one', 'other'} else 'other')]
                if locale == 'ar':
                    text = {'reminder_minutes': 'الدقائق المتبقية للتذكير: %1$d',
                            'recorded_wear_days': 'أيام الارتداء المسجلة: %1$d'}[name]
                elif locale == 'pl':
                    text = {'reminder_minutes': {'one': 'Przypomnienie za %1$d minutę', 'few': 'Przypomnienie za %1$d minuty', 'many': 'Przypomnienie za %1$d minut', 'other': 'Przypomnienie za %1$d minuty'},
                            'recorded_wear_days': {'one': '%1$d zarejestrowany dzień noszenia', 'few': '%1$d zarejestrowane dni noszenia', 'many': '%1$d zarejestrowanych dni noszenia', 'other': '%1$d zarejestrowanego dnia noszenia'}}[name][quantity]
                ET.SubElement(node, 'item', quantity=quantity).text = android_text(text)
    if set(translations) != keys: raise ValueError('Draft must contain exactly the source translation keys')
    ET.indent(tree, space='    ')
    return ET.tostring(tree, encoding='utf-8', xml_declaration=True) + b'\n'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    source_path = ROOT / 'app/src/main/res/values/strings.xml'
    source = ET.parse(source_path).getroot()
    base = read_resources(source_path)
    report = {'source_sha256': hashlib.sha256(source_path.read_bytes().replace(b'\r\n', b'\n')).hexdigest(),
              'independent_safety_review': 'BLOCKED', 'packaged_in_product_release': False, 'locales': {}}
    for file in sorted((ROOT / 'localization/drafts').glob('*.json')):
        if file.name == 'coverage-report.json': continue
        locale = file.stem
        if locale not in LOCALES or locale in {'en', 'fr'}: raise ValueError('Unexpected draft locale')
        translations = read_json(file)
        if not isinstance(translations, dict) or any(not isinstance(v, str) for v in translations.values()):
            raise ValueError('Translations must map keys to text')
        source_entries = {name if quantity == 'value' else name + '.' + quantity: text
                          for name, resource in base.items() for quantity, text in resource['entries'].items()}
        changed = sum(translations.get(key, '').strip() != text.strip() for key, text in source_entries.items())
        if changed < len(source_entries) * 0.6: raise ValueError('Draft is largely untranslated: ' + locale)
        content = render(source, translations, locale)
        with tempfile.TemporaryDirectory() as folder:
            temp = Path(folder) / 'strings.xml'; temp.write_bytes(content)
            result = compare(base, read_resources(temp))
        if result['status'] != 'PASS': raise ValueError(str(result))
        target = ROOT / 'localization/drafts/res' / LOCALES[locale] / 'strings.xml'
        if args.check:
            if not target.exists() or target.read_bytes().replace(b'\r\n', b'\n') != content:
                raise ValueError('Stale generated draft: ' + locale)
        else:
            target.parent.mkdir(parents=True, exist_ok=True); target.write_bytes(content)
        report['locales'][locale] = dict(result, machine_generated=True, independent_review=False,
                                         plural_categories=PLURAL_FORMS.get(locale, ['one', 'other']),
                                         resource_sha256=hashlib.sha256(content).hexdigest())
    if not report['locales']: raise ValueError('No translation drafts')
    target = ROOT / 'localization/drafts/coverage-report.json'
    rendered = (json.dumps(report, ensure_ascii=False, indent=2) + '\n').encode()
    if args.check:
        if target.read_bytes().replace(b'\r\n', b'\n') != rendered: raise ValueError('Stale draft coverage report')
    else: target.write_bytes(rendered)
    print(json.dumps({'drafts': list(report['locales']), 'all_entries': 'PASS', 'safety_review': 'BLOCKED', 'release_locales_added': 0}))


if __name__ == '__main__': main()
