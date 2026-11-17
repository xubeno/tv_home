from pathlib import Path
import json
import shutil
import sys

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
sys.path.insert(0, str(ROOT / 'cleanyourtv-living/custom-tools'))
from clean_tv import Adb, atomic_json, single_instance
from clean_snapshot import Snapshot

adb = Adb('adb', '192.168.2.120:5555')
snapshot = Snapshot(adb, HERE.parent / 'backups')
with single_instance(snapshot.path.parent):
    receipt = snapshot.load()
    if receipt['status'] != 'needs_review' or receipt.get('conflicts') != ['setting:secure:accessibility_enabled']:
        raise RuntimeError('Unexpected restore conflict; no changes made')
    current = snapshot.state()
    services_key = 'setting:secure:enabled_accessibility_services'
    enabled_key = 'setting:secure:accessibility_enabled'
    remaining = ':'.join(x for x in current[services_key].split(':') if not x.startswith('com.gathin.tvhome/'))
    if not remaining or 'com.xiaomi.voicecontrol/' not in remaining or current[enabled_key] != '1':
        raise RuntimeError('Voice accessibility state changed; no changes made')
    if receipt['restore_targets'][services_key] != remaining or enabled_key in receipt['restore_targets']:
        raise RuntimeError('Restore plan would change voice services; no changes made')
    shutil.copy2(snapshot.path, HERE / 'installation-before-conflict-resolution.json')
    receipt['conflict_resolution'] = {
        'setting:secure:accessibility_enabled': 'Keep current value 1: Xiaomi voice service was added after the original installation snapshot.',
        'scope': 'Resume existing durable targets only; original before/after snapshots retained.'
    }
    receipt['status'] = 'restoring'
    receipt['conflicts'] = []
    atomic_json(snapshot.path, receipt)
    snapshot.restore()
print('Original guard/permission deltas restored; Xiaomi voice accessibility retained.', flush=True)
