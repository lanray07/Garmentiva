"""Synthetic corruption tests for document imports, not translation-quality evidence."""
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import xml.etree.ElementTree as ET
import zipfile
import translation_document as document

class DocumentImportTest(unittest.TestCase):
    def setUp(self):
        self.folder = tempfile.TemporaryDirectory()
        self.addCleanup(self.folder.cleanup)
        self.root = Path(self.folder.name)
        patcher = patch.object(document, 'ROOT', self.root); patcher.start(); self.addCleanup(patcher.stop)
        source = self.root / 'app/src/main/res/values/strings.xml'; source.parent.mkdir(parents=True)
        source.write_text('<resources><string name="home">Home</string><string name="limit">Limit: %1$d</string><plurals name="minutes"><item quantity="one">In %1$d minute</item><item quantity="other">In %1$d minutes</item></plurals></resources>')
        (self.root / 'localization/drafts').mkdir(parents=True)
        self.path = self.root / 'public.docx'; document.prepare(self.path)
    def translated(self, mutate=lambda rows: None):
        with zipfile.ZipFile(self.path) as archive: files = {name: archive.read(name) for name in archive.namelist()}
        xml = ET.fromstring(files['word/document.xml'])
        rows = list(xml.iter(f'{{{document.W}}}t'))
        for row, text in zip(rows, ['[0001] Accueil', '[0002] Limite : %1$d', '[0003] Dans %1$d minute', '[0004] Dans %1$d minutes']): row.text = text
        mutate(rows)
        files['word/document.xml'] = ET.tostring(xml)
        with zipfile.ZipFile(self.path, 'w') as archive:
            for name, value in files.items(): archive.writestr(name, value)
    def test_rejects_source_document_returned_as_translation(self):
        with self.assertRaisesRegex(ValueError, 'largely untranslated'): document.import_document(self.path, 'es')
    def test_rejects_changed_formatter(self):
        self.translated(lambda rows: setattr(rows[1], 'text', '[0002] Limite : 1'))
        with self.assertRaisesRegex(ValueError, 'Changed placeholders'): document.import_document(self.path, 'es')
    def test_rejects_duplicate_marker(self):
        self.translated(lambda rows: setattr(rows[1], 'text', '[0001] Limite : %1$d'))
        with self.assertRaisesRegex(ValueError, 'Duplicate marker'): document.import_document(self.path, 'es')
    def test_rejects_missing_marker(self):
        self.translated(lambda rows: setattr(rows[1], 'text', 'Limite : %1$d'))
        with self.assertRaisesRegex(ValueError, 'Lost document marker'): document.import_document(self.path, 'es')
    def test_valid_synthetic_document_preserves_keys_and_placeholders(self):
        self.translated(); document.import_document(self.path, 'es')
        data = json.loads((self.root / 'localization/drafts/es.json').read_text())
        self.assertEqual(set(document.entries()), set(data))
        self.assertEqual('Limite : %1$d', data['limit'])

if __name__ == '__main__': unittest.main()
