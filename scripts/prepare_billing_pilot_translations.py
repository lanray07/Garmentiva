"""Render measured 17-locale pilot diagnostics drafts; never approves safety meaning."""
import argparse
import json
from pathlib import Path
import xml.etree.ElementTree as ET
from prepare_translation_drafts import android_text
from validate_localization import LOCALES, placeholders

ROOT = Path(__file__).resolve().parents[1]

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--check',action='store_true');args=parser.parse_args()
    source=json.loads((ROOT/'localization/billing-pilot-copy.json').read_text(encoding='utf-8'))
    keys=source['keys'];locales=source['locales']
    assert source['status']=='UNREVIEWED_DRAFTS' and len(keys)==len(set(keys))==6 and set(locales)==set(LOCALES)
    for locale,folder in LOCALES.items():
        values=locales[locale];assert len(values)==len(keys) and all(isinstance(v,str) and v.strip() for v in values)
        root=ET.Element('resources')
        for key,value,original in zip(keys,values,locales['en']):
            assert placeholders(original)==placeholders(value)
            ET.SubElement(root,'string',name=key).text=android_text(value)
        ET.indent(root,space='    ');content=ET.tostring(root,encoding='utf-8',xml_declaration=True)+b'\n'
        path=ROOT/('app/src/main/res' if locale in {'en','fr'} else 'localization/billing-res')/folder/'billing-pilot.xml'
        if args.check:assert path.read_bytes().replace(b'\r\n',b'\n')==content,locale
        else:path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(content)
    print('17 pilot draft locales / 102 strings current; human review pending.')

if __name__=='__main__':main()
