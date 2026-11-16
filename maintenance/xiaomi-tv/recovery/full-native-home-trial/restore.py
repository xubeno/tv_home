from pathlib import Path
import json,sys,re,time
p=Path(__file__).resolve().parent;root=p.parents[3]
sys.path.insert(0,str(root/'cleanyourtv-living/custom-tools'))
from clean_tv import Adb
serial=sys.argv[1] if len(sys.argv)>1 else '192.168.2.120:5555'
a=Adb('adb',serial);before=json.loads((p/'before.json').read_text())
if a.identity()!=before['identity']:raise SystemExit('Device/firmware mismatch')
native='com.ts.launcher';old='com.gathin.tvhome';stock='com.mitv.tvhome'
installed='package:'+native in a.shell('pm','list','packages','--user','0',native).splitlines()
if '--if-active' in sys.argv:
 if not installed:raise SystemExit(0)
 dump=a.shell('dumpsys','package',native)
 state=re.search(r'^\s*User 0:.*\benabled=(\d+)\b',dump,re.M)
 if not state or int(state.group(1)) not in (0,1):raise SystemExit(0)
verbs={0:'default-state',1:'enable',2:'disable',3:'disable-user',4:'disable-until-used'}
a.shell('pm',verbs[before['package_states'][stock]],'--user','0',stock)
if installed:a.shell('pm','disable-user','--user','0',native)
a.shell('pm',verbs[before['package_states'][old]],'--user','0',old)
a.shell('cmd','package','set-home-activity','--user','0',stock+'/.MainActivityUserMode')
home=a.shell('cmd','package','resolve-activity','--brief','-a','android.intent.action.MAIN','-c','android.intent.category.HOME')
if stock+'/.MainActivityUserMode' not in home:raise SystemExit('Original Home enabled but not resolved; manual check needed')
if before['permissions'].get('android.permission.WRITE_SECURE_SETTINGS'):
 a.shell('pm','grant',old,'android.permission.WRITE_SECURE_SETTINGS')
a.exchange('guard_restore',before['guard'])
key='enabled_accessibility_services';mine=old+'/.HomeKeyService';full=old+'/'+old+'.HomeKeyService'
current=a.shell('settings','get','secure',key)
entries=[] if current in ('null','') else current.split(':')
entries=[x for x in entries if x not in (mine,full)]
if any(x in (mine,full) for x in before['settings'][key].split(':')):entries.append(mine)
if entries:
 a.shell('settings','put','secure',key,':'.join(entries));a.shell('settings','put','secure','accessibility_enabled','1')
else:
 a.shell('settings','delete','secure',key);a.shell('settings','put','secure','accessibility_enabled',before['settings']['accessibility_enabled'])
listener=old+'/'+old+'.GuardRevival'
if listener in before['settings']['enabled_notification_listeners'].split(':'):
 current=a.shell('settings','get','secure','enabled_notification_listeners')
 if listener not in current.split(':'):a.shell('cmd','notification','allow_listener',listener)
a.shell('am','start','-W','-n',old+'/.MainActivity')
for attempt in range(20):
 mode=a.exchange('home_mode')
 if mode.get('enabled') and mode.get('bound'):break
 time.sleep(.25)
result={'home':home,'mode':mode,'guard':a.exchange('guard_state'),'permissions':a.exchange('permission_state')}
(p/'restore-verification.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n')
if not mode.get('enabled') or not mode.get('bound'):raise SystemExit('Original Home restored; old guard needs further verification')
print('Restored previous desktop and triple-Home guard:',mode)
