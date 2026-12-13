"""Copy only verified encrypted vaults to the owner's existing Fire, when explicitly requested.

No plaintext, passphrase, original keystore or DPAPI configuration is transferred.
No app is installed, uninstalled, stopped, cleared or granted an entitlement.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile
import uuid
import re

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--recovery-directory',type=Path,required=True);args=parser.parse_args()
    folder=args.recovery_directory.resolve();allowed=(Path.home()/'.codex/garmentiva-recovery').resolve()
    if not folder.is_relative_to(allowed) or folder==allowed:raise ValueError('Protected recovery directory required')
    report_path=folder/'recovery-report.private.json';report=json.loads(report_path.read_text())
    if report.get('owner_reentered_phrase_verification_passed') is not True or report.get('fire',{}).get('android_migration_probe_passed') is not True:raise ValueError('Complete actual recovery verification before copying')
    names={'signing.garmvault':b'S','records.garmvault':b'D','rollback.garmvault':b'R'}
    for name,purpose in names.items():
        raw=(folder/name).read_bytes()
        if raw[:9]!=b'GARMVLT1'+purpose or hashlib.sha256(raw).hexdigest()!=report['vaults'][name]['sha256']:raise ValueError('Recovery file changed')
    sdk=Path(os.environ['LOCALAPPDATA'])/'Android/Sdk';adb=sdk/'platform-tools/adb.exe'
    def command(*parts):return subprocess.check_output([str(adb),*parts],text=True,encoding='utf-8',errors='strict',stderr=subprocess.PIPE,timeout=120).strip()
    devices=[line.split()[0] for line in command('devices').splitlines()[1:] if line.endswith('\tdevice')]
    fires=[s for s in devices if not s.startswith('emulator-') and command('-s',s,'shell','getprop','ro.product.manufacturer').lower()=='amazon']
    if len(fires)!=1:raise ValueError('Expected only the existing personal Fire')
    serial=fires[0];existing=report.get('independent_offline_copy_verified') is True
    remote=report.get('offline_copy_path') if existing else '/sdcard/Download/Garmentiva-Recovery/'+uuid.uuid4().hex
    if not isinstance(remote,str) or not re.fullmatch('/sdcard/Download/Garmentiva-Recovery/[0-9a-f]{32}',remote):raise ValueError('Unexpected recovery-copy path')
    if not existing:
        command('-s',serial,'shell','mkdir','-p','/sdcard/Download/Garmentiva-Recovery')
        command('-s',serial,'shell','mkdir',remote) # Exclusive new folder: never replace existing recovery files.
    with tempfile.TemporaryDirectory(prefix='verify-offline-copy-',dir=folder) as temporary:
        if not Path(temporary).resolve().is_relative_to(folder):raise ValueError('Unsafe temporary directory')
        for name in names:
            if not existing:command('-s',serial,'push',str(folder/name),remote+'/'+name)
            local=Path(temporary)/name;command('-s',serial,'pull',remote+'/'+name,str(local))
            if hashlib.sha256(local.read_bytes()).hexdigest()!=report['vaults'][name]['sha256']:raise ValueError('Offline copy readback failed; originals retained')
    report.update(independent_offline_copy_verified=True,offline_copy_medium='Existing physical Fire shared Downloads; encrypted vaults only',offline_copy_path=remote)
    report['signing']['independent_offline_copy_verified']=True
    report_path.write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
    print(json.dumps(dict(encrypted_copies_verified_on_existing_separate_physical_device=True,plaintext_or_passphrases_transferred=False,original_app_modified=False,paid_service_used=False)))
if __name__=='__main__':main()
