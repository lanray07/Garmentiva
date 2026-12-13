"""Record/photo archive shared with Android RecordBackup. No credentials or preferences.

All schema SQL is read from versioned repository assets, never from a backup.
"""
import hashlib
import io
import json
from pathlib import Path
import re
import sqlite3
import zipfile
from portable_vault import MAX_PLAIN

ROOT=Path(__file__).resolve().parents[1]
ORDER=('garments','loads','repairs','care_revisions','garment_profiles','fabric_parts','wear_days','load_garments')
MAX_ROWS=10_000
MAX_FILE=32*1024*1024
IMAGE=re.compile(r'images/[0-9a-f]{64}\.jpg\Z')

def schema(version):
    if type(version) is not int or version not in (1,2,3):raise ValueError('Unsupported schema version')
    return json.loads((ROOT/f'app/schemas/com.garmentiva.app.GarmentDatabase/{version}.json').read_text())['database']

def strict_json(raw):
    def pairs(items):
        result={}
        for k,v in items:
            if k in result:raise ValueError('Duplicate JSON key')
            result[k]=v
        return result
    return json.loads(raw,object_pairs_hook=pairs,parse_constant=lambda _: (_ for _ in ()).throw(ValueError('Nonfinite number')))

def validate_records(records):
    if set(records)!={'format','databaseVersion','tables'} or type(records['format']) is not int or records['format']!=1:raise ValueError('Unsupported record envelope')
    specs={e['tableName']:e for e in schema(records['databaseVersion'])['entities']}
    tables=records['tables']
    if not isinstance(tables,dict) or set(tables)!=set(specs):raise ValueError('Unexpected record tables')
    for table,entity in specs.items():
        rows=tables[table];fields={f['columnName']:f for f in entity['fields']}
        if not isinstance(rows,list) or len(rows)>MAX_ROWS:raise ValueError('Record limit')
        for row in rows:
            if not isinstance(row,dict) or set(row)!=set(fields):raise ValueError('Unexpected record columns')
            for name,field in fields.items():
                value=row[name]
                if value is None:
                    if field['notNull']:raise ValueError('Missing required record value')
                elif field['affinity']=='TEXT':
                    if not isinstance(value,str) or len(value.encode('utf-16-le'))//2>16384:raise ValueError('Invalid text value')
                elif (type(value) is not int or not -(2**63)<=value<2**63
                      or name not in {'confirmedAt','createdAt','endsAt','pausedRemaining','recordedAt'} and not -(2**31)<=value<2**31):raise ValueError('Invalid integer value')
    return specs

def encode(records,images):
    validate_records(records)
    required={row['image'] for table in ('garments','care_revisions') for row in records['tables'].get(table,[]) if row['image'] is not None}
    if required!=set(images) or any(not IMAGE.fullmatch(k) or k!='images/'+hashlib.sha256(v).hexdigest()+'.jpg' for k,v in images.items()):raise ValueError('Photo references do not match')
    files={'records.json':json.dumps(records,ensure_ascii=False,separators=(',',':')).encode(),**images}
    stream=io.BytesIO()
    with zipfile.ZipFile(stream,'w',compression=zipfile.ZIP_STORED) as archive:
        for name,raw in files.items():
            if not 1<=len(raw)<=MAX_FILE or stream.tell()+len(raw)+1024>MAX_PLAIN:raise ValueError('Backup size limit')
            archive.writestr(name,raw)
    value=stream.getvalue()
    if len(value)>MAX_PLAIN:raise ValueError('Backup size limit')
    return value

def decode(raw):
    if not 1<=len(raw)<=MAX_PLAIN:raise ValueError('Backup size limit')
    files={};total=0
    with zipfile.ZipFile(io.BytesIO(raw)) as archive:
        for item in archive.infolist():
            if (len(files)>MAX_ROWS or item.filename in files or item.compress_type!=zipfile.ZIP_STORED
                or not 1<=item.file_size<=MAX_FILE or item.is_dir()
                or not(item.filename=='records.json' or IMAGE.fullmatch(item.filename))):raise ValueError('Invalid archive entry')
            total+=item.file_size
            if total>MAX_PLAIN:raise ValueError('Backup size limit')
            files[item.filename]=archive.read(item)
    records=strict_json(files.pop('records.json'))
    validate_records(records)
    # Reuse reference and content-address checks without accepting extra entries.
    encode(records,files)
    return records,files

def snapshot(connection,load_image):
    version=connection.execute('PRAGMA user_version').fetchone()[0]
    specs=schema(version)['entities']
    if connection.execute('PRAGMA integrity_check').fetchall()!=[('ok',)] or connection.execute('PRAGMA foreign_key_check').fetchall():raise ValueError('Original database integrity failure')
    tables={};images={}
    connection.execute('BEGIN')
    try:
        for entity in specs:
            table=entity['tableName'];cursor=connection.execute(f'SELECT * FROM "{table}" LIMIT {MAX_ROWS+1}')
            names=[d[0] for d in cursor.description];rows=[dict(zip(names,row)) for row in cursor.fetchall()]
            if len(rows)>MAX_ROWS:raise ValueError('Record limit')
            if table in ('garments','care_revisions'):
                for row in rows:
                    if row['image'] is not None:
                        image=load_image(row['image'])
                        if not 1<=len(image)<=MAX_FILE:raise ValueError('Photo size limit')
                        key='images/'+hashlib.sha256(image).hexdigest()+'.jpg';images[key]=image;row['image']=key
            tables[table]=rows
    finally:connection.rollback()
    records=dict(format=1,databaseVersion=version,tables=tables)
    encode(records,images)
    return records,images

def restore_sandbox(records,path):
    """Recreate known legacy schema on an exclusively new local DB; never replaces a DB."""
    specs=validate_records(records)
    if Path(path).exists():raise ValueError('Sandbox destination must not exist')
    connection=sqlite3.connect(path)
    try:
        connection.execute('PRAGMA foreign_keys=ON')
        with connection:
            for table,entity in specs.items():
                connection.execute(entity['createSql'].replace('${TABLE_NAME}',table))
                for index in entity['indices']:connection.execute(index['createSql'].replace('${TABLE_NAME}',table))
            for table in ORDER:
                if table not in specs:continue
                keys=[f['columnName'] for f in specs[table]['fields']]
                sql='INSERT INTO "'+table+'"('+','.join('"'+k+'"' for k in keys)+') VALUES ('+','.join('?' for _ in keys)+')'
                for row in records['tables'][table]:connection.execute(sql,[row[k] for k in keys])
            connection.execute('CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)')
            connection.execute('INSERT INTO room_master_table VALUES (42,?)',(schema(records['databaseVersion'])['identityHash'],))
            connection.execute(f'PRAGMA user_version={records["databaseVersion"]}')
        if connection.execute('PRAGMA foreign_key_check').fetchall() or connection.execute('PRAGMA integrity_check').fetchall()!=[('ok',)]:raise ValueError('Restored integrity check failed')
    finally:connection.close()
