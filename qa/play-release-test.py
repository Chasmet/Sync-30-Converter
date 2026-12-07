"""Capture the store UI from the release installed on a disposable emulator."""
from pathlib import Path
import sys
import subprocess
import re
import time
import xml.etree.ElementTree as ET

PACKAGE = 'com.sync30.converter'
OUT = Path('store-shots')
OUT.mkdir(exist_ok=True)

def adb(*args, binary=False, check=True):
    return subprocess.run(['adb', *args], capture_output=True, text=not binary,
                          timeout=30, check=check).stdout

def view():
    adb('shell', 'uiautomator', 'dump', '/data/local/tmp/store-ui.xml', check=False)
    xml = adb('shell', 'cat', '/data/local/tmp/store-ui.xml', check=False)
    try:
        return list(ET.fromstring(xml).iter('node'))
    except ET.ParseError:
        return []

def find(label, tries=5):
    for _ in range(tries):
        for node in view():
            if label in (node.get('text'), node.get('content-desc')):
                return node
        time.sleep(1)
    return None

def tap(label):
    node = find(label)
    if node is None:
        raise RuntimeError('Missing control: ' + label)
    x1,y1,x2,y2 = map(int, re.findall(r'\d+', node.get('bounds')))
    adb('shell','input','tap',str((x1+x2)//2),str((y1+y2)//2))
    time.sleep(.8)

def save(name, label):
    if find(label) is None:
        raise RuntimeError('Expected visible control: ' + label)
    data=adb('exec-out','screencap','-p',binary=True)
    assert data.startswith(b'\x89PNG') and len(data)>5000
    (OUT/(name+'.png')).write_bytes(data)

def back():
    adb('shell','input','keyevent','4')
    time.sleep(.7)

def launch():
    adb('shell','am','start','-W','-n',PACKAGE+'/com.sync30.converter.MainActivity')

try:
    adb('wait-for-device')
    page_size = adb('shell', 'getconf', 'PAGE_SIZE').strip()
    if page_size != '16384':
        raise RuntimeError('Expected 16 KiB guest, got ' + page_size)
    print('Device page size:', page_size)
    for _ in range(30):
        if 'mounted' in adb('shell','sm','list-volumes','all',check=False):
            break
        time.sleep(1)
    adb('shell','input','keyevent','KEYCODE_WAKEUP')
    adb('shell','wm','dismiss-keyguard',check=False)
    adb('shell','settings','put','system','screen_off_timeout','1800000')
    adb('shell','wm','size','1080x1920')
    adb('shell','wm','density','360')
    for prop in ['window_animation_scale','transition_animation_scale','animator_duration_scale']:
        adb('shell','settings','put','global',prop,'0')
    adb('install','-r',sys.argv[1])
    adb('shell','input','keyevent','KEYCODE_HOME')
    for attempt in range(4):
        launch()
        if find('Convertisseur classique',tries=2) is not None:break
        time.sleep(2)
    save('accueil','Convertisseur classique')
    tap('Convertisseur classique')
    save('convertisseur','Nouvelle conversion')
    back()
    tap('Redimensionner image')
    save('redimensionner','Largeur')
    tap('English')
    save('en-resize','Width')
    back()
    save('en-home','Classic converter')
    tap('Classic converter')
    save('en-converter','New conversion')
    tap('Settings')
    tap('Software licenses')
    if find('Sync 30 Converter · Licences / Licenses', tries=4) is None:
        markup = adb('shell','cat','/data/local/tmp/store-ui.xml',check=False)
        if 'Licenses' not in markup and 'Licences' not in markup:
            raise RuntimeError('Bundled notices not displayed')
    tap('OK')
    tap('Conversion diagnostic')
    for _ in range(180):
        logs=adb('logcat','-d','-s','Sync30QA:I','AndroidRuntime:E')
        if 'FINAL PASS=' in logs:
            print(logs[-2000:])
            assert 'FINAL PASS=72 FAIL=0' in logs
            (OUT/'qa.txt').write_text(logs)
            break
        time.sleep(2)
    else: raise RuntimeError('Missing final diagnostics')
finally:
    print(adb('shell','dumpsys','activity','activities',check=False)[-1600:])
    (OUT/'device.log').write_text(adb('logcat','-b','all','-d','-t','2000',check=False))
    (OUT/'last-ui.xml').write_text(adb('shell','cat','/data/local/tmp/store-ui.xml',check=False))
