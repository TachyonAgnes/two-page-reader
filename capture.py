import subprocess,time,xml.etree.ElementTree as ET,re,pathlib,traceback,sys
out=pathlib.Path('results'); out.mkdir(exist_ok=True)
def adb(*args,timeout=30):
    return subprocess.check_output(['adb',*map(str,args)],timeout=timeout)
def tree():
    adb('shell','uiautomator','dump','/sdcard/window.xml',timeout=40)
    return list(ET.fromstring(adb('exec-out','cat','/sdcard/window.xml')).iter('node'))
def label(n): return (n.get('text') or '').lstrip('\ufffc\u2002')
def find(value,partial=False):
    nodes=tree()
    for n in nodes:
        fields=[label(n),n.get('content-desc','')]
        if any((value in s if partial else value==s) for s in fields): return n
    raise AssertionError('Missing '+value+'; available '+repr([(label(n),n.get('content-desc')) for n in nodes if label(n) or n.get('content-desc')]))
def tap(value,partial=False):
    n=find(value,partial); l,t,r,b=map(int,re.findall(r'-?\d+',n.get('bounds')))
    adb('shell','input','tap',(l+r)//2,(t+b)//2);time.sleep(.7)
def shot(name): (out/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
try:
    print(adb('install','-r','reader.apk').decode(),flush=True)
    adb('shell','settings','put','secure','immersive_mode_confirmations','confirmed')
    adb('shell','settings','put','system','font_scale','1.0')
    adb('shell','wm','size','1240x1124');adb('shell','wm','density','260')
    adb('shell','am','start','-n','io.github.tachyonagnes.foldreader.prototype/io.github.tachyonagnes.foldreader.MainActivity','--ez','open_demo','true')
    time.sleep(8)
    shot('initial')
    print('INITIAL',[(label(n),n.get('content-desc')) for n in tree() if label(n) or n.get('content-desc')],flush=True)
    adb('shell','input','tap','620','562');time.sleep(1)
    tap('全局设置'); tap('English');time.sleep(4); shot('english-reader')
    adb('shell','input','tap','620','562');time.sleep(1)
    print('ENGLISH',[(label(n),n.get('content-desc')) for n in tree() if label(n) or n.get('content-desc')],flush=True)
    tap('Global settings');find('Language',True);shot('english-settings')
    print('PASS bilingual switch in reader',flush=True)
except BaseException:
    shot('failure')
    (out/'failure.txt').write_text(traceback.format_exc(),encoding='utf8')
    traceback.print_exc();sys.exit(1)
