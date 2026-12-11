"""Format/coverage fixture tests; not translation or accessibility certification."""
import tempfile
import unittest
from pathlib import Path

from validate_localization import LOCALES, compare, placeholders, read_resources, validate


class LocalizationValidationTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.path = Path(self.temp.name) / 'strings.xml'

    def read(self, text):
        self.path.write_text('<resources>' + text + '</resources>', encoding='utf-8')
        return read_resources(self.path)

    def test_correct_android_qualifiers(self):
        self.assertEqual('values-pt-rBR', LOCALES['pt-BR'])
        self.assertEqual('values-b+zh+Hans', LOCALES['zh-Hans'])
        self.assertEqual('values-b+zh+Hant', LOCALES['zh-Hant'])
        self.assertEqual('values-in', LOCALES['id'])

    def test_reordered_numbered_arguments(self):
        self.assertEqual(placeholders('%1$s %2$d'), placeholders('%2$d %1$s'))

    def test_multiplicity_and_type_changes(self):
        self.assertNotEqual(placeholders('%1$s %1$s'), placeholders('%1$s'))
        self.assertNotEqual(placeholders('%1$d'), placeholders('%1$s'))

    def test_precision_and_literal_percent(self):
        self.assertEqual(placeholders('%1$.2f %%'), placeholders('%1$f'))
        self.assertEqual({}, placeholders('100%', formatted=False))
        self.assertEqual({}, placeholders('Crop centre 20%'))

    def test_unnumbered_and_broken_formats_rejected(self):
        for value in ('%s', '%0$s', '%1$q', '%1$s %', '%1$s %<s'):
            with self.subTest(value=value), self.assertRaises(ValueError): placeholders(value)

    def test_duplicate_names_and_plural_categories(self):
        for text in ('<string name="x">A</string><string name="x">B</string>',
                     '<plurals name="x"><item quantity="one">A</item></plurals>',
                     '<plurals name="x"><item quantity="other">A</item><item quantity="other">B</item></plurals>'):
            with self.assertRaises(ValueError): self.read(text)

    def test_extra_locale_plural_categories_checked(self):
        base = self.read('<plurals name="x"><item quantity="one">%1$d</item><item quantity="other">%1$d</item></plurals>')
        translated = self.read('<plurals name="x"><item quantity="few">%1$s</item><item quantity="other">%1$d</item></plurals>')
        self.assertEqual('BLOCKED', compare(base, translated)['status'])

    def test_localized_plural_categories_need_not_match_english(self):
        base = self.read('<plurals name="x"><item quantity="one">%1$d</item><item quantity="other">%1$d</item></plurals>')
        translated = self.read('<plurals name="x"><item quantity="other">%1$d</item></plurals>')
        self.assertEqual('PASS', compare(base, translated)['status'])

    def test_type_change_unknown_key_and_empty_value(self):
        base = self.read('<string name="x">A</string>')
        target = self.read('<plurals name="x"><item quantity="other">A</item></plurals><string name="typo">B</string>')
        self.assertEqual(2, len(compare(base, target)['placeholder_errors']))
        with self.assertRaises(ValueError): self.read('<string name="x"> </string>')

    def test_missing_locale_and_semantic_review_remain_blocked(self):
        root = Path(self.temp.name) / 'res'
        (root / 'values').mkdir(parents=True)
        (root / 'values/strings.xml').write_text('<resources><string name="x">X</string></resources>')
        report = validate(root)
        self.assertEqual('BLOCKED', report['locales']['ar']['status'])
        self.assertEqual('BLOCKED', report['locales']['en']['semantic_review'])


if __name__ == '__main__': unittest.main()
