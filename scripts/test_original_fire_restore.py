import unittest
from restore_original_fire import original_owner_state,retained_apk_query,require_absent_original_review
from check_fire_migration_profiles import require_single_owner_profile

class OriginalOwnerRecoveryGuards(unittest.TestCase):
    def test_absent_fallback_requires_specific_review_and_empty_secondary(self):
        review=dict(scope='APPROVED_ALL_PROFILE_LAT_MIGRATION_WITH_ORIGINAL_FALLBACK',device_serial='TESTFIRE0001',original_apk_sha256='a'*64,all_profile_package_replacement_approved=True,original_fallback_approved=True)
        secondary=dict(secondary_permanent_app_files_empty=True,actual_secondary_profile_confirmed=True,credential_and_device_storage_readable=True)
        require_absent_original_review(review,'TESTFIRE0001','a'*64,secondary,{'0','10'})
        for changed in ({**review,'original_fallback_approved':False},{**review,'device_serial':'TESTFIRE0002'},{**review,'scope':'OTHER'}):
            with self.subTest(changed=changed),self.assertRaises(ValueError):require_absent_original_review(changed,'TESTFIRE0001','a'*64,secondary,{'0','10'})
        for changed,profiles in (({**secondary,'secondary_permanent_app_files_empty':False},{'0','10'}),(secondary,{'0','10','11'})):
            with self.subTest(changed=changed,profiles=profiles),self.assertRaises(ValueError):require_absent_original_review(review,'TESTFIRE0001','a'*64,changed,profiles)
    def test_apk_lookup_uses_retained_profile_when_owner_uninstalled(self):
        self.assertEqual(retained_apk_query({'0':'false','10':'true'}),('shell','pm','path','--user','10','com.garmentiva.app'))
        with self.assertRaises(ValueError):retained_apk_query({'0':'true','10':'false'})
    def test_migration_refuses_active_or_inactive_secondary_profile(self):
        for flag in ('true','false'):
            with self.subTest(flag=flag),self.assertRaises(ValueError):
                require_single_owner_profile('User 0: installed=true\nUser 10: installed='+flag,'0')
    def test_migration_requires_known_owner_only(self):
        self.assertTrue(require_single_owner_profile('User 0: installed=true','0'))
        for text,current in (('','0'),('User 0: installed=false','0'),('User 0: installed=true','10')):
            with self.subTest(text=text,current=current),self.assertRaises(ValueError):require_single_owner_profile(text,current)
    def test_retained_original_requires_other_profile(self):
        sample='  versionCode=2 minSdk=26\n  versionName=0.2.0\n  User 0: installed=false stopped=true\n  User 10: installed=true stopped=true\n'
        self.assertEqual(original_owner_state(sample),{'0':'false','10':'true'})
        self.assertEqual(original_owner_state(sample.replace('User 0: installed=false','User 0: installed=true'))['0'],'true')
    def test_foreign_version_and_missing_profile_rejected(self):
        for sample in ('versionCode=6 minSdk=26\nversionName=0.5.0-lat\nUser 0: installed=false\nUser 10: installed=true',
            'versionCode=2 minSdk=26\nversionName=0.2.0\nUser 0: installed=false',
            'versionCode=2 minSdk=26\nversionName=0.2.0\nUser 0: installed=false\nUser 10: installed=false'):
            with self.subTest(sample=sample),self.assertRaises(ValueError):original_owner_state(sample)

if __name__=='__main__':unittest.main()
