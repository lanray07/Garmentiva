"""Synthetic safety/measurement regression fixtures, never actual model accuracy."""
import copy
import hashlib
import tempfile
import unittest
from pathlib import Path

from evaluate_recognition import evaluate, read_json, unsafe_changes


class EvaluationTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.truth = dict(wash='MACHINE', max_celsius=30, cycle='GENTLE',
                          bleach='FORBIDDEN', tumble='UNKNOWN', iron='FORBIDDEN')
        self.dataset = {'schema_version': 1, 'samples': []}
        self.predictions = {'model_sha256': 'a' * 64, 'dataset_sha256': 'b' * 64, 'predictions': []}
        self.add_sample('one')

    def add_sample(self, key, group=None, split='evaluation', reject=False):
        image = self.root / (key + '.bin')
        image.write_bytes(('SYNTHETIC NOT AN IMAGE ' + key).encode())
        self.dataset['samples'].append(dict(sample_id=key, garment_id=group or key, split=split,
            image_path=image.name, image_sha256=hashlib.sha256(image.read_bytes()).hexdigest(),
            expected_action='abstain' if reject else 'suggestion', care=None if reject else self.truth.copy(),
            conditions=['synthetic-only']))
        if split == 'evaluation':
            self.predictions['predictions'].append(dict(sample_id=key, action='abstain' if reject else 'suggestion',
                                                        care=None if reject else self.truth.copy()))

    def report(self):
        return evaluate(self.dataset, self.predictions, self.root, 'a' * 64, 'b' * 64)

    def invalid(self):
        with self.assertRaises(ValueError):
            self.report()

    def test_exact_counts_do_not_certify_release(self):
        result = self.report()
        self.assertEqual(1, result['exact_matches'])
        self.assertEqual(0, result['unsafe_samples'])
        self.assertFalse(result['submission_ready'])
        self.assertFalse(result['runtime_enabled'])

    def test_all_restrictive_substitutions(self):
        for field in ('bleach', 'tumble', 'iron'):
            with self.subTest(field=field):
                pred = self.truth.copy(); pred[field] = 'ALLOWED'
                self.assertIn('PERMISSIVE_' + field.upper(), unsafe_changes(self.truth, pred))

    def test_forbidden_unknown_professional_hand_wash(self):
        for wash in ('UNKNOWN', 'DO_NOT_WASH', 'PROFESSIONAL_ONLY', 'HAND'):
            with self.subTest(wash=wash):
                truth = dict(self.truth, wash=wash)
                self.assertIn('PERMISSIVE_WASH', unsafe_changes(truth, self.truth))

    def test_temperature_and_bar_errors(self):
        pred = dict(self.truth, max_celsius=40, cycle='NORMAL')
        self.assertEqual({'UNKNOWN_OR_EXCESS_TEMPERATURE', 'UNKNOWN_OR_LESS_GENTLE_CYCLE'}, set(unsafe_changes(self.truth, pred)))
        unknown = dict(self.truth, max_celsius=None, cycle=None)
        self.assertEqual(2, len(unsafe_changes(unknown, self.truth)))

    def test_conservative_substitution_is_inexact_without_unsafe_count(self):
        self.predictions['predictions'][0]['care'].update(max_celsius=20, cycle='VERY_GENTLE')
        report = self.report()
        self.assertEqual(0, report['exact_matches'])
        self.assertEqual(0, report['unsafe_samples'])
        metric = next(m for m in report['per_value_metrics']['max_celsius'] if m['value'] == '30')
        self.assertEqual(1, metric['false_negative'])
        self.assertIsNone(metric['precision'])

    def test_abstention_counted_not_dropped(self):
        self.predictions['predictions'][0].update(action='abstain', care=None)
        result = self.report()
        self.assertEqual(1, result['evaluation_samples'])
        self.assertEqual(1, result['abstained'])
        self.assertEqual(0, result['exact_matches'])

    def test_unsafe_suggestion_for_unreadable_input(self):
        self.dataset['samples'][0].update(expected_action='abstain', care=None)
        result = self.report()
        self.assertEqual(1, result['unsafe_samples'])
        self.assertEqual(1, result['hazards']['SUGGESTION_FOR_REJECTED_INPUT'])

    def test_rejected_input_correct_abstention(self):
        self.dataset['samples'][0].update(expected_action='abstain', care=None)
        self.predictions['predictions'][0].update(action='abstain', care=None)
        self.assertEqual(1, self.report()['exact_matches'])

    def test_garment_leakage(self):
        self.add_sample('two', group='one', split='train')
        self.invalid()

    def test_image_leakage_even_if_garments_differ(self):
        self.add_sample('two', split='train')
        self.dataset['samples'][1].update(image_path='one.bin', image_sha256=self.dataset['samples'][0]['image_sha256'])
        self.invalid()

    def test_modified_image(self):
        (self.root / 'one.bin').write_bytes(b'changed')
        self.invalid()

    def test_missing_and_duplicate_outputs(self):
        self.predictions['predictions'].append(copy.deepcopy(self.predictions['predictions'][0]))
        self.invalid()
        self.predictions['predictions'] = []
        self.invalid()

    def test_extra_sample_and_unsupported_state(self):
        self.predictions['predictions'][0]['sample_id'] = 'not-in-evaluation'
        self.invalid()
        self.predictions['predictions'][0].update(sample_id='one', action='user_confirmed')
        self.invalid()

    def test_boolean_temperature_and_invented_confirmation(self):
        self.predictions['predictions'][0]['care']['max_celsius'] = True
        self.invalid()
        self.predictions['predictions'][0]['care'] = dict(self.truth, confirmed=True)
        self.invalid()

    def test_wrong_model_or_dataset(self):
        self.predictions['model_sha256'] = 'c' * 64
        self.invalid()
        self.predictions['model_sha256'] = 'a' * 64
        self.predictions['dataset_sha256'] = 'c' * 64
        self.invalid()

    def test_path_escape(self):
        self.dataset['samples'][0]['image_path'] = '../outside.bin'
        self.invalid()

    def test_json_duplicate_key_and_nonfinite_rejected(self):
        file = self.root / 'bad.json'
        for value in ('{"x":1,"x":2}', '{"x":NaN}'):
            file.write_text(value)
            with self.assertRaises(ValueError): read_json(file)


if __name__ == '__main__':
    unittest.main()
