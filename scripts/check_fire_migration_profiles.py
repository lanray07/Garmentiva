"""Read-only profile gate before any personal Fire signing-key migration."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess

def require_single_owner_profile(text,current_user):
    states=dict(re.findall(r'^\s*User (\d+):[^\n]*\binstalled=(true|false)\b',text,re.M))
    # Even inactive secondary-profile state requires an explicit preservation
    # review. Do not infer disposable data from an installed=false flag.
    if str(current_user)!='0' or states!={'0':'true'}:
        raise ValueError('Multi-profile or unknown installation requires preservation review before replacement')
    return True

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--serial',required=True);args=parser.parse_args()
    if not re.fullmatch(r'[A-Za-z0-9]{8,64}',args.serial):raise ValueError('Explicit physical Fire required')
    adb=Path(os.environ['LOCALAPPDATA'])/'Android/Sdk/platform-tools/adb.exe'
    def read(*parts):return subprocess.check_output([str(adb),'-s',args.serial,*parts],stderr=subprocess.PIPE,timeout=60).decode('utf-8',errors='strict').strip()
    if read('shell','getprop','ro.product.manufacturer').lower()!='amazon':raise ValueError('Expected Amazon Fire')
    require_single_owner_profile(read('shell','dumpsys','package','com.garmentiva.app'),read('shell','am','get-current-user'))
    print(json.dumps(dict(single_owner_profile_gate_passed=True,device_modified=False)))

if __name__=='__main__':
    try:main()
    except Exception:
        print(json.dumps(dict(single_owner_profile_gate_passed=False,replacement_blocked=True,device_modified=False,message='Review all Fire profiles and their recoverable data before any signing-key replacement.')))
        raise SystemExit(2)
