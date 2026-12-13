"""Owner-operated recovery of the offline prototype in Fire owner profile 0.

No uninstall, profile deletion, account switch, foreign-profile data access or
LAT installation. The recovery phrase is accepted only as JSON on stdin from
the local recovery window. Existing owner records are never overwritten.
"""
import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
from fire_preservation import read_private_tar,logical_from_private,ROOTS,CACHE_ROOTS
from portable_vault import decrypt,valid_password
from record_backup_format import decode

ROOT=Path(__file__).resolve().parents[1]
PACKAGE='com.garmentiva.app'
STAGE='preflight'
FOLDER=None

def retained_apk_query(states):
    others=sorted(int(k) for k,v in states.items() if k!='0' and v=='true')
    if not others:raise ValueError('Retained original profile required')
    # pm path defaults to owner 0, where this interrupted uninstall removed the
    # app. Read only the retained APK location for its still-installed profile.
    return ('shell','pm','path','--user',str(others[0]),PACKAGE)

def original_owner_state(text):
    if not re.search(r'^\s*versionCode=2\s',text,re.M) or not re.search(r'^\s*versionName=0\.2\.0\s*$',text,re.M):
        raise ValueError('Expected retained offline prototype')
    states=dict(re.findall(r'^\s*User (\d+):[^\n]*\binstalled=(true|false)\b',text,re.M))
    if states.get('0') not in ('true','false') or not any(v=='true' for k,v in states.items() if k!='0'):
        raise ValueError('Expected retained original in another profile')
    return states

def require_absent_original_review(review,serial,apk_hash,secondary,profiles):
    # A local operator record of explicit approval, not a remote authorization
    # endpoint or permission to remove an installed LAT application.
    if (not isinstance(review,dict) or review.get('scope')!='APPROVED_ALL_PROFILE_LAT_MIGRATION_WITH_ORIGINAL_FALLBACK'
        or review.get('device_serial')!=serial or review.get('original_apk_sha256')!=apk_hash
        or review.get('all_profile_package_replacement_approved') is not True
        or review.get('original_fallback_approved') is not True or profiles!={'0','10'}
        or secondary.get('secondary_permanent_app_files_empty') is not True
        or secondary.get('actual_secondary_profile_confirmed') is not True
        or secondary.get('credential_and_device_storage_readable') is not True):
        raise ValueError('Reviewed all-profile fallback and verified empty secondary storage required')

