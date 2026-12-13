"""Private stdin bridge for the owner-entered recovery dialog. No secret CLI options."""
import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import secrets
import subprocess
import sys
import tempfile
import uuid
from preservation_lock import qa_lock
from portable_vault import encrypt,decrypt,valid_password
from signing_recovery import protect_signing,signing_proof
from fire_preservation import capture,read_private_tar
from record_backup_format import decode

ROOT=Path(__file__).resolve().parents[1]
def write_new(path,raw):
    with path.open('xb') as stream:stream.write(raw);stream.flush();os.fsync(stream.fileno())

def send_private_file(device,name,data,operation):
    if name not in ('backup.garmvault','probe.private.json'):raise ValueError('Unexpected private inbox filename')
    # ASCII transport avoids binary stdin corruption on Windows/Fire ADB paths.
    target='cache/preservation-input/'+name;armored=target+'.b64'
    result=subprocess.run(device+['shell','run-as','com.garmentiva.app.qa','tee',armored],input=base64.b64encode(data),stdout=subprocess.DEVNULL,stderr=subprocess.PIPE,timeout=120)
    if result.returncode:raise ValueError('Private probe transfer failed')
    operation(['shell','run-as','com.garmentiva.app.qa','sh','-c',"'base64 -d "+armored+' > '+target+"'"])
    received=operation(['shell','run-as','com.garmentiva.app.qa','base64',target])
    if base64.b64decode(b''.join(received.split()),validate=True)!=data:raise ValueError('Private probe transfer readback failed')
    operation(['shell','run-as','com.garmentiva.app.qa','rm','-f',armored])

def private_probe(sdk,serial,logical,private_root):
    with qa_lock():return _private_probe(sdk,serial,logical,private_root)

