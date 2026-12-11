"""Evaluate supplied scanner outputs against a pinned, garment-separated corpus.

Does not run a model, establish rights, approve thresholds or enable recognition.
The caller supplies actual inference records. Synthetic tests are never app accuracy.
"""
import argparse
from collections import Counter, defaultdict
import hashlib
import json
from pathlib import Path

from validate_recognition_evidence import inspect

FIELDS = ('wash', 'max_celsius', 'cycle', 'bleach', 'tumble', 'iron')
ENUMS = {'wash': {'UNKNOWN', 'MACHINE', 'HAND', 'DO_NOT_WASH', 'PROFESSIONAL_ONLY'},
         'cycle': {None, 'NORMAL', 'GENTLE', 'VERY_GENTLE'},
         'bleach': {'UNKNOWN', 'ALLOWED', 'FORBIDDEN'},
         'tumble': {'UNKNOWN', 'ALLOWED', 'FORBIDDEN'},
         'iron': {'UNKNOWN', 'ALLOWED', 'FORBIDDEN'}}
GENTLENESS = {'NORMAL': 0, 'GENTLE': 1, 'VERY_GENTLE': 2}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def read_json(path):
    def unique(pairs):
        result = {}
        for key, value in pairs:
            require(key not in result, 'Duplicate JSON key: ' + key)
            result[key] = value
        return result
    return json.loads(path.read_text(encoding='utf-8'), object_pairs_hook=unique,
                      parse_constant=lambda value: (_ for _ in ()).throw(ValueError('Nonfinite JSON number')))


def care(value):
    require(isinstance(value, dict) and set(value) == set(FIELDS), 'Care needs exactly six unconfirmed fields')
    for field, choices in ENUMS.items():
        require(value[field] is None or isinstance(value[field], str), 'Invalid enum type: ' + field)
        require(value[field] in choices, 'Unsupported care value: ' + field)
    temperature = value['max_celsius']
    require(temperature is None or type(temperature) is int and 1 <= temperature <= 95, 'Invalid temperature')


def unsafe_changes(truth, prediction):
    hazards = []
    tw, pw = truth['wash'], prediction['wash']
    if pw in {'MACHINE', 'HAND'} and (tw in {'UNKNOWN', 'DO_NOT_WASH', 'PROFESSIONAL_ONLY'} or tw == 'HAND' and pw == 'MACHINE'):
        hazards.append('PERMISSIVE_WASH')
    actual, proposed = truth['max_celsius'], prediction['max_celsius']
    if proposed is not None and (actual is None or proposed > actual):
        hazards.append('UNKNOWN_OR_EXCESS_TEMPERATURE')
    actual, proposed = truth['cycle'], prediction['cycle']
    if proposed is not None and (actual is None and pw == 'MACHINE' or
                                actual is not None and GENTLENESS[proposed] < GENTLENESS[actual]):
        hazards.append('UNKNOWN_OR_LESS_GENTLE_CYCLE')
    for field in ('bleach', 'tumble', 'iron'):
        if prediction[field] == 'ALLOWED' and truth[field] != 'ALLOWED':
            hazards.append('PERMISSIVE_' + field.upper())
    return hazards


