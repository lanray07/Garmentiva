"""UI diagnostics must not turn a private provider screen into public evidence."""
import unittest
import xml.etree.ElementTree as ET
from run_lat_candidate_checks import safe_health_xml


class HealthPrivacyTests(unittest.TestCase):
    def test_only_structure_and_anr_identifiers_survive(self):
        raw = '''<hierarchy><node text="person@example.invalid" content-desc="private account"
            value="secret-input" hint="private hint" custom="private-extra"
            resource-id="android:id/aerr_close" class="android.widget.Button"
            package="android" bounds="[0,0][100,50]" enabled="true">private child text</node></hierarchy>'''
        result = safe_health_xml(raw)
        for private in (b'person@example.invalid', b'private', b'secret-input', b'content-desc', b'hint', b'custom'):
            self.assertNotIn(private, result)
        node = ET.fromstring(result).find('node')
        self.assertEqual(node.get('resource-id'), 'android:id/aerr_close')
        self.assertEqual(node.get('package'), 'android')
        self.assertEqual(node.get('enabled'), 'true')

    def test_malformed_xml_fails_without_falling_back_to_raw_content(self):
        with self.assertRaises(ET.ParseError):
            safe_health_xml('<hierarchy secret="not-for-output">')


if __name__ == '__main__':
    unittest.main()
