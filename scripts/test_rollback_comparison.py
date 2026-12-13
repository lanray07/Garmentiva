import copy
import io
import unittest
import zipfile
from record_backup_format import encode
from rehearse_original_rollback import records_and_photos_equal
from test_record_backup_format import fixture

class RollbackComparisonTests(unittest.TestCase):
    def test_archive_time_changes_do_not_change_record_or_photo_identity(self):
        before=encode(fixture(),{});stream=io.BytesIO()
        with zipfile.ZipFile(io.BytesIO(before)) as source,zipfile.ZipFile(stream,'w') as target:
            for name in source.namelist():
                entry=zipfile.ZipInfo(name,(2000,1,1,0,0,0));entry.compress_type=zipfile.ZIP_STORED
                target.writestr(entry,source.read(name))
        after=stream.getvalue();self.assertNotEqual(before,after)
        self.assertTrue(records_and_photos_equal(before,after))
    def test_record_changes_are_never_ignored(self):
        original=fixture();changed=copy.deepcopy(original)
        changed['tables']['garments'][0]['confirmedAt']=1234
        self.assertFalse(records_and_photos_equal(encode(original,{}),encode(changed,{})))
    def test_malformed_archive_cannot_pass(self):
        with self.assertRaises(Exception):records_and_photos_equal(encode(fixture(),{}),b'bad')
if __name__=='__main__':unittest.main()
