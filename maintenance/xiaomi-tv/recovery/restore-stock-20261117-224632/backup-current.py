from pathlib import Path
import hashlib
import json
import subprocess

HERE = Path(__file__).resolve().parent
ADB = ['adb', '-s', '192.168.2.120:5555']

def run(*args):
    return subprocess.check_output(ADB + list(args), timeout=30)

manifest = {'files': {}, 'note': 'App-private preferences and imported static images remain on TV. No uninstall or data clearing.'}
paths = run('shell', 'pm', 'path', 'com.ts.launcher').decode().splitlines()
for index, line in enumerate(paths):
    if not line.startswith('package:'):
        raise RuntimeError('Unexpected package path')
    name = 'launcher-current.apk' if index == 0 else f'launcher-split-{index}.apk'
    subprocess.run(ADB + ['pull', line[len('package:'):], str(HERE / name)], check=True, timeout=60)

for name in ('config.json', 'wallpaper.jpg', 'wallpapers/cinnamoroll-blue-4k.jpg'):
    target = HERE / ('theme-' + name.replace('/', '-'))
    data = run('exec-out', 'content', 'read', '--uri', 'content://com.ts.launcher.theme/' + name)
    if data.startswith((b'Error', b'Exception')) or not data:
        raise RuntimeError('Theme backup failed: ' + name)
    if name.endswith('.json'):
        json.loads(data)
    elif not data.startswith(b'\xff\xd8'):
        raise RuntimeError('Invalid JPEG: ' + name)
    target.write_bytes(data)

for path in HERE.iterdir():
    if path.suffix in ('.apk', '.jpg') or path.name == 'theme-config.json':
        data = path.read_bytes()
        manifest['files'][path.name] = {'bytes': len(data), 'sha256': hashlib.sha256(data).hexdigest()}
(HERE / 'backup-manifest.json').write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + '\n')
print(json.dumps(manifest, ensure_ascii=False, indent=2), flush=True)
