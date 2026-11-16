from pathlib import Path
import json,sys,time,subprocess,re
p=Path(__file__).resolve().parent;root=p.parents[2]
sys.path.insert(0,str(root/'cleanyourtv-living/custom-tools'))
from clean_tv import Adb
a=Adb('adb','192.168.2.120:5555');before=json.loads((p/'before.json').read_text())
if a.identity()!=before['identity']:raise SystemExit('Device/firmware mismatch')
result={'steps':[]};success=False

def step(label,*args):
 out=a.shell(*args);result['steps'].append({'step':label,'output':out})
 (p/'trial.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n');return out
try:
 step('enable bridge','pm','enable','--user','0','com.ts.launcher')
 a.exchange('guard_hold')
 current=a.shell('settings','get','secure','enabled_accessibility_services')
 ours={'com.gathin.tvhome/.HomeKeyService','com.gathin.tvhome/com.gathin.tvhome.HomeKeyService'}
 entries=[x for x in current.split(':') if x and x!='null' and x not in ours]
 if entries:a.shell('settings','put','secure','enabled_accessibility_services',':'.join(entries))
 else:a.shell('settings','delete','secure','enabled_accessibility_services')
 for unused in range(10):
  if not a.exchange('home_mode').get('bound'):break
  time.sleep(.25)
 if a.exchange('home_mode').get('bound'):raise RuntimeError('Old guard remains bound')
 step('prefer bridge with stock enabled','cmd','package','set-home-activity','--user','0','com.ts.launcher/.HomeActivity')
 resolved=step('resolve with stock enabled','cmd','package','resolve-activity','--brief','-a','android.intent.action.MAIN','-c','android.intent.category.HOME')
 if 'com.ts.launcher/.HomeActivity' not in resolved:
  step('temporarily disable stock','pm','disable-user','--user','0','com.mitv.tvhome')
  step('prefer bridge after stock disabled','cmd','package','set-home-activity','--user','0','com.ts.launcher/.HomeActivity')
  resolved=step('resolve native bridge','cmd','package','resolve-activity','--brief','-a','android.intent.action.MAIN','-c','android.intent.category.HOME')
 if 'com.ts.launcher/.HomeActivity' not in resolved:raise RuntimeError('System did not choose the bridge')
 step('open settings','am','start','-W','-a','android.settings.SETTINGS')
 step('system Home injection','input','keyevent','KEYCODE_HOME')
 time.sleep(1)
 dump=a.shell('dumpsys','activity','activities');(p/'after-activities.txt').write_text(dump)
 m=re.search(r'topResumedActivity=ActivityRecord\{[^}]* u0 ([^ ]+)',dump)
 result['foreground']=m.group(1) if m else None
 if result['foreground']!='com.gathin.tvhome/.MainActivity':raise RuntimeError('Home did not forward to existing launcher')
 result['guard']=a.exchange('home_mode');result['guard_state']=a.exchange('guard_state')
 if result['guard']['bound'] or result['guard']['enabled']:raise RuntimeError('Old guard not isolated')
 config=subprocess.check_output(a.base+['shell','content','read','--uri','content://com.gathin.tvhome.theme/config.json'])
 if json.loads(config)!=json.loads((p/'config-before.json').read_bytes()):raise RuntimeError('Launcher config changed unexpectedly')
 result['config_unchanged']=True
 step('persist package state','sync')
 success=True;result['native_home']='passed';result['physical_home']='pending';result['standby']='pending';result['reboot']='pending'
 print({'native_home':'passed','foreground':result['foreground'],'guard':result['guard'],'config_unchanged':True})
finally:
 if not success:
  result['native_home']='failed';subprocess.run([sys.executable,str(p/'restore-current.py'),a.serial],check=True)
 (p/'trial.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n')
