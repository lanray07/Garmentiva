"""Replay the verified original snapshot only into a NEW, named local emulator.

Never installs, restores, clears or uninstalls a physical device. No owner phrase
is read: a fresh offline Fire snapshot must match the already verified saved R
archive and APK hashes exactly. Private replay files stay outside the checkout.
"""
import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import secrets
import subprocess
import tempfile
import time
from fire_preservation import capture,read_private_tar,logical_from_private
from portable_vault import decrypt,MAX_PLAIN
from record_backup_format import decode

ROOT=Path(__file__).resolve().parents[1]
SERIAL='emulator-5564'
AVD='GarmentivaRollback_API36'
PACKAGE='com.garmentiva.app'
STAGE='preflight'

def records_and_photos_equal(left,right):
    # ZIP creation timestamps may differ; every record field and photo byte must match.
    return decode(left)==decode(right)

def main():
    global STAGE
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--recovery-directory',required=True,type=Path)
    args=parser.parse_args();folder=args.recovery_directory.resolve()
    allowed=(Path.home()/'.codex/garmentiva-recovery').resolve()
    if not folder.is_relative_to(allowed) or folder==allowed:raise ValueError('Protected recovery folder required')
    report_path=folder/'recovery-report.private.json';report=json.loads(report_path.read_text())
    if not(report.get('owner_reentered_phrase_verification_passed') is True and report.get('independent_offline_copy_verified') is True and report.get('fire',{}).get('android_migration_probe_passed') is True):raise ValueError('Verified owner recovery and independent copy required')
    for name,entry in report['vaults'].items():
        if name not in ('records.garmvault','rollback.garmvault','signing.garmvault') or hashlib.sha256((folder/name).read_bytes()).hexdigest()!=entry['sha256']:raise ValueError('Saved recovery file changed')
    sdk=Path(os.environ['LOCALAPPDATA'])/'Android/Sdk';adb=sdk/'platform-tools/adb.exe'
    device=[str(adb),'-s',SERIAL]
    def operation(*parts,raw=False):
        value=subprocess.check_output(device+list(parts),stderr=subprocess.PIPE,timeout=120)
        return value if raw else value.decode('utf-8',errors='strict').strip()
    if operation('emu','avd','name').splitlines()[0]!=AVD or operation('shell','getprop','ro.kernel.qemu')!='1':raise ValueError('Only the isolated named rollback emulator is permitted')
    STAGE='wait-for-isolated-boot'
    for _ in range(60):
        if operation('shell','getprop','sys.boot_completed')=='1':break
        time.sleep(5)
    else:raise ValueError('Rollback emulator is not booted')
    if ('package:'+PACKAGE) in operation('shell','pm','list','packages','-u',PACKAGE).splitlines():raise ValueError('Original target or retained data already exists; no overwrite permitted')
    expected=json.loads((ROOT/'deliverables/validation/main-package-live-auth/personal-fire-readback.json').read_text())['prototype_certificate_sha256']
    phrase=secrets.token_urlsafe(32)
    STAGE='capture-original';_,sealed,current,logical,_=capture(sdk,expected,phrase,folder)
    STAGE='compare-saved-snapshot'
    for key in ('original_apk_sha256','private_archive_sha256'):
        if current[key]!=report['fire'][key]:raise ValueError('Fresh original differs from saved recovery; retain installation and recapture with owner verification')
    rollback=json.loads(decrypt(sealed,phrase,b'R'));raw=base64.b64decode(rollback['privateTar'],validate=True)
    original_files=read_private_tar(raw);apk=base64.b64decode(rollback['apk'],validate=True)
    roots=rollback['selectedStorageRoots']
    if not roots or any(value not in {'databases','files','shared_prefs','no_backup','app_dxmaker_cache'} for value in roots):raise ValueError('Unexpected saved storage roots')
    with tempfile.TemporaryDirectory(prefix='rollback-rehearsal-',dir=folder) as temporary:
        original=Path(temporary)/'original.apk';original.write_bytes(apk)
        STAGE='install-original'
        if 'Success' not in operation('install',str(original)):raise ValueError('Original isolated installation failed')
        operation('shell','run-as',PACKAGE,'mkdir','-p','cache')
        operation('shell','run-as',PACKAGE,'mkdir','cache/rollback-input')
        target='cache/rollback-input/original.tar'
        STAGE='restore-original-files'
        try:
            result=subprocess.run(device+['shell','run-as',PACKAGE,'tee',target+'.b64'],input=base64.b64encode(raw),stdout=subprocess.DEVNULL,stderr=subprocess.PIPE,timeout=120)
            if result.returncode:raise ValueError('Isolated private transfer failed')
            operation('shell','run-as',PACKAGE,'sh','-c',"'base64 -d "+target+'.b64 > '+target+"'")
            received=operation('shell','run-as',PACKAGE,'base64',target,raw=True)
            if base64.b64decode(b''.join(received.split()),validate=True)!=raw:raise ValueError('Isolated transfer readback mismatch')
            # The validated archive has no absolute/traversing names, links or
            # cache entries. Extraction is unprivileged inside this NEW app UID.
            operation('shell','run-as',PACKAGE,'tar','-xf',target)
        finally:
            operation('shell','run-as',PACKAGE,'rm','-f',target,target+'.b64')
            operation('shell','run-as',PACKAGE,'rmdir','cache/rollback-input')
        def snapshot():
            data=operation('exec-out','run-as',PACKAGE,'tar','-cf','-',*roots,raw=True)
            if len(data)>MAX_PLAIN:raise ValueError('Isolated archive exceeds limit')
            return data
        STAGE='compare-restored-files'
        if read_private_tar(snapshot())!=original_files:raise ValueError('Original private files did not restore byte-exactly')
        STAGE='launch-original'
        launch=operation('shell','am','start','-W','-n',PACKAGE+'/.MainActivity')
        if 'Status: ok' not in launch:raise ValueError('Restored original did not launch')
        time.sleep(5)
        if not operation('shell','pidof',PACKAGE):raise ValueError('Restored original process did not survive launch')
        operation('shell','am','force-stop',PACKAGE)
        STAGE='compare-records-after-launch';restored,_=logical_from_private(snapshot(),folder)
        if not records_and_photos_equal(restored,logical):raise ValueError('Original records/photos changed after isolated launch')
    proof=dict(scope='Exact original APK/private-file replay on separate AOSP API36 emulator; not a physical Fire rollback or billing test',isolated_original_rollback_rehearsal_passed=True,snapshot_matches_verified_saved_recovery=True,all_selected_private_file_bytes_restored=True,original_records_and_referenced_photos_after_launch_verified=True,original_offline_apk_signature_checked=True,physical_fire_installation_replaced=False,physical_fire_clear_or_uninstall_used=False,physical_fire_rollback_exercised=False,hardware_keystore_restoration_certified=False,launch_languages_required=17,recognition_enabled=False,live_purchase_restore_fulfilment_tested=False,paid_service_used=False,migration_authorized=False)
    report['isolated_original_rollback']=proof
    report_path.write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
    print(json.dumps(proof))

if __name__=='__main__':
    try:main()
    except Exception as error:
        print(json.dumps(dict(isolated_original_rollback_rehearsal_passed=False,stage=STAGE,error_type=type(error).__name__,original_physical_installation_retained=True,message='Isolated rehearsal did not pass; inspect protected results before any physical migration.')))
        raise SystemExit(1)
