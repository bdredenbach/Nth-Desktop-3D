"""Exercise only the visible controls in the release on an isolated CI emulator."""
import re, subprocess as sp, time
from pathlib import Path
from xml.etree import ElementTree as ET
out=Path('recording')
out.mkdir(exist_ok=True)
p='com.nth.desktop3d'
def adb(*args):
    return sp.check_output(['adb',*map(str,args)],timeout=30)
def sh(*args):
    return adb('shell',*args).decode().strip()
assert sh('getprop','ro.kernel.qemu')=='1'
assert sh('getprop','ro.build.version.sdk')=='37'
assert p not in sh('pm','list','packages',p)
assert 'Success' in adb('install','universal.apk').decode()
info=sh('dumpsys','package',p)
assert 'versionCode=10190' in info and 'versionName=1.0.0' in info and 'DEBUGGABLE' not in info
print('Fresh release 1.0.0 (10190) installed on Android 17')
sh('wm','dismiss-keyguard')
sh('wm','density','270')
sh('settings','put','system','show_touches','1')
sh('settings','put','system','screen_off_timeout',600000)
sh('cmd','window','user-rotation','lock',0)
w,h=map(int,re.findall(r'(\d+)x(\d+)',sh('wm','size'))[-1])
print(w,h)
def mark(s):
    line=f'{time.monotonic()-start:6.2f} {s}'
    print(line)
    with (out/'timeline.txt').open('a') as f: print(line,file=f)
def capture(name):
    mark(name)
    (out/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
def ui():
    sh('uiautomator','dump','/sdcard/current.xml')
    data=adb('exec-out','cat','/sdcard/current.xml')
    (out/'latest.xml').write_bytes(data)
    return [n.attrib for n in ET.fromstring(data).iter('node')]
def matches(node,prefix):
    return any(t.strip().lower().startswith(prefix.lower()) for t in [node['text'],node['content-desc']])
def find(label,scroll=False,tries=4):
    for i in range(tries):
        time.sleep(.46)
        try: ns=ui()
        except (sp.CalledProcessError,ET.ParseError): continue
        for n in ns:
            if matches(n,label) and n['enabled']=='true':
                l,t,r,b=map(int,re.findall(r'-?\d+',n['bounds']))
                if b-t>=12 and r>l: return ns,(l+r)//2,(t+b)//2
        print('Seeking',label,[n['text'][:42] for n in ns if n['text']][-18:])
        if scroll: swipe(.78,.57,540)
    raise RuntimeError('Missing '+label)
def press(label,scroll=False):
    ns,x,y=find(label,scroll,6 if scroll else 3)
    mark(f'Tap {label} ({x},{y})')
    sh('input','tap',x,y)
def swipe(a,b,d):
    sh('input','swipe',w//2,int(h*a),w//2,int(h*b),d)
    time.sleep(.6)
def back():
    sh('input','keyevent','BACK')
    time.sleep(.7)
def run():
    mark('Launch')
    print(sh('am','start','-W','-n',p+'/.MainActivity'))
    time.sleep(1.3)
    press('Next')
    press('Next')
    time.sleep(.7)
    capture('01-system-gesture-step')
    press('Enable system gesture access')
    ns,x,y=find('Not now')
    assert any(matches(n,'Agree & continue') for n in ns)
    assert any(matches(n,'Enable advanced gestures?') for n in ns)
    capture('02-disclosure')
    time.sleep(5)
    mark('Tap Not now')
    sh('input','tap',x,y)
    time.sleep(1)
    capture('03-declined')
    assert p not in sh('settings','get','secure','enabled_accessibility_services')
    press('Enable system gesture access')
    time.sleep(1.5)
    capture('04-prompt-again')
    press('Agree & continue')
    time.sleep(1)
    ns=ui()
    if not any(matches(n,'Use Nth gesture actions') for n in ns):
        press('Nth gesture actions')
    press('Use Nth gesture actions')
    time.sleep(1.8)
    capture('05-android-prompt')
    ns=ui()
    for i in range(4):
        allow=next((n for n in ns if n['text'].strip().lower()=='allow' and n['package']!='com.nth.desktop3d' and n['enabled']=='true'),None)
        if allow: break
        swipe(.72,.37,550)
        ns=ui()
    assert allow, 'Android Allow control not found'
    l,t,r,b=map(int,re.findall(r'\d+',allow['bounds']))
    mark('Tap Android Allow')
    sh('input','tap',(l+r)//2,(t+b)//2)
    time.sleep(1.6)
    assert p in sh('settings','get','secure','enabled_accessibility_services')
    capture('06-granted')
    for i in range(3):
        back()
        if any(matches(n,'Step 3 of 6') for n in ui()): break
    for i in range(3): press('Next')
    press('Finish')
    time.sleep(2)
    capture('07-home')
    mark('Open device controls')
    swipe(.44,.72,320)
    press('3D settings',True)
    press('Gestures',True)
    press('Swipe down',True)
    press('Expand notifications',True)
    time.sleep(.9)
    back()
    capture('08-assignment')
    back()
    back()
    time.sleep(1)
    capture('09-desktop')
    mark('Swipe down in center of desktop')
    swipe(.44,.72,320)
    time.sleep(2)
    capture('10-result')
    print([n['text'][:40] for n in ui() if n['text']][:20])
    time.sleep(1)
time.sleep(2)
start=time.monotonic()
record=sp.Popen(['adb','shell','screenrecord','--bit-rate','4000000','--time-limit','175','/sdcard/consent.mp4'])
time.sleep(1.5)
if record.poll() is not None:
    print(adb('emu','screenrecord','start','--time-limit','170',str((out/'consent.webm').resolve())))
try:
    run()
except Exception:
    capture('last-screen')
    raise
finally:
    if record.poll() is None:
        sh('killall','-2','screenrecord')
        record.wait(timeout=15)
    else:
        sp.run(['adb','emu','screenrecord','stop'])
    sp.run(['adb','pull','/sdcard/consent.mp4',str(out/'consent.mp4')])
    print([(a.name,a.stat().st_size) for a in out.iterdir()])
