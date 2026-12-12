from capture import *
from external_probe import launch
from external_open import first_turn

# Run on a fresh Android 15 emulator with the public APK and an original five-page PDF.
def pos(s):
    left,top,right,bottom=bounds(find(s,True))
    return (left+right)//2,(top+bottom)//2

def mark(label):
    snap(label)
    nodes=tree()
    rects={key:bounds(n) for key in ['放大区域，按住','阅读圆柄','固定放大区，显示书页'] if (n:=matching(nodes,key,True)) is not None}
    print(label,rects,flush=True)
    with (out/'coordinates.txt').open('a') as f: print(label,rects,file=f)
    return rects.get('放大区域，按住')

def push(dx,dy,seconds):
    x,y=grip
    w,h=screen_size()
    x2,y2=max(3,min(w-3,x+dx)),max(3,min(h-3,y+dy))
    adb('shell','input','motionevent','DOWN',x,y)
    try:
        time.sleep(.13)
        adb('shell','input','motionevent','MOVE',x+(x2-x)//2,y+(y2-y)//2)
        adb('shell','input','motionevent','MOVE',x2,y2)
        time.sleep(seconds)
    finally:
        adb('shell','input','motionevent','UP',x2,y2)
    time.sleep(.6)

def flick(right):
    x,y=grip
    end=min(screen_size()[0]-4,x+98) if right else x-98
    swipe(x,y,end,y,570)

def shot(name,action):
    if not record(name,lambda:None,action,size='900x972'):
        raise AssertionError(name)

def prepare():
    for item in ['candidate.apk','reading-fixture.apk']:
        print(adb('install','-r',item).decode(),flush=True)
    adb('shell','settings','put','secure','anr_show_background','0')
    adb('shell','settings','put','secure','immersive_mode_confirmations','confirmed')
    adb('shell','settings','put','system','font_scale','1.0')
    adb('shell','settings','put','system','show_touches','1')
    adb('shell','wm','size','1200x1296')
    adb('shell','wm','density','260')
    stop_emulator_home()
    launch(0)
    time.sleep(3)
    wait_ready()
    if not exists('第 2–3 页。双击',True):
        first_turn()
    await_book_pages('2–3')
    snap('spread')

def dock(top):
    tap('拖出放大镜',True)
    time.sleep(1.1)
    tap('放大镜模式',True)
    tap('顶部固定' if top else '底部固定')
    time.sleep(1.4)
    wait_ready()

def setup_grip():
    global grip
    grip=pos('阅读圆柄')
    print('Grip:',grip,flush=True)
    if pos('放大区域，按住')[0]>600:
        flick(False)
    push(0,-64,7.5)
    await_marker_side(False)
    return mark('start')

def original():
    open_crop()
    tap('保留原页')
    tap('应用')
    wait_ready()
    close_menu()
    snap('paper')
    menu()
    tap('全局设置')
    tap('控制手柄')
    s=reveal('手柄大小，',True)
    l,t,r,b=bounds(s)
    swipe(int(l+(r-l)*.35),(t+b)//2,r-10,(t+b)//2,700)
    snap('large-grip')
    close_menu()
    wait_ready()
    dock(True)
    start=setup_grip()
    rects=[]
    def action():
        time.sleep(.5)
        push(0,46,9.5)
        rects.append(mark('left-bottom'))
        time.sleep(.3)
        push(99,0,.48)
        rects.append(mark('right-top'))
        time.sleep(.5)
        push(0,41,2.65)
    shot('reading-path-paper',action)
    mark('right-continued')
    low,right=rects
    assert low[1]-start[1]>500 and right[0]-low[0]>500 and abs(start[1]-right[1])<15,rects
    shot('back-to-left',lambda:push(-95,0,.38))
    mark('previous-end')
    shot('to-right-top',lambda:push(95,0,.38))
    push(0,64,8.5)
    mark('right-end')
    shot('next-spread',lambda:push(95,0,.38))
    await_book_pages('4–5')
    mark('next-start')
    shot('previous-spread',lambda:push(-95,0,.38))
    await_book_pages('2–3')
    mark('before')

try:
    prepare()
    original()
except BaseException:
    (out/'failure.txt').write_text(traceback.format_exc())
    snap('failure')
    raise
