from pathlib import Path
import argparse
import json
ROOT=Path(__file__).resolve().parents[1]
parser=argparse.ArgumentParser()
parser.add_argument('--tv-style', action='store_true', help='Check the opt-in launcher with embedded Media3 (4 MiB budget).')
parser.add_argument('--launcher-only', action='store_true', help='Check only the standard offline launcher.')
parser.add_argument('--embedded-vpn', action='store_true', help='Check the explicit single-APK VPN variant (128 MiB, including native core and geo assets).')
args=parser.parse_args()
results=[]
projects=[('launcher',128*1024*1024)] if args.embedded_vpn else [('launcher',4*1024*1024)] if args.tv_style else [('launcher',768*1024)] if args.launcher_only else [('launcher',768*1024),('companion/android',256*1024)]
for project,budget in projects:
    paths=list((ROOT/project/'app/build/outputs/apk/release').glob('*.apk'))
    if not paths:raise SystemExit('No release APK: '+project)
    for p in paths:
        size=p.stat().st_size
        results.append({'module':project,'file':p.name,'bytes':size,'budget':budget,'passed':size<=budget})
print(json.dumps(results,indent=2))
if not all(x['passed'] for x in results):raise SystemExit(1)
