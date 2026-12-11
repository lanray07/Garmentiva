"""Create version-pinned translation review packets; never certifies semantics."""
import argparse
import hashlib
import json
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
REQUIREMENTS = {
    'wash_unknown': 'Unknown is not permission to wash.',
    'wash_hand': 'Hand washing ONLY; no machine washing permission.',
    'wash_do_not_wash': 'Washing is prohibited; not a request to postpone washing.',
    'wash_professional_only': 'Professional garment cleaning ONLY; not household washing.',
    'restriction_unknown': 'Unknown or qualified instructions must not imply permission.',
    'restriction_allowed': 'Permission is explicit and WITHOUT additional restrictions.',
    'restriction_forbidden': 'An unambiguous prohibition.',
    'confirmation': 'User must check the original label; missing information remains unknown.',
    'recognition_blocked': 'Automatic recognition unavailable; photos are NOT interpreted by AI.',
    'candidate': 'Maximum temperature, never a target or guarantee; NO bleach; separately review drying and ironing.',
    'issue_unknown_wash': 'Unknown washing method blocks planning.',
    'issue_not_machine_washable': 'Separate hand-wash, do-not-wash and professional-cleaning garments.',
    'issue_special_instructions_review': 'Special instructions require individual review.',
    'stain_check_manufacturer': 'Incomplete care/fabric information requires manufacturer guidance before treatment.',
    'stain_do_not_mix': 'Do NOT mix products; bleach with ammonia/acids/other cleaners may release dangerous gases.',
    'stain_previous_treatment_review': 'Residues may remain; do NOT add another product; consult manufacturer or garment cleaner.',
    'stain_professional_help': 'Advice from a garment-cleaning professional; no chemical treatment from this app. No medical claim.',
    'stain_check_label_and_product': 'Check label AND product directions; app has NOT validated a treatment.',
    'onboarding_detail': 'Original label, all restrictions confirmed, uncertainty preserved, manual workflow needs no camera/mic.',
    'history_notice': 'Past records do NOT validate recognition; use current confirmed instructions.',
    'composition_notice': 'Unknown amounts stay unknown; composition NEVER overrides the care label.',
}


def source_strings(path):
    return {n.attrib['name']: ''.join(n.itertext()) for n in ET.parse(path).getroot() if n.tag == 'string'}


def fingerprint(source, target):
    return hashlib.sha256(json.dumps({'source': source, 'target': target}, ensure_ascii=False,
                                     sort_keys=True, separators=(',', ':')).encode()).hexdigest()


def build(root):
    source = source_strings(root / 'app/src/main/res/values/strings.xml')
    locales = {'en': source, 'fr': source_strings(root / 'app/src/main/res/values-fr/strings.xml')}
    for path in sorted((root / 'localization/drafts').glob('*.json')):
        if path.name != 'coverage-report.json':
            locales[path.stem] = json.loads(path.read_text(encoding='utf-8'))
    corrections = json.loads((root / 'localization/safety-editorial-corrections.json').read_text(encoding='utf-8'))
    for locale, entries in corrections.items():
        for key, text in entries.items():
            if locales[locale][key] != text:
                raise ValueError(f'Editorial correction not applied: {locale}/{key}')
    outputs = {}
    report = {'independent_safety_review': 'BLOCKED', 'automatic_semantic_certification': False,
              'keys_per_locale': len(REQUIREMENTS), 'locales': {}}
    for locale, translations in sorted(locales.items()):
        rows = ['# Garmentiva safety wording review — ' + locale, '',
                'Status: **BLOCKED — independent review required**. This is a review packet, not approval.', '',
                'Reviewer: record name, language competence, garment-care expertise, date, findings and decisions.',
                'Check every negation, restriction, qualification and placeholder against the original label workflow.',
                'Review in context on device, including speech and accessibility. Do not infer safety from coverage.', '']
        hashes = {}
        for key, instruction in REQUIREMENTS.items():
            target = translations[key]
            hashes[key] = fingerprint(source[key], target)
            rows += ['## ' + key, '', 'Required meaning: ' + instruction, '',
                     'English: ' + source[key], '', 'Target: ' + target, '',
                     'Source/target SHA-256: `' + hashes[key] + '`', '',
                     'Decision: PENDING · Reviewer: PENDING · Context test: PENDING', '']
        outputs[f'{locale}.md'] = '\n'.join(rows).rstrip('\n') + '\n'
        report['locales'][locale] = {'review': 'BLOCKED', 'source_target_sha256': hashes}
    outputs['review-status.json'] = json.dumps(report, ensure_ascii=False, indent=2) + '\n'
    return outputs


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    destination = ROOT / 'localization/safety-review'
    destination.mkdir(parents=True, exist_ok=True)
    for name, content in build(ROOT).items():
        path = destination / name
        if args.check:
            if not path.exists() or path.read_text(encoding='utf-8') != content:
                raise ValueError('Stale safety review packet: ' + name)
        else:
            path.write_text(content, encoding='utf-8', newline='\n')
    print('17 review packets current; independent review remains BLOCKED.')


if __name__ == '__main__':
    main()
