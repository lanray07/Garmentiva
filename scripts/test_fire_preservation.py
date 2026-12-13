import io
from pathlib import Path
import tarfile
import tempfile
import unittest
from fire_preservation import read_private_tar,logical_from_private
from record_backup_format import restore_sandbox,decode
from test_record_backup_format import fixture

def archive(files,link=None):
    out=io.BytesIO()
    with tarfile.open(fileobj=out,mode='w') as tar:
        for name,data in files.items():
            item=tarfile.TarInfo(name);item.size=len(data);tar.addfile(item,io.BytesIO(data))
        if link:
            item=tarfile.TarInfo(link);item.type=tarfile.SYMTYPE;item.linkname='/outside';tar.addfile(item)
    return out.getvalue()

class FirePreservationTests(unittest.TestCase):
    def test_archive_links_and_traversal_are_never_extracted(self):
        for raw in (archive({'../escape':b'x'}),archive({'databases/garmentiva.db':b'x'},'files/link'),archive({'files\\escape':b'x'})):
            with self.assertRaises(ValueError):read_private_tar(raw)
    def test_actual_legacy_sqlite_and_photos_validate_without_source_mutation(self):
        with tempfile.TemporaryDirectory() as folder:
            root=Path(folder);path=root/'original.db';records=fixture()
            records['tables']['garments'][0]['image']='/data/user/0/com.garmentiva.app/files/labels/synthetic.jpg'
            # Build known legacy SQLite with original private paths; portable format rejects these by design.
            import sqlite3
            clean=fixture();restore_sandbox(clean,path)
            db=sqlite3.connect(path)
            try:
                db.execute('UPDATE garments SET image=?',(records['tables']['garments'][0]['image'],));db.commit()
            finally:db.close()
            original=path.read_bytes();raw=archive({'databases/garmentiva.db':original,'files/labels/synthetic.jpg':b'synthetic photo','shared_prefs/settings.xml':b'<map/>'})
            logical,report=logical_from_private(raw,root)
            result,images=decode(logical)
            self.assertEqual('DO_NOT_WASH',result['tables']['garments'][0]['wash'])
            self.assertIsNone(result['tables']['garments'][0]['confirmedAt'])
            self.assertEqual([b'synthetic photo'],list(images.values()))
            self.assertTrue(report['selected_records_roundtrip_verified'])
            self.assertEqual(original,path.read_bytes())
    def test_missing_original_database_fails(self):
        with self.assertRaises(ValueError):read_private_tar(archive({'files/photo':b'x'}))
if __name__=='__main__':unittest.main()
