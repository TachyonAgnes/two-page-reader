from capture import *
from external_probe import launch

def ready():
    for item in ['candidate.apk','reading-fixture.apk']:
        print(adb('install','-r',item).decode(),flush=True)
    adb('shell','settings','put','secure','anr_show_background','0')
    adb('shell','settings','put','secure','immersive_mode_confirmations','confirmed')
    adb('shell','settings','put','system','show_touches','1')
    adb('shell','settings','put','system','font_scale','1.0')
    adb('shell','wm','size','1240x1124')
    adb('shell','wm','density','260')
    stop_emulator_home()

failed=[]
def shot(name,action,prepare=lambda:None):
    if not record(name,prepare,action):
        failed.append(name)

ready()
fresh()
menu()
tap('书签')
tap('保存第 2 页')
def remove():
    tap('移除书签')
    tap('第 2 页')
    find('还没有书签。先保存一页，之后可从这里返回。')
shot('bookmark-remove',remove)
fresh()
annotation_scene()
def share():
    tap('分享')
    time.sleep(6)
    snap('sheet')
    # The demo ends at the chooser, without selecting a destination.
shot('share-chooser',share)
if failed:
    raise AssertionError(failed)
