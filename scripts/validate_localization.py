"""Check Android resource coverage/format integrity; never certify translation meaning."""
from collections import Counter
from datetime import datetime, timezone
import json
from pathlib import Path
import re
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
LOCALES = {'en': 'values', 'fr': 'values-fr', 'es': 'values-es', 'de': 'values-de',
           'it': 'values-it', 'pt-BR': 'values-pt-rBR', 'nl': 'values-nl', 'pl': 'values-pl',
           'ar': 'values-ar', 'hi': 'values-hi', 'ja': 'values-ja', 'ko': 'values-ko',
           'zh-Hans': 'values-b+zh+Hans', 'zh-Hant': 'values-b+zh+Hant', 'tr': 'values-tr',
           'id': 'values-in', 'sv': 'values-sv'}
QUANTITIES = {'zero', 'one', 'two', 'few', 'many', 'other'}
FORMAT = re.compile(r'%(?:(\d+)\$)?([-#+ 0,(<]*)(\d+)?(?:\.(\d+))?([tT][A-Za-z]|[bBhHsScCdoxXeEfgGaA%n])')


def require(condition, message):
    if not condition: raise ValueError(message)


def placeholders(text, formatted=True):
    if not formatted: return Counter()
    # A plain getString() resource may contain a literal trailing percent (20%).
    # Once arguments occur, all percent sequences must be valid format tokens.
    if not FORMAT.search(text) and not re.search(r'%(?:\d+\$|[A-Za-z<])', text):
        return Counter()
    tokens, end = [], 0
    for match in FORMAT.finditer(text):
        require('%' not in text[end:match.start()], 'Invalid format sequence')
        index, flags, _, _, conversion = match.groups()
        if conversion not in {'%', 'n'}:
            require(index is not None and int(index) > 0 and '<' not in flags,
                    'Use explicit positive argument indices')
            tokens.append((int(index), conversion.lower()))
        end = match.end()
    require('%' not in text[end:], 'Unescaped percent in formatted text')
    return Counter(tokens)


def read_resources(path):
    tree = ET.parse(path).getroot()
    require(tree.tag == 'resources', 'Expected resources root')
    result, seen = {}, set()
    for node in tree:
        if node.tag not in {'string', 'plurals'}: continue
        name = node.get('name')
        require(name and name not in seen, 'Missing/duplicate resource name: ' + str(name))
        seen.add(name)
        if node.get('translatable') == 'false': continue
        formatted = node.get('formatted') != 'false'
        if node.tag == 'string':
            entries = {'value': ''.join(node.itertext())}
        else:
            entries = {}
            for item in node.findall('item'):
                quantity = item.get('quantity')
                require(quantity in QUANTITIES and quantity not in entries, 'Invalid/duplicate plural quantity: ' + name)
                entries[quantity] = ''.join(item.itertext())
            require('other' in entries, 'Missing plural other: ' + name)
        require(all(value.strip() for value in entries.values()), 'Empty translation: ' + name)
        signatures = {key: placeholders(value, formatted) for key, value in entries.items()}
        result[name] = {'kind': node.tag, 'entries': entries, 'signatures': signatures}
    return result


def compare(base, translated):
    missing, errors = [], []
    total = sum(len(resource['entries']) for resource in base.values())
    covered = 0
    for name, source in base.items():
        target = translated.get(name)
        if target is None:
            missing.extend(name if key == 'value' else name + '.' + key for key in source['entries'])
            continue
        if source['kind'] != target['kind']:
            errors.append(name + ': resource type differs')
            continue
        expected = source['signatures'].get('other', source['signatures'].get('value'))
        for quantity, signature in target['signatures'].items():
            if signature != source['signatures'].get(quantity, expected):
                errors.append(name + '.' + quantity + ': arguments differ')
        covered += len(source['entries'])
    errors.extend('Unknown key: ' + key for key in sorted(set(translated) - set(base)))
    return {'translated': covered, 'total': total, 'missing': sorted(missing),
            'placeholder_errors': errors, 'status': 'PASS' if not missing and not errors else 'BLOCKED'}


def validate(res):
    base = read_resources(res / 'values/strings.xml')
    report = {'date': datetime.now(timezone.utc).date().isoformat(),
              'safety_semantic_review': 'BLOCKED', 'locales': {}}
    for locale, folder in LOCALES.items():
        path = res / folder / 'strings.xml'
        try:
            translated = read_resources(path) if path.exists() else {}
            data = compare(base, translated)
        except (ValueError, ET.ParseError) as error:
            data = {'translated': 0, 'total': sum(len(v['entries']) for v in base.values()),
                    'missing': [], 'placeholder_errors': [str(error)], 'status': 'BLOCKED'}
        data['android_resource_directory'] = folder
        data['semantic_review'] = 'BLOCKED'
        report['locales'][locale] = data
    return report


def main():
    report = validate(ROOT / 'app/src/main/res')
    out = ROOT / 'deliverables/localization/validation/coverage.json'
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    print(json.dumps({locale: {k: v for k, v in data.items() if k not in {'missing', 'placeholder_errors'}}
                      for locale, data in report['locales'].items()}, indent=2))
    return int(any(data['placeholder_errors'] or locale in {'en', 'fr'} and data['status'] != 'PASS'
                   for locale, data in report['locales'].items()))


if __name__ == '__main__':
    raise SystemExit(main())
