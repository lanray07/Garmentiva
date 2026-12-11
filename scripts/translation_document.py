"""Round-trip numbered public UI strings through the official document translator.

This prepares/imports files only. It does not call a translation API or certify meaning.
"""
import argparse
import json
import re
import zipfile
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
W = 'http://schemas.openxmlformats.org/wordprocessingml/2006/main'

def entries():
    result = {}
    for node in ET.parse(ROOT / 'app/src/main/res/values/strings.xml').getroot():
        if node.tag == 'string': result[node.attrib['name']] = node.text or ''
        elif node.tag == 'plurals':
            for item in node: result[node.attrib['name'] + '.' + item.attrib['quantity']] = item.text or ''
    return result

def prepare(path):
    document = ET.Element(f'{{{W}}}document'); body = ET.SubElement(document, f'{{{W}}}body')
    for index, value in enumerate(entries().values(), 1):
        paragraph = ET.SubElement(body, f'{{{W}}}p'); run = ET.SubElement(paragraph, f'{{{W}}}r')
        ET.SubElement(run, f'{{{W}}}t').text = f'[{index:04d}] {value}'
    with zipfile.ZipFile(path, 'w', zipfile.ZIP_DEFLATED) as archive:
        archive.writestr('[Content_Types].xml', '<?xml version="1.0"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/></Types>')
        archive.writestr('_rels/.rels', '<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>')
        archive.writestr('word/document.xml', ET.tostring(document, encoding='utf-8', xml_declaration=True))

def import_document(path, locale, corrections=None):
    from validate_localization import placeholders, LOCALES
    if locale not in LOCALES or locale in {'en', 'fr'}: raise ValueError('Not a draft locale')
    with zipfile.ZipFile(path) as archive: document = ET.fromstring(archive.read('word/document.xml'))
    translated = {}
    for paragraph in document.iter(f'{{{W}}}p'):
        text = ''.join(paragraph.itertext()).strip()
        if not text: continue
        match = re.fullmatch(r'\[(\d{4})\]\s*(.+)', text, re.S)
        if not match: raise ValueError('Lost document marker: ' + text[:100])
        index = int(match[1])
        if index in translated: raise ValueError('Duplicate marker')
        translated[index] = match[2]
    source = entries()
    corrections = corrections or {}
    if set(corrections) - set(source): raise ValueError('Unknown correction keys')
    if set(translated) != set(range(1, len(source) + 1)): raise ValueError('Missing or extra paragraphs')
    result = {}
    for index, (key, value) in enumerate(source.items(), 1):
        target = corrections.get(key, translated[index])
        # Literal percent strings are not Java format strings.
        has_arguments = bool(re.search(r'%\d+\$', value))
        if placeholders(value, has_arguments) != placeholders(target, has_arguments): raise ValueError('Changed placeholders: ' + key)
        result[key] = target
    changed = sum(result[key].strip() != value.strip() for key, value in source.items())
    if changed < len(source) * 0.6:
        raise ValueError('Export is largely untranslated; refusing to create a language draft')
    output = ROOT / 'localization/drafts' / (locale + '.json')
    output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    print(locale, len(result), 'imported; independent semantic review remains required')

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('action', choices=['prepare', 'import']); parser.add_argument('file', type=Path)
    parser.add_argument('--locale')
    parser.add_argument('--corrections', type=Path, help='Explicit reviewed draft edits; still not independent semantic approval')
    args = parser.parse_args()
    if args.action == 'prepare': prepare(args.file)
    else:
        edits = json.loads(args.corrections.read_text(encoding='utf-8')).get(args.locale, {}) if args.corrections else None
        import_document(args.file, args.locale, edits)
