"""Run the read-only same-signer prototype inventory in an unlocked secondary Fire profile.

No target install/update, uninstall, clear, account operation or content export.
Only the separate opt-in instrumentation helper may be installed. Raw output
stays in the existing protected recovery directory; stdout is redacted.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import uuid
from datetime import datetime,timezone
from verify_release_candidate import run_tool

ROOT=Path(__file__).resolve().parents[1]
TARGET='com.garmentiva.app'
PROBE='com.garmentiva.preservation.probe'

def checked_inventory(text):
    values={}
    for key,value in re.findall(r'^INSTRUMENTATION_RESULT: ([a-z_][a-z0-9_]*)=(.*)$',text,re.M):
        if key in values:raise ValueError('Duplicate inventory result')
        values[key]=value.strip()
    for key in ('preservation_inventory_passed','actual_profile_confirmed','credential_and_device_storage_readable','permanent_files_stable_during_inventory'):
        if values.get(key)!='true':raise ValueError('Inventory did not validate')
    if values.get('app_private_files_written_or_deleted_by_probe')!='false' or not re.fullmatch(r'[0-9a-f]{64}',values.get('permanent_file_manifest_sha256','')):raise ValueError('Invalid inventory proof')
    count=values.get('permanent_file_count','')
    if not re.fullmatch(r'0|[1-9][0-9]{0,4}',count) or int(count)>10000:raise ValueError('Invalid permanent-file count')
    if len(re.findall(r'^INSTRUMENTATION_CODE: -1\s*$',text,re.M))!=1 or re.search(r'^INSTRUMENTATION_(?:FAILED|ABORTED)',text,re.M):raise ValueError('Inventory execution incomplete')
    return int(count)==0

def installation_flags(text):
    result=dict(re.findall(r'^\s*User (\d+):[^\n]*\binstalled=(true|false)\b',text,re.M))
    if not result:raise ValueError('Missing profile installation state')
    return result

def require_profile_context(current,state,profile):
    if not 1<=profile<=999 or current not in ('0',str(profile)) or state!='RUNNING_UNLOCKED':
        raise ValueError('Explicit secondary profile must be unlocked; owner or intended profile must be current')

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial',required=True);parser.add_argument('--user',type=int,required=True)
    parser.add_argument('--recovery-directory',required=True,type=Path);args=parser.parse_args()
    if not re.fullmatch(r'[A-Za-z0-9]{8,64}',args.serial) or not 1<=args.user<=999:raise ValueError('Explicit existing secondary Fire profile required')
    folder=args.recovery_directory.resolve();allowed=(Path.home()/'.codex/garmentiva-recovery').resolve()
    if folder==allowed or not folder.is_relative_to(allowed) or not folder.is_dir():raise ValueError('Protected recovery folder required')
    original=json.loads((folder/'recovery-report.private.json').read_text())['fire']['original_apk_sha256']
    owner=json.loads((folder/'physical-owner-rollback.private.json').read_text())
    if owner.get('all_selected_private_files_match_verified_recovery') is not True:raise ValueError('Verified owner recovery required')
    cert=json.loads((ROOT/'deliverables/validation/main-package-live-auth/personal-fire-readback.json').read_text())['prototype_certificate_sha256']
    sdk=Path(os.environ['LOCALAPPDATA'])/'Android/Sdk';device=[str(sdk/'platform-tools/adb.exe'),'-s',args.serial]
    def operation(*parts,timeout=120):
        result=subprocess.run(device+list(parts),capture_output=True,timeout=timeout)
        if result.returncode:raise ValueError('Inventory platform operation failed')
        return result.stdout
    if operation('shell','getprop','ro.product.manufacturer').decode().strip().lower()!='amazon':raise ValueError('Expected Fire')
    require_profile_context(operation('shell','am','get-current-user').decode().strip(),operation('shell','am','get-started-user-state',str(args.user)).decode().strip(),args.user)
    before=installation_flags(operation('shell','dumpsys','package',TARGET).decode())
    if before.get('0')!='true' or before.get(str(args.user))!='true':raise ValueError('Original must remain installed in both profiles')
    probe=ROOT/'preservation-probe/build/outputs/apk/debug/preservation-probe-debug.apk'
    signature=run_tool(sdk/'build-tools/35.0.0/apksigner.bat','verify','--print-certs',probe)
    if re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]+)$',signature,re.M)!=[cert]:raise ValueError('Probe must use original signing identity')
    manifest=run_tool(sdk/'build-tools/35.0.0/aapt.exe','dump','xmltree',probe,'AndroidManifest.xml')
    if ('uses-permission' in manifest or 'E: activity' in manifest or 'E: service' in manifest or 'E: provider' in manifest
        or '"'+TARGET+'"' not in manifest or '"com.garmentiva.preservation.ProfileInventory"' not in manifest):raise ValueError('Inventory-only manifest required')
    def original_matches():
        lines=operation('shell','pm','path','--user',str(args.user),TARGET).decode().strip().splitlines()
        if len(lines)!=1 or not re.fullmatch(r'package:/data/app/[^\s]+/base\.apk',lines[0]):raise ValueError('Unexpected original APK location')
        with tempfile.TemporaryDirectory(prefix='inventory-original-check-',dir=folder) as temporary:
            local=Path(temporary)/'original.apk';operation('pull',lines[0][8:],str(local))
            if hashlib.sha256(local.read_bytes()).hexdigest()!=original:raise ValueError('Original APK changed')
    original_matches()
    # Separate transport from the device installer. The host adb install command
    # timed out before this Fire registered an install session. This uses the
    # normal package verifier, with no verification/parental-control bypass.
    existing=operation('shell','pm','path','--user',str(args.user),PROBE).decode().strip().splitlines()
    if existing:
        if len(existing)!=1 or not re.fullmatch(r'package:/data/app/[^\s]+/base\.apk',existing[0]):raise ValueError('Unexpected installed helper')
        with tempfile.TemporaryDirectory(prefix='inventory-helper-check-',dir=folder) as temporary:
            local=Path(temporary)/'helper.apk';operation('pull',existing[0][8:],str(local))
            if local.read_bytes()!=probe.read_bytes():raise ValueError('Existing helper differs from exact reviewed build')
    else:
        remote='/data/local/tmp/garmentiva-profile-probe-'+uuid.uuid4().hex+'.apk'
        try:
            operation('push',str(probe),remote)
            response=operation('shell','pm','install','-r','--user',str(args.user),remote).decode('utf-8',errors='strict')
            if response.strip()!='Success':raise ValueError('Inventory helper install did not succeed')
        finally:
            operation('shell','rm','-f',remote) # Only this generated APK, never target/profile files.
    raw=operation('shell','am','instrument','--user',str(args.user),'-w','-r','-e','expectedProfile',str(args.user),'-e','expectedCertificate',cert,'-e','expectedApk',original,PROBE+'/com.garmentiva.preservation.ProfileInventory',timeout=180)
    with (folder/('profile-inventory-'+uuid.uuid4().hex+'.private.txt')).open('xb') as stream:stream.write(raw)
    empty=checked_inventory(raw.decode('utf-8',errors='strict'))
    original_matches()
    if installation_flags(operation('shell','dumpsys','package',TARGET).decode())!=before:raise ValueError('Original profile installations changed')
    proof=dict(observed_at_utc=datetime.now(timezone.utc).isoformat(),helper_apk_sha256=hashlib.sha256(probe.read_bytes()).hexdigest(),actual_secondary_profile_confirmed=True,credential_and_device_storage_readable=True,permanent_files_stable_during_inventory=True,
        secondary_permanent_app_files_empty=empty,original_apk_unchanged=True,all_original_profile_installation_flags_unchanged=True,
        private_file_contents_exported=False,private_files_written_or_deleted_by_probe=False,target_uninstall_clear_or_update_used=False,
        recognition_enabled=False,checkout_enabled=False,paid_service_used=False,all_profile_migration_authorized=False)
    (folder/'secondary-profile-inventory.private.json').write_text(json.dumps(proof,indent=2)+'\n')
    print(json.dumps(proof))

if __name__=='__main__':
    try:main()
    except Exception as error:
        print(json.dumps(dict(inventory_passed=False,error_type=type(error).__name__,migration_blocked=True,message='Retain all installations and inspect the protected inventory outcome. No target clear or uninstall is used.')))
        raise SystemExit(1)
