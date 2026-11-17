from pathlib import Path
import subprocess, xml.etree.ElementTree as ET, re

HERE = Path(__file__).resolve().parent
ADB = ['adb', '-s', '192.168.2.120:5555']

def run(*args):
    return subprocess.check_output(ADB + list(args), timeout=30)

def snapshot(name):
    run('shell', 'uiautomator', 'dump', '/sdcard/wallpaper-check.xml')
    data = run('shell', 'cat', '/sdcard/wallpaper-check.xml')
    (HERE / (name + '.xml')).write_bytes(data)
    return ET.fromstring(data)

def node(root, id):
    return next(n for n in root.iter('node') if n.get('resource-id', '').endswith(':id/' + id))

def bounds(n):
    return list(map(int, re.findall(r'\d+', n.get('bounds'))))

def click(n):
    x1,y1,x2,y2 = bounds(n)
    run('shell','input','tap',str((x1+x2)//2),str((y1+y2)//2))

def editor(name):
    run('shell','input','keyevent','KEYCODE_HOME')
    root = snapshot(name+'-home')
    click(node(root, 'btnSettings'))
    for attempt in range(4):
        root = snapshot(name+'-settings-'+str(attempt))
        try:
            target = node(root, 'wallpaperChoice')
            x1,y1,x2,y2 = bounds(target)
            if y2-y1 >= 70 and y2 < 1050:
                click(target)
                return snapshot(name)
        except StopIteration:
            pass
        run('shell','input','swipe','1100','900','1100','450','300')
    raise RuntimeError('Wallpaper entry not found')

def screenshot(name):
    (HERE/(name+'.png')).write_bytes(run('exec-out','screencap','-p'))

def dim(root, value):
    bar = node(root, 'wpDim')
    click(bar)
    root = snapshot('dim-current')
    current = int(re.findall(r'\d+', node(root, 'wpDim').get('content-desc'))[0])
    # The native TV SeekBar uses five-percent D-pad steps.
    difference = value - current
    key = 'KEYCODE_DPAD_RIGHT' if difference > 0 else 'KEYCODE_DPAD_LEFT'
    for unused in range(abs(difference)//5): run('shell','input','keyevent',key)
    root = snapshot('dim-'+str(value))
    assert node(root, 'wpDim').get('content-desc').endswith(str(value)+'%')
    return root
