import unittest
from run_profile_inventory import checked_inventory,installation_flags,require_profile_context

GOOD='''INSTRUMENTATION_RESULT: preservation_inventory_passed=true
INSTRUMENTATION_RESULT: actual_profile_confirmed=true
INSTRUMENTATION_RESULT: credential_and_device_storage_readable=true
INSTRUMENTATION_RESULT: permanent_file_count=0
INSTRUMENTATION_RESULT: permanent_file_manifest_sha256={digest}
INSTRUMENTATION_RESULT: permanent_files_stable_during_inventory=true
INSTRUMENTATION_RESULT: app_private_files_written_or_deleted_by_probe=false
INSTRUMENTATION_CODE: -1
'''.format(digest='a'*64)

class InventoryProofTests(unittest.TestCase):
    def test_only_unlocked_explicit_profile_from_owner_or_target_context(self):
        require_profile_context('0','RUNNING_UNLOCKED',10)
        require_profile_context('10','RUNNING_UNLOCKED',10)
        for current,state,profile in (('11','RUNNING_UNLOCKED',10),('0','RUNNING_LOCKED',10),('10','STOPPED',10),('0','RUNNING_UNLOCKED',0)):
            with self.subTest(current=current,state=state,profile=profile),self.assertRaises(ValueError):require_profile_context(current,state,profile)
    def test_empty_and_nonempty_inventory_are_distinct(self):
        self.assertTrue(checked_inventory(GOOD))
        self.assertFalse(checked_inventory(GOOD.replace('permanent_file_count=0','permanent_file_count=2')))
    def test_incomplete_corrupt_and_duplicate_results_are_rejected(self):
        for value in (GOOD.replace('actual_profile_confirmed=true','actual_profile_confirmed=false'),
            GOOD.replace('permanent_file_count=0','permanent_file_count=-1'),GOOD.replace('permanent_file_count=0','permanent_file_count=10001'),
            GOOD.replace('INSTRUMENTATION_CODE: -1','INSTRUMENTATION_CODE: 1'),GOOD+'INSTRUMENTATION_RESULT: permanent_file_count=0\n',
            GOOD.replace('app_private_files_written_or_deleted_by_probe=false','app_private_files_written_or_deleted_by_probe=true')):
            with self.subTest(value=value),self.assertRaises(ValueError):checked_inventory(value)
    def test_installation_state_requires_actual_profile_entries(self):
        self.assertEqual(installation_flags('User 0: installed=true stopped=true\nUser 10: installed=true'),{'0':'true','10':'true'})
        with self.assertRaises(ValueError):installation_flags('')

if __name__=='__main__':unittest.main()
