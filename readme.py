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

def route(top):
    shot('open-top' if top else 'open-bottom',lambda:dock(top))
    start=setup_grip()
    values=[]
    def action():
        push(0,43 if top else 50,11 if top else 9)
        values.append(mark('left-bottom'))
        time.sleep(.45)
        flick(True)
        values.append(mark('right-top'))
        time.sleep(.4)
        push(0,39,2.4)
    shot('reading-route',action)
    mark('right-text')
    low,right=values
    if not (low and right and low[1]>start[1]+270 and right[0]>low[0]+400 and abs(right[1]-start[1])<55):
        raise AssertionError((start,low,right))
    if top:
        shot('grip-left',lambda:flick(False))
        mark('return-to-left')
        shot('grip-right',lambda:flick(True))
        await_marker_side(True)
        push(0,56,10)
        mark('right-bottom')
        shot('grip-forward',lambda:flick(True))
        await_book_pages('4–5')
        mark('next-left')
        shot('grip-back',lambda:flick(False))
        await_book_pages('2–3')
        mark('previous-right')
    else:
        shot('grip-up',lambda:push(0,-47,3.8))
        mark('back-up')
        x,y=pos('放大镜模式')
        shot('dock-resize',lambda:swipe(x,y,x,y-143,1300))
        mark('taller')
        def switch():
            tap_xy(x,y-143)
            tap('顶部固定')
        shot('dock-switch',switch)
        mark('switch-end')

def extras():
    global grip
    def show_float():
        open_lens()
    shot('open-float',show_float)
    x,y=pos('浮动放大镜')
    shot('lens-move',lambda:swipe(x,y,x-155,y+130,1000))
    x,y=pos('拖动右下角')
    shot('lens-corner',lambda:swipe(x,y,min(1190,x+164),min(1290,y+147),1250))
    tap('放大镜模式',True)
    tap('顶部固定')
    wait_ready()
    setup_grip()
    x,y=pos('放大区域，按住')
    def target():
        adb('shell','input','motionevent','DOWN',x,y)
        time.sleep(.35)
        for i in range(1,17):
            adb('shell','input','motionevent','MOVE',x+36*i,y+19*i)
        adb('shell','input','motionevent','UP',x+576,y+304)
        time.sleep(1)
    shot('lens-target',target)
    mark('after-drag')
    def control_mode():
        menu()
        tap('放大镜操控，当前双页操控',True)
        close_menu()
    shot('grip-mode',control_mode)
    grip=pos('阅读圆柄')
    shot('grip-free',lambda:push(-48,-32,4))
    mark('free')
    def place():
        x,y=grip
        adb('shell','input','tap',x,y)
        adb('shell','input','swipe',x,y,x-324,y-110,1100)
        time.sleep(2)
    shot('grip-relocate',place)
    mark('new-grip')
    x,y=pos('关闭放大镜')
    shot('close-lens',lambda:tap_xy(x,y))

try:
    prepare()
    if sys.argv[1]=='extras':
        extras()
    else:
        route(sys.argv[1]=='top')
except BaseException:
    (out/'failure.txt').write_text(traceback.format_exc())
    snap('failure')
    raise
