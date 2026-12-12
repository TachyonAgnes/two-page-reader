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
    for item in ['candidate.apk','column-fixture.apk' if sys.argv[1]=='columns' else 'reading-fixture.apk']:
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
    if sys.argv[1]=='columns':return
    for _ in range(3):
        if exists('第 2–3 页。双击',True):break
        first_turn()
        time.sleep(1.25)
    if not exists('第 2–3 页。双击',True):
        menu()
        tap('跳页',True)
        tap('目标页码')
        adb('shell','input','text','2')
        tap('前往')
        time.sleep(6)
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

def paper():
    open_crop()
    tap('保留原页')
    tap('应用')
    wait_ready()
    close_menu()
    snap('uncropped')

def fold():
    paper()
    dock(True)
    setup_grip()
    def follow():
        flick(True)
        await_marker_side(True)
        snap('reading-three')
        resize_for_reading('720x1296','3')
        snap('folded-three')
    shot('fold-right-page',follow)
    def unfold():
        resize_for_reading('1200x1296','2–3')
        snap('reopen')
    shot('unfold',unfold)
    if exists('关闭放大区'):tap('关闭放大区')
    wait_ready()
    shot('paper-turn',lambda:swipe(1070,934,110,860,1960))
    await_book_pages('4–5')

def columns():
    global grip
    paper()
    paired_single_selection()
    grip=pos('阅读圆柄')
    if pos('放大区域，按住')[0]>600:flick(False)
    push(0,-67,8.5)
    l,t,r,b=mark('left-column')
    assert l<100 and r<710
    def across():
        tap('标记文字')
        time.sleep(.5)
        # Start in the left column, then continue well into the second column.
        swipe(round(l+.095*(r-l)),round(t+.69*(b-t)),round(r+.67*(r-l)),round(t+.97*(b-t)),1900)
        find('保存划线')
        snap('quote')
        tap('保存')
        time.sleep(1.2)
        snap('marked')
    shot('one-column',across)
    def locate():
        tap('查看本书摘录')
        find('本书摘录')
        node=find('定位到第 ',True)
        quote=node.get('content-desc','')
        (out/'quote.txt').write_text(quote)
        print('Saved excerpt',quote,flush=True)
        snap('excerpts')
        assert any(word in quote for word in ('渡口','婆婆','橘子','看书')) and not any(word in quote for word in ('我从右页','书里','有一条河','小姑')),quote
        tap_node(node)
        wait_ready()
    shot('return-to-quote',locate)

try:
    prepare()
    if sys.argv[1]=='columns':
        columns()
    else:
        fold()
except BaseException:
    (out/'failure.txt').write_text(traceback.format_exc())
    snap('failure')
    raise
