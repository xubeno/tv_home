from pathlib import Path
import sys,json,time,re,subprocess
p=Path(__file__).resolve().parent;root=p.parents[3]
sys.path.insert(0,str(root/'cleanyourtv-living/custom-tools'))
from clean_tv import Adb
a=Adb('adb','192.168.2.120:5555');before=json.loads((p/'before.json').read_text())
if a.identity()!=before['identity']:raise SystemExit('Device/firmware mismatch')
native='com.ts.launcher';component=native+'/com.gathin.tvhome.MainActivity';old='com.gathin.tvhome';stock='com.mitv.tvhome'
record={'steps':[]};ok=False

def step(label,*args):
 out=a.shell(*args);record['steps'].append({'step':label,'output':out});(p/'activation.json').write_text(json.dumps(record,ensure_ascii=False,indent=2)+'\n');return out
try:
 step('enable complete native launcher','pm','enable','--user','0',native)
 step('open complete native launcher','am','start','-W','-n',component)
 time.sleep(1)
 a.exchange('guard_hold')
 key='enabled_accessibility_services';current=a.shell('settings','get','secure',key)
 ours={old+'/.HomeKeyService',old+'/'+old+'.HomeKeyService'}
 members=[x for x in current.split(':') if x and x!='null' and x not in ours]
 if members:a.shell('settings','put','secure',key,':'.join(members))
 else:a.shell('settings','delete','secure',key)
 for unused in range(20):
  if not a.exchange('home_mode').get('bound'):break
  time.sleep(.2)
 if a.exchange('home_mode').get('bound'):raise RuntimeError('Old guard still bound')
 step('disable previous local launcher, data retained','pm','disable-user','--user','0',old)
 step('prefer full native Home','cmd','package','set-home-activity','--user','0',component)
 step('disable stock Home, data retained','pm','disable-user','--user','0',stock)
 step('prefer full native Home after stock disabled','cmd','package','set-home-activity','--user','0',component)
 home=step('resolve native Home','cmd','package','resolve-activity','--brief','-a','android.intent.action.MAIN','-c','android.intent.category.HOME')
 if component not in home:raise RuntimeError('Native Home not selected')
 step('open settings','am','start','-W','-a','android.settings.SETTINGS')
 step('send system Home','input','keyevent','KEYCODE_HOME')
 fronts=[]
 for pause in [1,3]:
  time.sleep(pause);dump=a.shell('dumpsys','activity','activities');m=re.search(r'topResumedActivity=ActivityRecord\{[^}]* u0 ([^ ]+)',dump);fronts.append(m.group(1) if m else None)
 if any(x!=component for x in fronts):raise RuntimeError('Native Home not foreground: '+str(fronts))
 (p/'native-activities.txt').write_text(dump)
 step('persist package changes','sync')
 record.update(home=home,foreground=fronts,result='passed',physical_home='pending',standby='pending',reboot='pending');ok=True
 print({'system_home':'passed','component':component,'foreground':fronts,'old_guard':'paused; old package disabled'})
finally:
 if not ok:
  record['result']='failed';subprocess.run([sys.executable,str(p/'restore.py'),a.serial],check=True)
 (p/'activation.json').write_text(json.dumps(record,ensure_ascii=False,indent=2)+'\n')
