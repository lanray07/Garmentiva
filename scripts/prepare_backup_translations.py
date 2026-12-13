"""Generate all 17 backup UI drafts; this never approves translation meaning."""
import argparse
from pathlib import Path
import xml.etree.ElementTree as ET
from evaluate_recognition import read_json
from prepare_translation_drafts import android_text
from validate_localization import LOCALES, placeholders

ROOT = Path(__file__).resolve().parents[1]
def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--check',action='store_true');args=parser.parse_args()
    source=read_json(ROOT/'localization/backup-copy.json');keys=source['keys'];locales=source['locales']
    if source['status']!='UNREVIEWED_DRAFTS' or len(keys)!=19 or len(set(keys))!=19 or set(locales)!=set(LOCALES) or any(not key.startswith('backup_') for key in keys): raise ValueError('Expected exact backup draft set')
    for locale,values in locales.items():
        if len(values)!=len(keys) or any(not isinstance(v,str) or not v.strip() for v in values):raise ValueError('Invalid backup copy')
        for original,value in zip(locales['en'],values):
            if placeholders(original)!=placeholders(value):raise ValueError('Backup arguments differ: '+locale)
        node=ET.Element('resources')
        for key,value in zip(keys,values):ET.SubElement(node,'string',name=key).text=android_text(value)
        ET.indent(node,space='    ');content=ET.tostring(node,encoding='utf-8',xml_declaration=True)+b'\n'
        path=ROOT/('app/src/main/res' if locale in {'en','fr'} else 'localization/backup-res')/LOCALES[locale]/'backup.xml'
        if args.check:
            if not path.exists() or path.read_bytes().replace(b'\r\n',b'\n')!=content:raise ValueError('Stale backup resources: '+locale)
        else:path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(content)
    print('17 backup locales / 323 strings current; human review remains required')
if __name__=='__main__':main()
