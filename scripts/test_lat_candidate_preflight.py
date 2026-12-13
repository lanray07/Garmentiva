"""A rejected current invocation must not retain an earlier successful result."""
import json
from pathlib import Path
import tempfile
import sys
import unittest
from unittest.mock import patch
import run_lat_candidate_checks as runner

class LatPreflightTests(unittest.TestCase):
    def rejected_run(self,wrong_avd=False):
        with tempfile.TemporaryDirectory() as temporary:
            root=Path(temporary);folder=root/'deliverables/android/lat-candidate';folder.mkdir(parents=True)
            for name in ('Garmentiva-lat-candidate.apk','Garmentiva-lat-checks.apk'):(folder/name).write_bytes(b'synthetic')
            output=root/'deliverables/validation/main-package-lat';output.mkdir(parents=True)
            (output/'results.json').write_text(json.dumps(dict(complete=True,apk_sha256='previous')))
            calls=[]
            def command(parts,**kwargs):
                calls.append(parts)
                if parts[-3:]==['emu','avd','name']:return b'Other_AVD\n' if wrong_avd else b'GarmentivaRelease_API36\n'
                if parts[-2:]==['getprop','ro.kernel.qemu']:return b'1'
                if 'pm' in parts:return b''
                if 'uiautomator' in parts:return b'Synthetic hierarchy saved'
                if 'cat' in parts:return b'<hierarchy><node resource-id="android:id/aerr_wait" text="synthetic"/></hierarchy>'
                raise AssertionError('Unexpected command; no install is allowed in this test')
            def tool(*parts):
                if 'badging' in parts:return "package: name='com.garmentiva.app.test'"
                if 'xmltree' in parts:return 'android:targetPackage="com.garmentiva.app"'
                return 'Signer #1 certificate SHA-256 digest: '+'a'*64
            argv=['check','--sdk',str(root/'sdk'),'--certificate','a'*64,'--configured']
            with patch.object(runner,'ROOT',root),patch.object(sys,'argv',argv),patch.object(runner,'verify',return_value={'apk_sha256':'b'*64,'lat_configuration':{'configured':True}}),patch.object(runner,'run_tool',side_effect=tool),patch.object(runner.subprocess,'check_output',side_effect=command):
                with self.assertRaises(ValueError):runner.main()
            self.assertFalse(json.loads((output/'results.json').read_text())['complete'])
            self.assertIn('not started',(output/'instrumentation.txt').read_text())
            self.assertFalse(any('install' in call for call in calls))
    def test_health_failure_invalidates_previous_success(self):self.rejected_run()
    def test_wrong_emulator_invalidates_previous_success(self):self.rejected_run(wrong_avd=True)
if __name__=='__main__':unittest.main()
