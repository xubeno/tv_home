import tempfile
import unittest
from pathlib import Path
from clean_install import LOCAL_PROFILE, VERIFIED_PROFILE, setup_home, validate_home_profile


class LocalAdb:
    def __init__(self, firmware='OS3.0.28.0.UFTMATV', sdk='34', home='com.mitv.tvhome/.MainActivityUserMode'):
        self.firmware, self.sdk, self.home = firmware, sdk, home
        self.writes = []

    def identity(self):
        return {'model': 'MiTV-MFTR0', 'firmware': self.firmware, 'device': 'local-test'}

    def shell(self, *args):
        if args == ('getprop', 'ro.build.version.sdk'):
            return self.sdk
        if args[:3] == ('cmd', 'package', 'resolve-activity'):
            return 'priority=0\n' + self.home
        self.writes.append(args)
        raise AssertionError('Unexpected mutation before profile validation')


class LocalHomeProfileTests(unittest.TestCase):
    def test_local_firmware_is_not_accepted_by_default(self):
        adb = LocalAdb()
        with tempfile.TemporaryDirectory() as folder:
            with self.assertRaises(RuntimeError):
                setup_home(adb, Path(folder))
            self.assertEqual([], list(Path(folder).rglob('*')))
        self.assertEqual([], adb.writes)

    def test_explicit_local_profile_requires_exact_sdk_and_stock_home(self):
        validate_home_profile(LocalAdb(), LOCAL_PROFILE)
        for adb in [LocalAdb(sdk='33'), LocalAdb(home='other/.Home'), LocalAdb(firmware='OS3.0.29.0.UFTMATV')]:
            with self.subTest(sdk=adb.sdk, home=adb.home, firmware=adb.firmware):
                with self.assertRaises(RuntimeError):
                    validate_home_profile(adb, LOCAL_PROFILE)
                self.assertEqual([], adb.writes)

    def test_original_verified_profile_remains_unchanged(self):
        validate_home_profile(LocalAdb(firmware='OS3.0.101.0.UFTMATV'), VERIFIED_PROFILE)


if __name__ == '__main__':
    unittest.main()
