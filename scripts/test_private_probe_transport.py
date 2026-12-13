"""Test the actual private-transfer boundary with synthetic control bytes only."""
import base64
import subprocess
import unittest
from unittest.mock import patch
from protect_recovery import send_private_file

class PrivateTransportTests(unittest.TestCase):
    def test_control_bytes_are_armored_and_verified(self):
        data=bytes(range(256))*32;operations=[]
        def operation(parts):
            operations.append(parts)
            return base64.encodebytes(data) if 'base64' in parts else b''
        with patch('protect_recovery.subprocess.run',return_value=subprocess.CompletedProcess([],0)) as run:
            send_private_file(['adb'],'backup.garmvault',data,operation)
        self.assertEqual(base64.b64encode(data),run.call_args.kwargs['input'])
        self.assertNotIn(b'\x1a',run.call_args.kwargs['input'])
        self.assertEqual(subprocess.DEVNULL,run.call_args.kwargs['stdout'])
        self.assertTrue(operations[-1][-1].endswith('.b64'))
    def test_changed_readback_fails_before_success(self):
        with patch('protect_recovery.subprocess.run',return_value=subprocess.CompletedProcess([],0)):
            with self.assertRaisesRegex(ValueError,'readback'):
                send_private_file(['adb'],'probe.private.json',b'synthetic',lambda parts:base64.b64encode(b'changed'))
    def test_arbitrary_path_is_rejected_before_transfer(self):
        with patch('protect_recovery.subprocess.run') as run:
            with self.assertRaises(ValueError):send_private_file(['adb'],'../outside',b'synthetic',lambda _:b'')
            run.assert_not_called()
if __name__=='__main__':unittest.main()
