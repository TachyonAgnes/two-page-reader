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

def open_text():
    menu()
    tap('全局设置')
    tap('文字文档')

def typography():
    launch(3)
    wait_ready()
    shot('text-preset',lambda:(open_text(),tap('应用静雅排版预设')))
    shot('text-size',lambda:slider('文字大小',.72))
    shot('line-spacing',lambda:slider('行间距',.86,.53))
    shot('text-font',lambda:tap_node(reveal('等宽')))
    shot('text-paper',lambda:tap_node(reveal('暖纸')))
    shot('text-ink',lambda:tap_node(reveal('棕色')))
    def custom():
        tap_node(reveal('自定义纸色与字色'))
        tap('纸张颜色，六位十六进制')
        adb('shell','input','keyevent','KEYCODE_MOVE_END')
        adb('shell','input','keyevent',*(['KEYCODE_DEL']*8))
        adb('shell','input','text','E3EFE6')
        back()
        tap('应用')
    shot('text-custom',custom)
    shot('text-reset',lambda:tap_node(reveal('恢复文字排版默认')))

def reading():
    fresh()
    shot('quick-menu',lambda:(center(),time.sleep(.55)))
    shot('layout-switch',lambda:(tap('双页阅读布局'),time.sleep(.8),tap('双页阅读布局'),time.sleep(.8)))
    shot('first-page',lambda:(tap('首页放在右侧'),time.sleep(.8),tap('首页放在右侧')))
    shot('volume-turn',lambda:(tap('全局设置'),tap('加键下一页')))
    def brightness():
        if exists('跟随系统亮度'):tap('跟随系统亮度')
        seek(0,.49)
    shot('brightness',brightness)
    shot('turn-sensitivity',lambda:slider('翻页灵敏度，',.84,.3))
    shot('turn-sound',lambda:tap_node(reveal('翻页音效')))
    shot('lens-haptics',lambda:tap_node(reveal('放大镜移动震动')))
    shot('haptic-frequency',lambda:slider('放大镜震动频率，',.61))
    shot('grip-profiles',lambda:(tap('控制手柄'),tap('单屏 · 横屏',True),tap('自由移动')))
    shot('grip-deadzone',lambda:slider('手柄中心死区，',.45,.1))
    shot('grip-speed',lambda:slider('手柄移动速度，',.77,.48))
    shot('grip-size',lambda:slider('手柄大小，',.69,.42))

def pdf():
    fresh()
    shot('pdf-menu',show_pdf)
    shot('crop-auto',lambda:(tap('裁边与页面比例'),tap('保留原页'),tap('自动裁边')))
    shot('crop-manual',lambda:(tap('手动裁边'),seek(0,.23)))
    shot('crop-mirror',lambda:(tap('奇偶页左右裁边镜像'),time.sleep(.6),tap('奇偶页左右裁边镜像')))
    shot('crop-original',lambda:(tap('保留原页'),tap('应用')))
    wait_ready()
    show_pdf()
    shot('split-margins',lambda:(tap('页眉与页脚'),tap('启用页眉页脚分离')))
    shot('header-size',lambda:slider('页眉高度，',.32,.15))
    shot('header-trim',lambda:slider('页眉顶部裁去，',.34,.06))
    shot('footer-size',lambda:slider('页脚高度，',.30,.14))
    shot('footer-trim',lambda:slider('页脚底部裁去，',.39,.1))
    tap('应用')
    wait_ready()
    show_pdf()
    shot('pdf-reset',lambda:(tap('清除本书 PDF 设置'),tap('应用')))

def filters():
    fresh()
    show_pdf()
    shot('filter-color',lambda:(tap('扫描滤镜'),tap('彩色增强'),seek(0,.64)))
    shot('filter-grayscale',lambda:(tap('灰度增强'),seek(0,.8)))
    def detail():
        tap('放大滤镜预览')
        tap('放大滤镜预览')
        l,t,r,b=bounds(find('PDF 滤镜细节预览',True))
        swipe((l+r)//2,(t+b)//2,(l+r)//2+125,(t+b)//2-62,1150)
        tap('滤镜预览放大 ',True)
    shot('filter-preview',detail)
    shot('filter-original',lambda:(tap('原图'),tap('应用')))
    fresh()
    menu()
    tap('全局设置')
    tap('PDF 文档')
    shot('preset-color',lambda:(tap('扫描滤镜预设'),seek(0,.58),tap('保存预设')))
    shot('preset-gray',lambda:(tap('扫描滤镜预设'),tap('灰度增强'),seek(0,.7),tap('保存预设')))

def notes():
    fresh()
    open_lens()
    def mark():
        tap('标记文字')
        for y in (310,280,340,230):
            swipe(35,y-22,500,y+22,600)
            time.sleep(.75)
            if exists('保存划线'):break
        find('保存划线')
    shot('select-quote',mark)
    shot('add-comment',lambda:(tap('写下批注（可留空）'),adb('shell','input','text','Read%sagain'),tap('保存')))
    shot('show-excerpts',lambda:tap('查看本书摘录'))
    shot('edit-note',lambda:(tap('编辑'),tap('Read again'),adb('shell','input','keyevent','KEYCODE_MOVE_END'),adb('shell','input','text','%stomorrow'),tap('保存')))
    if not exists('本书摘录'):tap('查看本书摘录')
    shot('search-notes',lambda:(tap('搜索原文或批注'),adb('shell','input','text','Read'),back()))
    shot('filter-notes',lambda:tap('只看有批注的划线'))
    shot('copy-note',lambda:tap('复制'))
    def export():
        tap('导出已选',True)
        for title in ('Save','SAVE','保存'):
            if exists(title):
                tap(title)
                time.sleep(1.5)
                return
        raise AssertionError('missing Android Save')
    shot('export-notes',export)
    if not exists('本书摘录'):tap('查看本书摘录')
    shot('share-note',lambda:(tap('分享'),time.sleep(1.4),back()))
    shot('delete-note',lambda:(tap('编辑'),tap('删除划线')))

def shelf():
    fresh()
    create_samples()
    menu()
    tap('书库')
    shot('add-file',lambda:pick_file('sample-reading.md'))
    tap('书库')
    shot('find-book',lambda:(tap('搜索书名'),adb('shell','input','text','sample'),back()))
    shot('sort-books',lambda:tap('按最近'))
    shot('set-status',lambda:(tap('更多操作',True),tap('阅读状态'),tap('想读')))
    shot('filter-status',lambda:(tap('全部'),tap('想读')))
    shot('filter-format',lambda:(tap('文档格式'),tap('MD')))
    shot('favorite',lambda:(tap('更多操作',True),tap('加入收藏')))
    shot('remove-entry',lambda:(tap('更多操作',True),tap('从书库移除'),tap('移除')))

try:
    ready()
    {'reading':reading,'type':typography,'pdf':pdf,'filters':filters,'shelf':shelf,'notes':notes}[sys.argv[1]]()
    if failed:raise AssertionError(failed)
except BaseException:
    (out/'failure.txt').write_text(traceback.format_exc())
    snap('failure')
    raise
