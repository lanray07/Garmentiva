"""Read an explicitly identified offline debug prototype into protected recovery vaults.

No uninstall, clear, install or personal-app restore operation exists in this module.
Force-stop is used only after the owner starts the backup dialog, for a consistent
snapshot. The original app must be reopened by its owner afterwards.
"""
import base64
from contextlib import closing
import hashlib
import io
import json
import os
from pathlib import Path,PurePosixPath
import re
import sqlite3
import subprocess
import tarfile
import tempfile
import threading
from datetime import datetime,timezone
from portable_vault import encrypt,decrypt,MAX_PLAIN
from record_backup_format import encode,decode,snapshot,restore_sandbox

PACKAGE='com.garmentiva.app'
ROOTS={'databases','files','shared_prefs','no_backup','app_dxmaker_cache'}
CACHE_ROOTS={'cache','code_cache','lib'}

def read_private_tar(raw):
    if not 1<=len(raw)<=MAX_PLAIN:raise ValueError('Private archive size limit')
    files={};total=0
    with tarfile.open(fileobj=io.BytesIO(raw),mode='r:') as archive:
        for item in archive:
            parts=PurePosixPath(item.name).parts
            if (not parts or parts[0] not in ROOTS or item.name.startswith('/') or '\\' in item.name
                or any(p in ('..','.') or ':' in p for p in parts) or item.name in files
                or not(item.isdir() or item.isfile())):raise ValueError('Unsafe private archive member')
            if item.isdir():continue
            if not 0<=item.size<=32*1024*1024 or len(files)>=10000:raise ValueError('Private file size limit')
            total+=item.size
            if total>MAX_PLAIN:raise ValueError('Private archive size limit')
            files[item.name]=archive.extractfile(item).read(item.size+1)
            if len(files[item.name])!=item.size:raise ValueError('Truncated private file')
    if 'databases/garmentiva.db' not in files:raise ValueError('Expected original records database')
    return files

def logical_from_private(raw,private_root):
    files=read_private_tar(raw)
    # Temporary plaintext stays within the ACL-restricted owner-selected recovery folder.
    with tempfile.TemporaryDirectory(prefix='verify-',dir=private_root) as temporary:
        path=Path(temporary).resolve()
        if not path.is_relative_to(Path(private_root).resolve()):raise ValueError('Unsafe verification directory')
        for suffix in ('','-wal','-shm'):
            name='databases/garmentiva.db'+suffix
            if name in files:(path/('garmentiva.db'+suffix)).write_bytes(files[name])
        def image(value):
            if not isinstance(value,str):raise ValueError('Invalid original photo reference')
            prefixes=[f'/data/user/0/{PACKAGE}/',f'/data/data/{PACKAGE}/']
            relative=next((value[len(p):] for p in prefixes if value.startswith(p)),None)
            if relative is None or not relative.startswith('files/labels/') or '..' in PurePosixPath(relative).parts or '\\' in relative:raise ValueError('External original photo reference')
            return files[relative]
        with closing(sqlite3.connect(path/'garmentiva.db')) as db:
            records,images=snapshot(db,image)
        archive=encode(records,images)
        restored_records,restored_images=decode(archive)
        restored=path/'isolated-roundtrip.db';restore_sandbox(restored_records,restored)
        with closing(sqlite3.connect(restored)) as db:
            roundtrip,_=snapshot(db,lambda name:restored_images[name])
        if roundtrip!=records:raise ValueError('Selected records failed roundtrip verification')
        if restored_images!=images:raise ValueError('Selected photos failed roundtrip verification')
    return archive,dict(original_schema_version=records['databaseVersion'],selected_records_roundtrip_verified=True,referenced_photos_roundtrip_verified=True,original_user_data_modified=False)

