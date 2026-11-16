from pathlib import Path
import json,sys,time,re
p=Path(__file__).resolve().parent
root=p.parents[2]
sys.path.insert(0,str(root/'cleanyourtv-living/custom-tools'))
from clean_tv import Adb
serial=sys.argv[1] if len(sys.argv)>1 else '192.168.2.120:5555'
a=Adb('adb',serial)
if '--if-active' in sys.argv:
 dump=a.shell('dumpsys','package','com.ts.launcher')
 match=re.search(r'^\s*User 0:.*\benabled=(\d+)\b',dump,re.M)
 if not match or int(match.group(1)) not in (0,1):raise SystemExit(0)
before=json.loads((p/'before.json').read_text())
if a.identity()!=before['identity']:raise SystemExit('Device/firmware mismatch; restore stopped')
stock='com.mitv.tvhome';helper='com.ts.launcher'
# Restore a usable system Home before withdrawing the trial's Home entry.
verbs={0:'default-state',1:'enable',2:'disable',3:'disable-user',4:'disable-until-used'}
a.shell('pm',verbs[before['packages'][stock]],'--user','0',stock)
if a.shell('pm','path',helper):a.shell('pm','disable-user','--user','0',helper)
a.shell('cmd','package','set-home-activity','--user','0',stock+'/.MainActivityUserMode')
resolved=a.shell('cmd','package','resolve-activity','--brief','-a','android.intent.action.MAIN','-c','android.intent.category.HOME')
if stock+'/.MainActivityUserMode' not in resolved:raise SystemExit('Stock Home not resolved; original launcher is enabled, manual check needed')
a.exchange('guard_restore',before['guard'])
# Only restore our accessibility membership; preserve any unrelated later additions.
key='enabled_accessibility_services';mine='com.gathin.tvhome/.HomeKeyService';full='com.gathin.tvhome/com.gathin.tvhome.HomeKeyService'
current=a.shell('settings','get','secure',key)
entries=[] if current in ('null','') else current.split(':')
old=before['settings'][key]
wanted=any(x in (mine,full) for x in old.split(':'))
entries=[x for x in entries if x not in (mine,full)]
if wanted:entries.append(mine)
if entries:a.shell('settings','put','secure',key,':'.join(entries));a.shell('settings','put','secure','accessibility_enabled','1')
else:a.shell('settings','delete','secure',key);a.shell('settings','put','secure','accessibility_enabled',before['settings']['accessibility_enabled'])
a.shell('am','start','-n','com.gathin.tvhome/.MainActivity')
for unused in range(10):
 mode=a.exchange('home_mode')
 if mode.get('bound'):break
 time.sleep(.3)
(p/'restore-verification.json').write_text(json.dumps({'home':resolved,'guard':a.exchange('guard_state'),'mode':mode},ensure_ascii=False,indent=2)+'\n')
print('Restored pre-trial Home guard and preserved launcher configuration:',mode)
