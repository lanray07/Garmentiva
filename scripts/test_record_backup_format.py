import copy
from contextlib import closing
import hashlib
import io
import json
from pathlib import Path
import sqlite3
import tempfile
import unittest
import zipfile
from record_backup_format import encode,decode,schema,restore_sandbox,snapshot,strict_json

def fixture(version=1):
    tables={e['tableName']:[] for e in schema(version)['entities']}
    tables['garments']=[dict(id='synthetic',name='Synthetic restricted garment',colour='dark',fabric='silk',separate=1,wash='DO_NOT_WASH',maxCelsius=None,cycle=None,bleach='FORBIDDEN',tumble='FORBIDDEN',iron='UNKNOWN',confirmed=1,confirmedAt=None,careVersion=3,notes='Synthetic care note',image=None,archived=0)]
    return dict(format=1,databaseVersion=version,tables=tables)

class RecordFormatTests(unittest.TestCase):
    def test_selected_records_are_byte_exact_after_local_sqlite_roundtrip(self):
        original=fixture();original['tables']['repairs']=[dict(id='repair',garmentId='synthetic',description='Synthetic repair',cost='10.50',replacement='90',currency='GBP',createdAt=1000)]
        records,images=decode(encode(original,{}))
        with tempfile.TemporaryDirectory() as folder:
            path=Path(folder)/'new.db';restore_sandbox(records,path)
            with closing(sqlite3.connect(path)) as db:again,_=snapshot(db,lambda _:self.fail('No image expected'))
            self.assertEqual(original,again)
    def test_photos_are_content_addressed_and_preserved(self):
        records=fixture();image=b'synthetic image bytes';key='images/'+hashlib.sha256(image).hexdigest()+'.jpg'
        records['tables']['garments'][0]['image']=key
        self.assertEqual((records,{key:image}),decode(encode(records,{key:image})))
        with self.assertRaises(ValueError):encode(records,{key:b'changed'})
    def test_archive_traversal_duplicates_and_compression_are_rejected(self):
        for name,compression in [('../escape',zipfile.ZIP_STORED),('records.json',zipfile.ZIP_DEFLATED)]:
            stream=io.BytesIO()
            with zipfile.ZipFile(stream,'w',compression=compression) as archive:archive.writestr(name,b'{}')
            with self.assertRaises(ValueError):decode(stream.getvalue())
    def test_foreign_keys_fail_in_isolated_restore(self):
        records=fixture();records['tables']['load_garments']=[dict(loadId='missing',garmentId='synthetic')]
        with tempfile.TemporaryDirectory() as folder:
            with self.assertRaises(sqlite3.IntegrityError):restore_sandbox(records,Path(folder)/'new.db')
    def test_nonempty_destination_never_replaced(self):
        with tempfile.TemporaryDirectory() as folder:
            path=Path(folder)/'existing';path.write_bytes(b'preserve this')
            with self.assertRaises(ValueError):restore_sandbox(fixture(),path)
            self.assertEqual(b'preserve this',path.read_bytes())
    def test_unknown_schema_columns_types_and_duplicate_keys_fail(self):
        for mutate in [lambda r:r.update(databaseVersion=4),lambda r:r['tables']['garments'][0].update(unknown='unexpected'),lambda r:r['tables']['garments'][0].update(careVersion=True)]:
            records=fixture();mutate(records)
            with self.assertRaises(ValueError):encode(records,{})
        with self.assertRaises(ValueError):strict_json('{"format":1,"format":2}')
    def test_unreferenced_photos_cannot_be_smuggled(self):
        image=b'synthetic';key='images/'+hashlib.sha256(image).hexdigest()+'.jpg'
        with self.assertRaises(ValueError):encode(fixture(),{key:image})
if __name__=='__main__':unittest.main()
