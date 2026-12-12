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

def button(s,partial=False):
    n=find(s,partial)
    return lambda:tap_node(n)

def slider(text,fraction,source=.24):
    n=reveal(text,True)
    if n.get('class')!='android.widget.SeekBar':
        n=next(item for item in tree() if item.get('class')=='android.widget.SeekBar' and text in item.get('content-desc',''))
    l,t,r,b=bounds(n)
    y=(t+b)//2
    swipe(int(l+(r-l)*source),y,int(l+(r-l)*fraction),y,850)

def profiles():
    fresh()
    menu()
    tap('全局设置')
    shot('grip-profiles',lambda:(tap('控制手柄'),tap('单屏 · 横屏',True),tap('自由移动')))
    shot('grip-deadzone',lambda:slider('手柄中心死区，',.38,.1))
    shot('grip-speed',lambda:slider('手柄移动速度，',.73,.48))
    shot('grip-size',lambda:slider('手柄大小，',.76,.40))

def extra():
    fresh()
    def choose():
        l,t,r,b=bounds(find('拖出放大镜',True))
        x,y=(l+r)//2,(t+b)//2
        swipe(x,y,x,y,900)
        tap('顶部固定')
        wait_ready()
    shot('choose-top',choose)
    if not exists('固定放大区',True):
        fresh()
        fixed_lens()
    shot('close-lens',lambda:tap('关闭放大区'))
    fresh()
    shot('preset-gray',global_filters_scene)

def notes():
    fresh()
    annotation_scene()
    shot('share-note',lambda:(tap('分享'),time.sleep(1.7),back()))
    if not exists('编辑'):
        menu()
        tap('摘录')
    shot('delete-note',lambda:(tap('编辑'),tap('删除划线')))
    fresh()
    menu()
    tap('书签')
    tap('保存第 2 页')
    snap('saved')
    for n in tree():
        if '删' in n.get('content-desc','') or '删' in label(n):
            shot('delete-bookmark',lambda:tap_node(n))
            return


try:
    ready()
    {'profiles':profiles,'extra':extra,'notes':notes}[sys.argv[1]]()
    if failed:raise AssertionError(failed)
except BaseException:
    (out/'failure.txt').write_text(traceback.format_exc())
    snap('failure')
    raise
