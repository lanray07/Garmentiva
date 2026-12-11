"""Offline intake checks for a future scanner evidence packet; never enables recognition.

Hashes establish file identity, not authenticity, legal clearance or model accuracy.
Even a structurally complete packet requires independent review and device testing.
"""
import argparse
import hashlib
import json
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
DEFAULT = ROOT / 'recognition/evidence.json'
REQUIRED_FILES = ('weights', 'class_map', 'data_rights', 'model_rights',
                  'independent_evaluation', 'safety_acceptance_policy', 'fire_device_results',
                  'dataset_manifest', 'predictions')


def inspect(packet, directory):
    problems = []
    if type(packet.get('schema_version')) is not int or packet['schema_version'] != 1:
        problems.append('Unsupported evidence schema')
    # There is deliberately no flag in this tool that authorizes runtime enablement.
    if packet.get('runtime_enabled') is not False or packet.get('enabled_classes') != []:
        problems.append('Runtime recognition/classes must remain disabled')
    if not isinstance(packet.get('model_id'), str) or not packet['model_id'].strip():
        problems.append('Missing versioned model identifier')
    classes = packet.get('proposed_classes')
    if (not isinstance(classes, list) or not classes or
            any(not isinstance(c, str) or not c.strip() for c in classes) or
            len(set(classes)) != len(classes)):
        problems.append('Proposed classes must be nonempty unique identifiers')
    artifacts = packet.get('artifacts')
    if not isinstance(artifacts, dict):
        artifacts = {}
        problems.append('Missing artifacts object')
    directory = directory.resolve()
    for key in REQUIRED_FILES:
        entry = artifacts.get(key)
        if not isinstance(entry, dict):
            problems.append(f'{key}: missing artifact')
            continue
        name, digest = entry.get('path'), entry.get('sha256')
        if not isinstance(name, str) or not name.strip():
            problems.append(f'{key}: missing relative path')
            continue
        relative = Path(name)
        path = (directory / relative).resolve()
        if relative.is_absolute() or not path.is_relative_to(directory):
            problems.append(f'{key}: artifact must stay inside packet directory')
            continue
        if not isinstance(digest, str) or not re.fullmatch('[0-9a-f]{64}', digest):
            problems.append(f'{key}: missing SHA-256')
        elif not path.is_file():
            problems.append(f'{key}: file absent')
        elif hashlib.sha256(path.read_bytes()).hexdigest() != digest:
            problems.append(f'{key}: SHA-256 mismatch')
        elif path.stat().st_size == 0:
            problems.append(f'{key}: empty evidence file')
    # No statistical thresholds or rights approvals are inferred from existence.
    return {'schema_version': 1, 'intake_complete': not problems,
            'runtime_enabled': False, 'submission_ready': False,
            'scope': 'File identity and packet completeness only; independent content review required',
            'blockers': problems}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--manifest', type=Path, default=DEFAULT)
    parser.add_argument('--expect-blocked', action='store_true',
                        help='CI guard: require the checked-in unconfigured packet and disabled runtime')
    args = parser.parse_args()
    try:
        packet = json.loads(args.manifest.read_text(encoding='utf-8'))
        if not isinstance(packet, dict):
            raise ValueError('Manifest must be an object')
        report = inspect(packet, args.manifest.parent)
    except (ValueError, OSError, TypeError) as error:
        parser.error(str(error))
    print(json.dumps(report, indent=2))
    if args.expect_blocked:
        return 0 if (not report['intake_complete'] and packet.get('runtime_enabled') is False
                     and packet.get('enabled_classes') == []) else 1
    return 0 if report['intake_complete'] else 1


if __name__ == '__main__':
    raise SystemExit(main())
