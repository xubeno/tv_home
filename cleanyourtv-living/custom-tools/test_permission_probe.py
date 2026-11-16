import unittest
from clean_snapshot import permission_granted, PACKAGE

PERMISSION = 'android.permission.WRITE_SECURE_SETTINGS'


class PermissionProbeTests(unittest.TestCase):
    def test_revoked_development_permission_omitted_by_firmware_uses_api_result(self):
        class Probe:
            def exchange(self, command):
                self.command = command
                return {PERMISSION: False}
        adb = Probe()
        dump = 'Package [' + PACKAGE + '] (abc):\n requested permissions:\n  ' + PERMISSION
        self.assertFalse(permission_granted(adb, dump, PERMISSION))
        self.assertEqual('permission_state', adb.command)

    def test_missing_or_invalid_evidence_cannot_be_treated_as_denied(self):
        class Probe:
            def exchange(self, command):
                return {PERMISSION: 'false'}
        with self.assertRaises(RuntimeError):
            permission_granted(Probe(), '', PERMISSION)
        with self.assertRaises(RuntimeError):
            permission_granted(Probe(), 'Package [' + PACKAGE + ']\n' + PERMISSION, PERMISSION)

    def test_explicit_grant_does_not_need_probe(self):
        self.assertTrue(permission_granted(None, PERMISSION + ': granted=true', PERMISSION))