def main():
    global STAGE,FOLDER
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--recovery-directory',required=True,type=Path)
    parser.add_argument('--allow-absent-original',action='store_true')
    args=parser.parse_args();folder=args.recovery_directory.resolve()
    allowed=(Path.home()/'.codex/garmentiva-recovery').resolve()
    if folder==allowed or not folder.is_relative_to(allowed) or not folder.is_dir():raise ValueError('Protected recovery directory required')
    FOLDER=folder
    report=json.loads((folder/'recovery-report.private.json').read_text())
    if not(report.get('owner_reentered_phrase_verification_passed') is True and report.get('independent_offline_copy_verified') is True
        and report.get('fire',{}).get('android_migration_probe_passed') is True
        and report.get('isolated_original_rollback',{}).get('isolated_original_rollback_rehearsal_passed') is True):raise ValueError('Verified recovery required')
    request=json.loads(sys.stdin.buffer.read(65537));phrase=request.get('recoveryPhrase');request.clear()
    if not isinstance(phrase,str) or not valid_password(phrase):raise ValueError('Valid owner phrase required')
    for name,entry in report['vaults'].items():
        if name not in ('records.garmvault','rollback.garmvault','signing.garmvault') or hashlib.sha256((folder/name).read_bytes()).hexdigest()!=entry['sha256']:raise ValueError('Saved vault changed')
    STAGE='decrypt-saved-recovery'
    rollback=json.loads(decrypt((folder/'rollback.garmvault').read_bytes(),phrase,b'R'))
    logical=decrypt((folder/'records.garmvault').read_bytes(),phrase,b'D');phrase=None
    cert=json.loads((ROOT/'deliverables/validation/main-package-live-auth/personal-fire-readback.json').read_text())['prototype_certificate_sha256']
    if (rollback.get('format')!=1 or rollback.get('kind')!='garmentiva-fire-prototype-rollback' or rollback.get('package')!=PACKAGE
        or rollback.get('versionCode')!=2 or rollback.get('certificateSha256')!=cert):raise ValueError('Original recovery identity mismatch')
    raw=base64.b64decode(rollback['privateTar'],validate=True);apk=base64.b64decode(rollback['apk'],validate=True)
    if (hashlib.sha256(raw).hexdigest()!=report['fire']['private_archive_sha256'] or hashlib.sha256(apk).hexdigest()!=report['fire']['original_apk_sha256']
        or rollback['privateTarSha256']!=hashlib.sha256(raw).hexdigest()):raise ValueError('Original recovery bytes changed')
    files=read_private_tar(raw);reconstructed,_=logical_from_private(raw,folder)
    if decode(reconstructed)!=decode(logical):raise ValueError('Original and portable records differ')
    roots=rollback['selectedStorageRoots']
    if not isinstance(roots,list) or not roots or any(v not in ROOTS for v in roots) or len(set(roots))!=len(roots):raise ValueError('Unexpected storage roots')
    config=json.loads((ROOT/'app/build/recovery-tools/original-recovery-config.json').read_text(encoding='utf-8-sig'))
    serial=config.get('device_serial')
    if not isinstance(serial,str) or not re.fullmatch(r'[A-Za-z0-9]{8,64}',serial):raise ValueError('Explicit existing physical Fire required')
    sdk=Path(os.environ['LOCALAPPDATA'])/'Android/Sdk';adb=sdk/'platform-tools/adb.exe';device=[str(adb),'-s',serial]
    def operation(*parts,raw=False):
        result=subprocess.run(device+list(parts),capture_output=True,timeout=120)
        if result.returncode:raise ValueError('Original recovery device operation failed')
        return result.stdout if raw else result.stdout.decode('utf-8',errors='strict').strip()
    if operation('shell','getprop','ro.product.manufacturer').lower()!='amazon' or operation('shell','getprop','ro.product.model')!='KFTRWI' or operation('shell','am','get-current-user')!='0':raise ValueError('Only the existing Fire owner profile is permitted')
    STAGE='verify-retained-original'
    listed=set(operation('shell','pm','list','packages','-u',PACKAGE).splitlines())
    absent=('package:'+PACKAGE) not in listed
    if absent:
        if not args.allow_absent_original:raise ValueError('Retained original required unless separately approved absent-original fallback')
        profiles=set(re.findall(r'UserInfo\{(\d+):',operation('shell','pm','list','users')))
        review=json.loads((folder/'all-profile-migration-approval.private.json').read_text())
        secondary=json.loads((folder/'secondary-profile-inventory.private.json').read_text())
        require_absent_original_review(review,serial,report['fire']['original_apk_sha256'],secondary,profiles)
        before={}
    else:
        before=original_owner_state(operation('shell','dumpsys','package',PACKAGE))
        locations=operation(*retained_apk_query(before)).splitlines()
        if len(locations)!=1 or not re.fullmatch(r'package:/data/app/[^\s]+/base\.apk',locations[0]):raise ValueError('Unexpected retained APK path')
    with tempfile.TemporaryDirectory(prefix='owner-original-restore-',dir=folder) as temporary:
        original=Path(temporary)/'original.apk'
        if absent:original.write_bytes(apk)
        else:operation('pull',locations[0][8:],str(original))
        if original.read_bytes()!=apk:raise ValueError('Retained APK differs from verified original')
        from verify_release_candidate import run_tool
        java=json.loads((ROOT/'app/build/recovery-tools/launcher-config.json').read_text(encoding='utf-8-sig')).get('java_home')
        if java:os.environ['JAVA_HOME']=java
        signature=run_tool(sdk/'build-tools/35.0.0/apksigner.bat','verify','--print-certs',original)
        if re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]+)$',signature,re.M)!=[cert]:raise ValueError('Original signing identity mismatch')
        if absent:
            # Refuse races or any retained installed/kept-data package. No
            # uninstall, downgrade, verifier bypass or data clear is performed.
            if ('package:'+PACKAGE) in operation('shell','pm','list','packages','-u',PACKAGE).splitlines():raise ValueError('Target appeared; retain it for review')
            import uuid
            remote='/data/local/tmp/garmentiva-original-recovery-'+uuid.uuid4().hex+'.apk'
            STAGE='reinstall-absent-original'
            try:
                operation('push',str(original),remote)
                if operation('shell','pm','install','--user','0',remote)!='Success':raise ValueError('Original fallback install failed')
            finally:operation('shell','rm','-f',remote) # Generated APK only.
            operation('shell','cmd','package','install-existing','--user','10',PACKAGE)
    # The store is a protected Fire service and cannot be force-stopped. Its
    # conflicting update cannot replace the retained other-profile signer.
    # Never disable that protection or remove another user's package.
    if not absent and before['0']=='false':
        STAGE='reinstate-owner-profile'
        operation('shell','cmd','package','install-existing','--user','0',PACKAGE)
    operation('shell','am','force-stop','--user','0',PACKAGE)
    after=original_owner_state(operation('shell','dumpsys','package',PACKAGE))
    if (after['0']!='true' or (absent and after!={'0':'true','10':'true'})
        or (not absent and {k:v for k,v in before.items() if k!='0'}!={k:v for k,v in after.items() if k!='0'})):raise ValueError('Profile state changed unexpectedly')
    STAGE='check-empty-owner-storage'
    names=set(operation('shell','run-as',PACKAGE,'ls','-A').splitlines())
    if names-ROOTS-CACHE_ROOTS:raise ValueError('Unexpected owner storage')
    # Existing owner data is never silently replaced. Empty directories are OK.
    for name in sorted(names&ROOTS):
        if operation('shell','run-as',PACKAGE,'ls','-A',name):raise ValueError('Owner storage is not empty; retained without overwrite')
    operation('shell','run-as',PACKAGE,'mkdir','-p','cache')
    operation('shell','run-as',PACKAGE,'mkdir','cache/original-recovery-input')
    target='cache/original-recovery-input/original.tar'
    STAGE='restore-original-files'
    try:
        result=subprocess.run(device+['shell','run-as',PACKAGE,'tee',target+'.b64'],input=base64.b64encode(raw),stdout=subprocess.DEVNULL,stderr=subprocess.PIPE,timeout=120)
        if result.returncode:raise ValueError('Original private transfer failed')
        operation('shell','run-as',PACKAGE,'sh','-c',"'base64 -d "+target+'.b64 > '+target+"'")
        received=operation('shell','run-as',PACKAGE,'base64',target,raw=True)
        if base64.b64decode(b''.join(received.split()),validate=True)!=raw:raise ValueError('Original private transfer mismatch')
        operation('shell','run-as',PACKAGE,'tar','-xf',target)
    finally:
        operation('shell','run-as',PACKAGE,'rm','-f',target,target+'.b64')
        operation('shell','run-as',PACKAGE,'rmdir','cache/original-recovery-input')
    STAGE='verify-restored-original'
    restored=operation('exec-out','run-as',PACKAGE,'tar','-cf','-',*roots,raw=True)
    if read_private_tar(restored)!=files:raise ValueError('Original private-file verification failed; recovery vaults retained')
    restored_logical,_=logical_from_private(restored,folder)
    if decode(restored_logical)!=decode(logical):raise ValueError('Original records/photos did not verify')
    proof=dict(original_owner_profile_restored=True,all_selected_private_files_match_verified_recovery=True,records_and_referenced_photos_verified=True,
        other_profile_installation_flags_unchanged=not absent,verified_empty_secondary_original_installation_reinstated=absent,
        other_profile_user_files_restored_or_overwritten=False,lat_installed=False,recognition_enabled=False,checkout_enabled=False,paid_service_used=False)
    (folder/'physical-owner-rollback.private.json').write_text(json.dumps(proof,indent=2)+'\n')
    message='Original owner-profile files and records/photos restored and verified. '
    message+=('Verified-empty secondary installation reinstated; no secondary user files restored or overwritten. ' if absent else 'Other profile untouched. ')
    print(json.dumps(dict(ok=True,message=message+'Open the original Fire app to review your data and resume reminders.',proof=proof)))

if __name__=='__main__':
    try:main()
    except Exception as error:
        if FOLDER is not None:
            (FOLDER/'original-owner-recovery-attempt.private.json').write_text(json.dumps(dict(stage=STAGE,error_type=type(error).__name__,completed=False))+'\n')
        print(json.dumps(dict(ok=False,stage=STAGE,error_type=type(error).__name__,message='Original recovery did not complete. No vault or other-profile data was deleted. Keep the device and protected recovery copies for investigation.')))
        sys.exit(1)
