from pathlib import Path
import json, os, subprocess, zipfile
p=Path(__file__).resolve().parent
root=Path('/private/tmp/cyt-build')
java=root/'jdk/jdk-17.0.21+9/Contents/Home'
sdk=root/'sdk';bt=sdk/'build-tools/35.0.0';android=sdk/'platforms/android-36/android.jar'
s=json.loads((p.parent/'signing.json').read_text())
e={**os.environ,'JAVA_HOME':str(java),'PATH':str(java/'bin')+os.pathsep+os.environ['PATH'],'BRIDGE_STORE_PASSWORD':s['password'],'BRIDGE_KEY_PASSWORD':s['password']}
def run(args): subprocess.run([str(x) for x in args],check=True,env=e)
(p/'classes').mkdir(exist_ok=True);(p/'dex').mkdir(exist_ok=True)
run([java/'bin/javac','-encoding','UTF-8','-source','8','-target','8','-classpath',android,'-d',p/'classes',p/'src/com/ts/launcher/HomeActivity.java'])
run([bt/'d8','--min-api','26','--lib',android,'--output',p/'dex',p/'classes/com/ts/launcher/HomeActivity.class'])
run([bt/'aapt','package','-f','-M',p/'AndroidManifest.xml','-I',android,'-F',p/'bridge-unsigned.apk'])
with zipfile.ZipFile(p/'bridge-unsigned.apk','a',zipfile.ZIP_DEFLATED) as z:z.write(p/'dex/classes.dex','classes.dex')
run([bt/'zipalign','-f','4',p/'bridge-unsigned.apk',p/'bridge-aligned.apk'])
run([bt/'apksigner','sign','--ks',s['store'],'--ks-key-alias',s['alias'],'--ks-pass','env:BRIDGE_STORE_PASSWORD','--key-pass','env:BRIDGE_KEY_PASSWORD','--out',p/'home-bridge.apk',p/'bridge-aligned.apk'])
run([bt/'apksigner','verify','--verbose',p/'home-bridge.apk'])
run([bt/'aapt','dump','badging',p/'home-bridge.apk'])
print('Bridge APK bytes:',(p/'home-bridge.apk').stat().st_size)
