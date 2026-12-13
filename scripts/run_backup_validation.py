"""Guarded synthetic QA backup checks. Never clears data or installs the main package."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
from verify_release_candidate import ROOT,run_tool
from preservation_lock import qa_lock

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--device',choices=['fire','emulator'],required=True);parser.add_argument('--name',required=True);parser.add_argument('--build',action='store_true');args=parser.parse_args()
    if not re.fullmatch('[A-Za-z0-9_-]+',args.name):parser.error('Invalid result name')
    if args.build:
        log=ROOT/'app/build'/('backup-'+args.name+'-build.txt')
        with log.open('wb') as stream:
            result=subprocess.run([str(ROOT/('gradlew.bat' if os.name=='nt' else 'gradlew')),'-PprivateBackupValidation=true',':core:test',':app:assembleQa',':app:assembleQaAndroidTest','--console=plain','--max-workers=2'],cwd=ROOT,stdout=stream,stderr=subprocess.STDOUT)
        if result.returncode:raise ValueError('Backup QA build failed; original app retained')
    sdk=Path(os.environ.get('ANDROID_HOME') or Path(os.environ['LOCALAPPDATA'])/'Android/Sdk')
    adb=sdk/'platform-tools'/('adb.exe' if os.name=='nt' else 'adb')
    def command(*parts):return subprocess.check_output([str(adb),*parts],text=True,encoding='utf-8',errors='strict',timeout=60).strip()
    devices=[line.split()[0] for line in command('devices').splitlines()[1:] if line.endswith('\tdevice')]
    if args.device=='fire':candidates=[s for s in devices if not s.startswith('emulator-') and command('-s',s,'shell','getprop','ro.product.manufacturer').lower()=='amazon']
    else:candidates=[s for s in devices if s.startswith('emulator-') and command('-s',s,'emu','avd','name').splitlines()[0]=='GarmentivaRelease_API36']
    if len(candidates)!=1:raise ValueError('Expected exactly the owned target device')
    serial=candidates[0];folder=ROOT/'app/build'/('backup-guard-'+args.name);folder.mkdir(exist_ok=True)
    signer=sdk/'build-tools/35.0.0'/('apksigner.bat' if os.name=='nt' else 'apksigner')
    def certificate(path):return re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]+)$',run_tool(signer,'verify','--print-certs',path),re.M)
    for package,apk in [('com.garmentiva.app.qa',ROOT/'app/build/outputs/apk/qa/app-qa.apk'),('com.garmentiva.app.qa.test',ROOT/'app/build/outputs/apk/androidTest/qa/app-qa-androidTest.apk')]:
        found=command('-s',serial,'shell','pm','path',package).splitlines()
        if not found:continue
        if len(found)!=1 or not found[0].startswith('package:/data/app/') or not found[0].endswith('/base.apk'):raise ValueError('Unexpected QA install; preserve data')
        old=folder/(package+'-before.apk');command('-s',serial,'pull',found[0][8:],str(old))
        if certificate(old)!=certificate(apk):raise ValueError('QA signing mismatch; no uninstall or override')
    found=command('-s',serial,'shell','pm','path','com.garmentiva.app').splitlines()
    if len(found)!=1 or not found[0].startswith('package:/data/app/') or not found[0].endswith('/base.apk'):raise ValueError('Expected the preserved main installation')
    before=folder/'main-before.apk';command('-s',serial,'pull',found[0][8:],str(before));original=hashlib.sha256(before.read_bytes()).hexdigest()
    result=subprocess.run([sys.executable,str(ROOT/'scripts/run_device_validation.py'),'--serial',serial,'--class-filter','com.garmentiva.app.RecordBackupTest','--expected-tests','12','--name',args.name],stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
    (folder/'runner.txt').write_bytes(result.stdout)
    after=folder/'main-after.apk';command('-s',serial,'pull',found[0][8:],str(after))
    same=hashlib.sha256(after.read_bytes()).hexdigest()==original
    report=dict(scope='Synthetic backup tests in QA only; main app APK readback preservation guard',qa_test_runner_exit=result.returncode,main_apk_unchanged=same,main_clear_uninstall_or_replacement=False,only_matching_certificate_qa_packages_updated=True,private_personal_data_used=False)
    (folder/'guard.json').write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8');print(json.dumps(report))
    return result.returncode if same else 1
if __name__=='__main__':
    with qa_lock():sys.exit(main())