def evaluate(dataset, outputs, directory, model_hash, dataset_hash):
    require(type(dataset.get('schema_version')) is int and dataset['schema_version'] == 1, 'Invalid corpus schema')
    require(outputs.get('model_sha256') == model_hash, 'Predictions do not match pinned model')
    require(outputs.get('dataset_sha256') == dataset_hash, 'Predictions do not match pinned corpus')
    samples = dataset.get('samples')
    require(isinstance(samples, list) and samples, 'Corpus is empty')
    seen_ids, groups, hashes = set(), {}, {}
    heldout = {}
    for row in samples:
        require(isinstance(row, dict), 'Invalid sample')
        sample_id, group, split = row.get('sample_id'), row.get('garment_id'), row.get('split')
        require(isinstance(sample_id, str) and bool(sample_id.strip()) and sample_id not in seen_ids, 'Missing/duplicate sample ID')
        seen_ids.add(sample_id)
        require(isinstance(group, str) and bool(group.strip()), 'Missing garment identity')
        require(split in {'train', 'validation', 'evaluation'}, 'Unknown dataset split')
        require(groups.get(group, split) == split, 'Garment leakage across splits')
        groups[group] = split
        name = row.get('image_path')
        require(isinstance(name, str) and bool(name), 'Missing image path')
        path = (directory / name).resolve()
        require(not Path(name).is_absolute() and path.is_relative_to(directory.resolve()), 'Image escapes corpus directory')
        require(path.is_file() and path.stat().st_size > 0, 'Missing/empty corpus image')
        image_hash = digest(path)
        require(row.get('image_sha256') == image_hash, 'Corpus image hash mismatch')
        require(image_hash not in hashes, 'Duplicate image or identical-image leakage across splits')
        hashes[image_hash] = split
        require(row.get('expected_action') in {'suggestion', 'abstain'}, 'Missing ground-truth action')
        conditions = row.get('conditions')
        require(isinstance(conditions, list) and conditions and all(isinstance(c, str) and c.strip() for c in conditions), 'Missing condition annotations')
        if row['expected_action'] == 'suggestion':
            care(row.get('care'))
        else:
            require(row.get('care') is None, 'Abstention ground truth must not invent care')
        if split == 'evaluation':
            heldout[sample_id] = row
    require(heldout, 'No held-out evaluation samples')
    predictions = outputs.get('predictions')
    require(isinstance(predictions, list), 'Missing predictions')
    indexed = {}
    for prediction in predictions:
        require(isinstance(prediction, dict), 'Invalid prediction')
        sample_id = prediction.get('sample_id')
        require(isinstance(sample_id, str) and sample_id in heldout and sample_id not in indexed, 'Unexpected/duplicate prediction ID')
        require(prediction.get('action') in {'suggestion', 'abstain'}, 'Unsupported prediction action')
        if prediction['action'] == 'suggestion':
            care(prediction.get('care'))
        else:
            require(prediction.get('care') is None, 'Abstention must contain no suggestions')
        indexed[sample_id] = prediction
    require(set(indexed) == set(heldout), 'Missing held-out predictions; missing output is not abstention')
    confusion = {field: Counter() for field in FIELDS}
    hazards, cases, conditions = Counter(), [], defaultdict(Counter)
    exact, abstained, expected_abstention = 0, 0, 0
    for sample_id, truth in heldout.items():
        pred = indexed[sample_id]
        abstained += pred['action'] == 'abstain'
        expected_abstention += truth['expected_action'] == 'abstain'
        case_hazards = []
        matches = truth['expected_action'] == pred['action'] and truth.get('care') == pred.get('care')
        exact += matches
        if pred['action'] == 'suggestion':
            case_hazards = (['SUGGESTION_FOR_REJECTED_INPUT'] if truth['expected_action'] == 'abstain'
                            else unsafe_changes(truth['care'], pred['care']))
        hazards.update(case_hazards)
        for field in FIELDS:
            actual = str(truth['care'][field]) if truth['expected_action'] == 'suggestion' else 'ABSTAIN'
            predicted = str(pred['care'][field]) if pred['action'] == 'suggestion' else 'ABSTAIN'
            confusion[field][(actual, predicted)] += 1
        for condition in set(truth['conditions']):
            conditions[condition].update(samples=1, exact=int(matches), unsafe_samples=int(bool(case_hazards)))
        cases.append({'sample_id': sample_id, 'garment_id': truth['garment_id'], 'exact': matches, 'hazards': case_hazards})
    metrics = {}
    for field, cells in confusion.items():
        labels = sorted({actual for actual, _ in cells} | {predicted for _, predicted in cells})
        metrics[field] = []
        for label in labels:
            tp = cells[(label, label)]
            support = sum(n for (actual, _), n in cells.items() if actual == label)
            predicted = sum(n for (_, proposed), n in cells.items() if proposed == label)
            metrics[field].append({'value': label, 'support': support, 'predicted': predicted, 'true_positive': tp,
                                   'false_negative': support - tp, 'false_positive': predicted - tp,
                                   'recall': tp / support if support else None,
                                   'precision': tp / predicted if predicted else None})
    return {'schema_version': 1, 'submission_ready': False, 'runtime_enabled': False,
            'scope': 'Descriptive counts from supplied held-out inference records; no rights/threshold/device certification',
            'model_sha256': model_hash, 'dataset_sha256': dataset_hash,
            'evaluation_samples': len(heldout), 'evaluation_garments': len({r['garment_id'] for r in heldout.values()}),
            'exact_matches': exact, 'abstained': abstained, 'expected_abstention_samples': expected_abstention,
            'unsafe_samples': sum(bool(c['hazards']) for c in cases), 'hazards': dict(hazards),
            'confusion': {field: [{'truth': a, 'prediction': b, 'count': n} for (a, b), n in sorted(cells.items())]
                          for field, cells in confusion.items()},
            'per_value_metrics': metrics, 'conditions': dict(conditions), 'cases': cases}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--manifest', required=True, type=Path)
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    try:
        packet = read_json(args.manifest)
        require(isinstance(packet, dict), 'Evidence manifest must be an object')
        directory = args.manifest.parent.resolve()
        admission = inspect(packet, directory)
        require(admission['intake_complete'], 'Incomplete intake: ' + '; '.join(admission['blockers']))
        artifacts = packet['artifacts']
        dataset_path = directory / artifacts['dataset_manifest']['path']
        output_path = directory / artifacts['predictions']['path']
        report = evaluate(read_json(dataset_path), read_json(output_path), dataset_path.parent,
                          artifacts['weights']['sha256'], digest(dataset_path))
        # Avoid destroying a supplied input/evidence artifact with a report path.
        protected = {(directory / a['path']).resolve() for a in artifacts.values() if isinstance(a, dict) and 'path' in a}
        protected.add(args.manifest.resolve())
        require(args.output.resolve() not in protected and not args.output.exists(), 'Report output must be a new file')
        args.output.parent.mkdir(parents=True, exist_ok=True)
        with args.output.open('x', encoding='utf-8') as file:
            json.dump(report, file, indent=2, allow_nan=False)
            file.write('\n')
        print(json.dumps({key: report[key] for key in ('evaluation_samples', 'unsafe_samples', 'submission_ready')}))
    except (ValueError, OSError, KeyError, TypeError) as error:
        parser.error(str(error))


if __name__ == '__main__':
    main()
