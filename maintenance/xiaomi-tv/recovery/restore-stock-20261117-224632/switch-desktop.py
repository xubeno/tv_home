from pathlib import Path
import argparse
import json
import re
import subprocess
import sys

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
sys.path.insert(0, str(ROOT / 'cleanyourtv-living/custom-tools'))
from clean_tv import Adb

parser = argparse.ArgumentParser(description='Switch between the retained Xiaomi and current full custom desktop; never uninstall or clear data.')
parser.add_argument('mode', choices=['stock', 'custom'])
parser.add_argument('serial', nargs='?', default='192.168.2.120:5555')
args = parser.parse_args()
subprocess.run(['adb', 'connect', args.serial], check=True, timeout=20)
adb = Adb('adb', args.serial)
expected = json.loads((HERE.parent / 'full-native-home-trial/before.json').read_text())['identity']
if adb.identity() != expected:
    raise RuntimeError('Device/firmware mismatch; no changes made')

stock = 'com.mitv.tvhome/.MainActivityUserMode'
custom = 'com.ts.launcher/com.gathin.tvhome.MainActivity'
voice_before = adb.shell('settings', 'get', 'secure', 'enabled_accessibility_services')
if 'com.gathin.tvhome/' in voice_before:
    raise RuntimeError('Old Home guard is still configured; finish full restoration first')

target, other = (stock, custom) if args.mode == 'stock' else (custom, stock)
adb.shell('pm', 'enable', '--user', '0', target.split('/')[0])
try:
    # Xiaomi's stock Home is permission protected; use the system Home key path.
    if args.mode == 'custom':
        output = adb.shell('am', 'start', '-W', '-n', target)
        if 'Error' in output:
            raise RuntimeError(output)
    adb.shell('cmd', 'package', 'set-home-activity', '--user', '0', target)
    adb.shell('pm', 'disable-user', '--user', '0', 'com.gathin.tvhome')
    adb.shell('pm', 'disable-user', '--user', '0', other.split('/')[0])
    adb.shell('cmd', 'package', 'set-home-activity', '--user', '0', target)
    adb.shell('input', 'keyevent', 'KEYCODE_HOME')
    home = adb.shell('cmd', 'package', 'resolve-activity', '--brief', '-a', 'android.intent.action.MAIN', '-c', 'android.intent.category.HOME')
    role = adb.shell('cmd', 'role', 'get-role-holders', '--user', '0', 'android.app.role.HOME')
    activity = adb.shell('dumpsys', 'activity', 'activities')
    front = re.search(r'topResumedActivity=ActivityRecord\{[^}]* u0 ([^ ]+)', activity)
    if target not in home or role != target.split('/')[0] or not front or front.group(1) != target:
        raise RuntimeError('Home verification failed')
    voice_after = adb.shell('settings', 'get', 'secure', 'enabled_accessibility_services')
    if voice_after != voice_before:
        raise RuntimeError('Accessibility changed unexpectedly')
    result = {'mode': args.mode, 'home': home, 'role': role, 'foreground': front.group(1),
              'accessibility': voice_after,
              'disabled_packages': adb.shell('pm', 'list', 'packages', '-d', '--user', '0'),
              'app_data': 'retained; no uninstall or data clearing',
              'physical_remote': 'not_tested', 'reboot': 'not_tested'}
    (HERE / ('verified-' + args.mode + '.json')).write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n')
    print(json.dumps(result, ensure_ascii=False, indent=2), flush=True)
except Exception:
    # Keep the original Xiaomi Home available if switching fails.
    adb.shell('pm', 'enable', '--user', '0', 'com.mitv.tvhome')
    adb.shell('cmd', 'package', 'set-home-activity', '--user', '0', stock)
    adb.shell('input', 'keyevent', 'KEYCODE_HOME')
    raise
