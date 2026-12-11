"""Review-packet integrity tests; not translation semantic approval."""
import copy
import unittest
from unittest.mock import patch

from prepare_safety_review import ROOT, build, fingerprint


class SafetyReviewTest(unittest.TestCase):
    def test_packets_cover_all_seventeen_locales_without_approval(self):
        outputs = build(ROOT)
        self.assertEqual(18, len(outputs))
        for name, text in outputs.items():
            self.assertIn('BLOCKED', text)
            if name.endswith('.md'):
                self.assertEqual(21, text.count('Decision: PENDING'))

    def test_source_or_target_change_invalidates_review_identity(self):
        baseline = fingerprint('Do not wash', 'Nie prać')
        self.assertNotEqual(baseline, fingerprint('Do not machine wash', 'Nie prać'))
        self.assertNotEqual(baseline, fingerprint('Do not wash', 'Prać'))

    def test_correction_regression_is_rejected(self):
        import prepare_safety_review as review
        original = review.json.loads
        def changed(text, *args, **kwargs):
            obj = original(text, *args, **kwargs)
            if isinstance(obj, dict) and obj.get('wash_do_not_wash') == 'Nie prać':
                obj = copy.deepcopy(obj)
                obj['wash_do_not_wash'] = 'Nie myć'
            return obj
        with patch.object(review.json, 'loads', side_effect=changed):
            with self.assertRaisesRegex(ValueError, 'Editorial correction not applied'):
                build(ROOT)


if __name__ == '__main__':
    unittest.main()