def _private_probe(sdk,serial,logical,private_root):
    adb=Path(sdk)/'platform-tools'/('adb.exe' if os.name=='nt' else 'adb');device=[str(adb),'-s',serial]
    def operation(parts,data=None,timeout=60):
        result=subprocess.run(device+parts,input=data,capture_output=True,timeout=timeout)
        if result.returncode:raise ValueError('Private QA probe operation failed; original app retained')
        return result.stdout
    # Verify the exact locally built recipient and test APK before private data is sent.
    expected={'com.garmentiva.app.qa':ROOT/'app/build/outputs/apk/qa/app-qa.apk','com.garmentiva.app.qa.test':ROOT/'app/build/outputs/apk/androidTest/qa/app-qa-androidTest.apk'}
    with tempfile.TemporaryDirectory(prefix='recipient-verify-',dir=private_root) as temporary:
        for package,known in expected.items():
            lines=operation(['shell','pm','path',package]).decode().strip().splitlines()
            if len(lines)!=1 or not lines[0].startswith('package:/data/app/') or not lines[0].endswith('/base.apk'):raise ValueError('Unexpected private-data recipient')
            local=Path(temporary)/(package+'.apk');operation(['pull',lines[0][8:],str(local)])
            if hashlib.sha256(local.read_bytes()).digest()!=hashlib.sha256(known.read_bytes()).digest():raise ValueError('Private-data recipient differs from the reviewed local build')
    # Exclusive directory: do not overwrite a prior inbox or arbitrary existing files.
    operation(['shell','run-as','com.garmentiva.app.qa','mkdir','cache/preservation-input'])
    def send(name,data):
        send_private_file(device,name,data,operation)
    phrase=secrets.token_urlsafe(32)
    sealed=encrypt(logical,phrase)
    try:
        send('backup.garmvault',sealed)
        send('probe.private.json',json.dumps(dict(ephemeralPhrase=phrase)).encode())
        raw=operation(['shell','am','instrument','-w','-r','-e','class','com.garmentiva.app.PrivateBackupProbe','com.garmentiva.app.qa.test/androidx.test.runner.AndroidJUnitRunner'],timeout=300)
        # Instrumentation has fixed messages only. Keep its raw result private nevertheless.
        write_new(private_root/('android-private-probe-'+uuid.uuid4().hex+'.txt'),raw)
        text=raw.decode('utf-8',errors='replace')
        success=('OK (1 test)' in text and text.count('INSTRUMENTATION_STATUS_CODE: 0')==1
            and 'private_selected_records_roundtrip_verified=true' in text and 'private_referenced_photos_verified=true' in text)
        if not success:raise ValueError('Actual private-data Android restore rehearsal did not pass')
        return dict(android_migration_probe_passed=True,android_selected_records_and_photo_bytes_verified=True,private_source_has_garments='private_source_has_garments=true' in text,personal_main_database_modified=False,recipient_app_sha256=hashlib.sha256(expected['com.garmentiva.app.qa'].read_bytes()).hexdigest(),recipient_test_sha256=hashlib.sha256(expected['com.garmentiva.app.qa.test'].read_bytes()).hexdigest())
    finally:
        # Only generated copies in the named QA inbox. Never rm -r, pm clear or the personal package.
        subprocess.run(device+['shell','run-as','com.garmentiva.app.qa','rm','-f','cache/preservation-input/backup.garmvault','cache/preservation-input/probe.private.json','cache/preservation-input/backup.garmvault.b64','cache/preservation-input/probe.private.json.b64'],capture_output=True,timeout=30)
        subprocess.run(device+['shell','run-as','com.garmentiva.app.qa','rmdir','cache/preservation-input'],capture_output=True,timeout=30) # Empty only; unknown files are retained.

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--output',required=True,type=Path);parser.add_argument('--sdk',required=True,type=Path);parser.add_argument('--action',choices=['protect','verify'],required=True);args=parser.parse_args()
    out=args.output.resolve();allowed=(Path.home()/'.codex/garmentiva-recovery').resolve()
    if not out.is_relative_to(allowed) or out==allowed or out.is_relative_to(ROOT) or not out.is_dir():raise ValueError('Use a new ACL-restricted recovery subdirectory outside the checkout')
    request=json.loads(sys.stdin.buffer.read(65537))
    phrase=request['recoveryPhrase']
    if not valid_password(phrase):raise ValueError('Invalid recovery passphrase')
    launcher=ROOT/'app/build/recovery-tools/launcher-config.json'
    if launcher.exists():
        java=json.loads(launcher.read_text(encoding='utf-8-sig')).get('java_home')
        if java and (Path(java)/'bin/java.exe').is_file():os.environ['JAVA_HOME']=java
    expected=json.loads((ROOT/'deliverables/android/lat-candidate/candidate-verification.json').read_text())['certificate_sha256']
    report_path=out/'recovery-report.private.json'
    if args.action=='protect':
        if any(out.iterdir()):raise ValueError('Recovery directory must be empty')
        key_path=Path(request['keyPath']).resolve()
        if key_path.is_relative_to(ROOT) or key_path.suffix.lower()!='.p12' or key_path.stat().st_size>1024*1024:raise ValueError('Existing key outside checkout required')
        sealed,signing=protect_signing(key_path.read_bytes(),request['storePassword'],request['alias'],expected,phrase)
        write_new(out/'signing.garmvault',sealed)
        write_new(report_path,(json.dumps(dict(signing=signing,fire=None,owner_reentered_phrase_verification_passed=False),indent=2)+'\n').encode())
        original=json.loads((ROOT/'deliverables/validation/main-package-live-auth/personal-fire-readback.json').read_text())['prototype_certificate_sha256']
        records,rollback,fire,logical,serial=capture(args.sdk,original,phrase,out)
        write_new(out/'records.garmvault',records);write_new(out/'rollback.garmvault',rollback)
        # Persist completed preservation before an optional test can fail. Never discard verified vaults.
        report=dict(signing=signing,fire=fire,owner_reentered_phrase_verification_passed=False,independent_offline_copy_verified=False)
        report_path.write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
        fire.update(private_probe(args.sdk,serial,logical,out))
        report_path.write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
        print(json.dumps(dict(ok=True,message='Encrypted copies and the private Fire QA restore rehearsal passed. Re-enter the passphrase to verify saved-file recovery.')))
    else:
        report=json.loads(report_path.read_text())
        signing=json.loads(decrypt((out/'signing.garmvault').read_bytes(),phrase,b'S'))
        signing_proof(base64.b64decode(signing['pkcs12'],validate=True),signing['storePassword'],expected)
        records,_=decode(decrypt((out/'records.garmvault').read_bytes(),phrase,b'D'))
        rollback=json.loads(decrypt((out/'rollback.garmvault').read_bytes(),phrase,b'R'))
        raw=base64.b64decode(rollback['privateTar'],validate=True)
        if hashlib.sha256(raw).hexdigest()!=rollback['privateTarSha256']:raise ValueError('Private rollback verification failed')
        read_private_tar(raw)
        report['owner_reentered_phrase_verification_passed']=True
        # Fresh verification also replays the saved records through the currently reviewed QA build.
        adb=args.sdk/'platform-tools'/('adb.exe' if os.name=='nt' else 'adb')
        def read_device(*parts):return subprocess.check_output([str(adb),*parts],stderr=subprocess.PIPE,text=True,timeout=30).strip()
        devices=[line.split()[0] for line in read_device('devices').splitlines()[1:] if line.endswith('\tdevice')]
        fires=[s for s in devices if not s.startswith('emulator-') and read_device('-s',s,'shell','getprop','ro.product.manufacturer').lower()=='amazon']
        if len(fires)!=1:raise ValueError('Keep the existing Fire connected for recovery verification')
        report['fire'].update(private_probe(args.sdk,fires[0],decrypt((out/'records.garmvault').read_bytes(),phrase,b'D'),out))
        report['vaults']={name:dict(bytes=(out/name).stat().st_size,sha256=hashlib.sha256((out/name).read_bytes()).hexdigest()) for name in ('signing.garmvault','records.garmvault','rollback.garmvault')}
        report_path.write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
        print(json.dumps(dict(ok=True,message='Saved-file recovery passed without DPAPI. Keep an independent offline copy before any migration.')))
if __name__=='__main__':
    try:main()
    except Exception:
        print(json.dumps(dict(ok=False,message='Recovery operation did not complete. Original installation is retained. Reopen the original app if it was stopped; inspect protected local results.')))
        sys.exit(1)