def capture(sdk,expected_certificate,recovery_phrase,private_root):
    started=datetime.now(timezone.utc).isoformat()
    sdk=Path(sdk);adb=sdk/'platform-tools'/('adb.exe' if os.name=='nt' else 'adb')
    def command(*parts,allowed=(0,)):
        result=subprocess.run([str(adb),*parts],capture_output=True,timeout=60)
        if result.returncode not in allowed:raise ValueError('Read-only device operation failed; original installation retained')
        return result.stdout.decode('utf-8',errors='strict').strip()
    devices=[line.split()[0] for line in command('devices').splitlines()[1:] if line.endswith('\tdevice')]
    fires=[serial for serial in devices if not serial.startswith('emulator-') and command('-s',serial,'shell','getprop','ro.product.manufacturer').lower()=='amazon']
    if len(fires)!=1:raise ValueError('Connect exactly the existing personal Fire')
    serial=fires[0]
    location=command('-s',serial,'shell','pm','path',PACKAGE).splitlines()
    if len(location)!=1 or not location[0].startswith('package:/data/app/') or not location[0].endswith('/base.apk'):raise ValueError('Unexpected original package')
    with tempfile.TemporaryDirectory(prefix='apk-verify-',dir=private_root) as temporary:
        apk=Path(temporary)/'original.apk'
        command('-s',serial,'pull',location[0][8:],str(apk))
        from verify_release_candidate import run_tool
        suffix='.bat' if os.name=='nt' else ''
        signature=run_tool(sdk/('build-tools/35.0.0/apksigner'+suffix),'verify','--print-certs',apk)
        if re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]+)$',signature,re.M)!=[expected_certificate]:raise ValueError('Unexpected original signing identity')
        badge=run_tool(sdk/('build-tools/35.0.0/aapt'+('.exe' if os.name=='nt' else '')),'dump','badging',apk)
        if not re.search(r"^package: name='com.garmentiva.app' versionCode='2' versionName='0.2.0'",badge,re.M) or 'application-debuggable' not in badge or 'android.permission.INTERNET' in badge:raise ValueError('Only the known offline debug prototype may be captured')
        original_apk=apk.read_bytes()
    # This is reversible process management for snapshot consistency, never a data clear.
    command('-s',serial,'shell','am','force-stop',PACKAGE)
    if command('-s',serial,'shell','pidof',PACKAGE,allowed=(0,1)):raise ValueError('Original process must be stopped for snapshot consistency')
    names=set(command('-s',serial,'shell','run-as',PACKAGE,'ls','-A').splitlines())
    if names-ROOTS-CACHE_ROOTS:raise ValueError('Unrecognized original storage; preserve and review before migration')
    selected=sorted(names&ROOTS)
    process=subprocess.Popen([str(adb),'-s',serial,'exec-out','run-as',PACKAGE,'tar','-cf','-',*selected],stdout=subprocess.PIPE,stderr=subprocess.DEVNULL)
    timeout=threading.Timer(120,process.kill);timeout.start()
    try:
        chunks=[];total=0
        while True:
            chunk=process.stdout.read(65536)
            if not chunk:break
            total+=len(chunk)
            if total>MAX_PLAIN:process.kill();raise ValueError('Original archive exceeds recovery limit')
            chunks.append(chunk)
        process.wait(timeout=60)
        if process.returncode:raise ValueError('Original capture failed; original retained')
        raw=b''.join(chunks)
    finally:
        if process.poll() is None:process.kill();process.wait()
        timeout.cancel();process.stdout.close()
    logical,report=logical_from_private(raw,private_root)
    rollback=json.dumps(dict(format=1,kind='garmentiva-fire-prototype-rollback',package=PACKAGE,versionCode=2,certificateSha256=expected_certificate,apk=base64.b64encode(original_apk).decode(),privateTar=base64.b64encode(raw).decode(),privateTarSha256=hashlib.sha256(raw).hexdigest(),selectedStorageRoots=selected,excludedTransientRoots=sorted(names&CACHE_ROOTS)),separators=(',',':')).encode()
    rollback_vault=encrypt(rollback,recovery_phrase,b'R');record_vault=encrypt(logical,recovery_phrase,b'D')
    recovered=json.loads(decrypt(rollback_vault,recovery_phrase,b'R'))
    if base64.b64decode(recovered['apk'],validate=True)!=original_apk or base64.b64decode(recovered['privateTar'],validate=True)!=raw:raise ValueError('Rollback bytes failed verification')
    if decrypt(record_vault,recovery_phrase,b'D')!=logical:raise ValueError('Record vault verification failed')
    report.update(capture_started_at_utc=started,capture_completed_at_utc=datetime.now(timezone.utc).isoformat(),original_apk_sha256=hashlib.sha256(original_apk).hexdigest(),private_archive_sha256=hashlib.sha256(raw).hexdigest(),portable_record_payload_sha256=hashlib.sha256(logical).hexdigest(),original_apk_and_private_archive_bytes_verified=True,uninstall_or_clear_used=False,installation_replaced=False,personal_process_stopped_for_consistency=True,owner_must_reopen_original_app=True,hardware_keystore_keys_exported=False,android_migration_probe_passed=False,migration_authorized=False)
    return record_vault,rollback_vault,report,logical,serial
