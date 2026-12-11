"""Synthetic temporary files exercise intake guards; no recognition accuracy evidence."""
import copy
import hashlib
import tempfile
import unittest
from pathlib import Path

from validate_recognition_evidence import inspect, REQUIRED_FILES


class EvidenceIntakeTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.packet = {'schema_version': 1, 'runtime_enabled': False, 'enabled_classes': [],
                       'model_id': 'synthetic-guard-test-v1', 'proposed_classes': ['synthetic'], 'artifacts': {}}
        for key in REQUIRED_FILES:
            path = self.root / (key + '.txt')
            path.write_text('SYNTHETIC guard fixture; not rights or accuracy evidence', encoding='utf-8')
            self.packet['artifacts'][key] = {'path': path.name, 'sha256': hashlib.sha256(path.read_bytes()).hexdigest()}

    def check_blocked(self):
        self.assertFalse(inspect(self.packet, self.root)['intake_complete'])

    def test_complete_packet_never_authorizes_submission(self):
        report = inspect(self.packet, self.root)
        self.assertTrue(report['intake_complete'])
        self.assertFalse(report['submission_ready'])
        self.assertFalse(report['runtime_enabled'])

    def test_missing_each_required_artifact(self):
        for key in REQUIRED_FILES:
            with self.subTest(key=key):
                packet = copy.deepcopy(self.packet)
                del packet['artifacts'][key]
                self.assertFalse(inspect(packet, self.root)['intake_complete'])

    def test_modified_weights(self):
        (self.root / 'weights.txt').write_text('changed')
        self.check_blocked()

    def test_outside_packet(self):
        self.packet['artifacts']['weights']['path'] = '../outside.bin'
        self.check_blocked()

    def test_empty_file(self):
        (self.root / 'weights.txt').write_bytes(b'')
        self.packet['artifacts']['weights']['sha256'] = hashlib.sha256(b'').hexdigest()
        self.check_blocked()

    def test_runtime_enablement_rejected(self):
        self.packet['runtime_enabled'] = True
        self.check_blocked()

    def test_enabled_classes_rejected(self):
        self.packet['enabled_classes'] = ['synthetic']
        self.check_blocked()

    def test_invalid_classes_and_schema(self):
        for change in ({'schema_version': 2}, {'proposed_classes': ['x', 'x']}, {'proposed_classes': []}):
            with self.subTest(change=change):
                packet = dict(self.packet, **change)
                self.assertFalse(inspect(packet, self.root)['intake_complete'])


if __name__ == '__main__':
    unittest.main()
