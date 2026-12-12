import subprocess,time,xml.etree.ElementTree as ET,re,pathlib,traceback,sys,zipfile,os
out=pathlib.Path('results'); out.mkdir(exist_ok=True)
pkg='io.github.tachyonagnes.foldreader.prototype'
activity=pkg+'/io.github.tachyonagnes.foldreader.MainActivity'
def adb(*args,timeout=35):
    return subprocess.check_output(['adb',*map(str,args)],timeout=timeout,stderr=subprocess.STDOUT)
def tree():
    for attempt in range(5):
        message=adb('shell','uiautomator','dump','/sdcard/window.xml',timeout=45)
        try:
            if b'dumped to' not in message.lower():
                raise ET.ParseError('No fresh UI dump')
            data=adb('exec-out','cat','/sdcard/window.xml')
            return list(ET.fromstring(data).iter('node'))
        except (ET.ParseError, subprocess.CalledProcessError):
            if attempt==4:
                raise AssertionError('UI hierarchy unavailable: '+message.decode(errors='replace'))
            time.sleep(1.5)
def label(n): return (n.get('text') or '').lstrip('\ufffc\u2002')
def matching(nodes,value,partial=False):
    for attr in ('text','content-desc'):
        for n in nodes:
            s=label(n) if attr=='text' else n.get(attr,'')
            if (value in s if partial else value==s):
                bounds=n.get('bounds','')
                nums=list(map(int,re.findall(r'-?\d+',bounds)))
                if len(nums)==4 and nums[2]>nums[0] and nums[3]>nums[1]: return n
    return None
def find(value,partial=False):
    nodes=tree(); found=matching(nodes,value,partial)
    if found is None:
        raise AssertionError('Missing '+value+'; available '+repr([(label(n),n.get('content-desc'),n.get('bounds')) for n in nodes if label(n) or n.get('content-desc')]))
    return found
def tap_node(n):
    l,t,r,b=map(int,re.findall(r'-?\d+',n.get('bounds')))
    adb('shell','input','tap',(l+r)//2,(t+b)//2);time.sleep(.65)
def tap(value,partial=False): tap_node(find(value,partial))
def exists(value,partial=False): return matching(tree(),value,partial) is not None
def swipe(x1,y1,x2,y2,ms=650): adb('shell','input','swipe',x1,y1,x2,y2,ms);time.sleep(.8)
def screen_size():
    return tuple(map(int,re.findall(r'(\d+)x(\d+)',adb('shell','wm','size').decode())[-1]))
def center():
    w,h=screen_size()
    adb('shell','input','tap',w//2,h//2);time.sleep(.7)
def reveal(value,partial=False,taller=True):
    for _ in range(7):
        nodes=tree(); target=matching(nodes,value,partial)
        if target is not None and target.get('enabled')=='true': return target
        scrolls=[n for n in nodes if n.get('scrollable')=='true' and n.get('class') in ('android.widget.ScrollView','android.widget.ListView')]
        if not scrolls: break
        l,t,r,b=bounds(scrolls[-1]); x=r-20
        y0=t+(b-t)*4//5; y1=t+(b-t)//4
        if not taller: y0,y1=y1,y0
        swipe(x,y0,x,y1,420)
    return find(value,partial)
def bounds(node): return tuple(map(int,re.findall(r'-?\d+',node.get('bounds',''))))
def tap_xy(x,y):
    adb('shell','input','tap',x,y);time.sleep(.45)
def toggle_field(value,pattern):
    n=reveal(value,True)
    l,t,r,b=bounds(n)
    tap_xy(r-10,(t+b)//2)
    find(pattern,True)

def back(): adb('shell','input','keyevent','BACK');time.sleep(.6)
def stop_emulator_home():
    resolved=adb('shell','cmd','package','resolve-activity','--brief','-a','android.intent.action.MAIN','-c','android.intent.category.HOME').decode(errors='replace')
    package=resolved.strip().splitlines()[-1].split('/')[0] if resolved.strip() else ''
    for home in {'com.google.android.apps.nexuslauncher','com.android.launcher3',package}:
        if home in ('com.google.android.apps.nexuslauncher','com.android.launcher3'):
            adb('shell','am','force-stop',home)
def wait_ready():
    for attempt in range(20):
        if attempt in (4,10):
            # Recover emulator-only home ANRs whose dialog is absent from a stale UI dump.
            stop_emulator_home()
        nodes=tree()
        # A cold CI emulator can show a launcher ANR on top of a healthy reader.
        if matching(nodes, "Pixel Launcher isn't responding"):
            close_launcher=matching(nodes, 'Close app')
            if close_launcher is not None:
                tap_node(close_launcher)
                continue
        loading=any('正在准备书页' in label(n) or '正在打开书籍' in label(n) for n in nodes)
        book=matching(nodes,'双击显示或收起工具栏',True)
        if not loading and book is not None: return
        time.sleep(1)
    raise AssertionError('Reader did not finish loading')
def fresh(size='1240x1124'):
    adb('shell','am','force-stop',pkg)
    adb('shell','wm','size',size)
    adb('shell','wm','density','260')
    adb('shell','pm','clear',pkg)
    adb('shell','am','start','-W','-n',activity,'--ez','open_demo','true')
    stop_emulator_home()
    time.sleep(3);wait_ready()
def menu():
    if not exists('书签'): center()
    find('书签')
def close_menu():
    if exists('收起阅读工具'): tap('收起阅读工具')
def show_pdf():
    menu();tap('PDF 设置');find('裁边与页面比例')
def open_lens():
    tap('拖出放大镜',True);time.sleep(1)
    if not exists('浮动放大镜',True):
        tap('放大镜模式',True);tap('悬浮');time.sleep(.7)
def fixed_lens():
    open_lens();tap('放大镜模式',True);tap('底部固定');time.sleep(.7)
def seek(index=0,fraction=.7):
    items=[n for n in tree() if n.get('class')=='android.widget.SeekBar' and n.get('enabled')=='true']
    if len(items)<=index: raise AssertionError('Missing slider '+str(index))
    l,t,r,b=map(int,re.findall(r'-?\d+',items[index].get('bounds')))
    y=(t+b)//2;swipe(int(l+(r-l)*.35),y,int(l+(r-l)*fraction),y,600)
def record(name,prepare,action,size='620x562'):
    print('START',name,flush=True)
    proc=None;ok=False
    try:
        prepare()
        remote='/sdcard/'+name+'.mp4'
        proc=subprocess.Popen(['adb','shell','screenrecord','--size',size,'--bit-rate','1800000','--time-limit','180',remote],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
        time.sleep(1)
        action();time.sleep(1.2);ok=True
    except BaseException:
        (out/(name+'-failure.txt')).write_text(traceback.format_exc(),encoding='utf8')
        try:(out/(name+'-failure.png')).write_bytes(adb('exec-out','screencap','-p'))
        except Exception:pass
        traceback.print_exc()
    finally:
        if proc:
            subprocess.run(['adb','shell','killall','-2','screenrecord'],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
            try:proc.wait(timeout=20)
            except subprocess.TimeoutExpired:proc.kill()
            local=out/(name+'.mp4')
            subprocess.run(['adb','pull',remote,str(local)],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
            if not ok or not local.exists() or local.stat().st_size <= 5000:
                local.unlink(missing_ok=True)
                ok=False
            subprocess.run(['adb','shell','rm','-f',remote],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
    print(('PASS ' if ok else 'FAIL ')+name,flush=True)
    return ok

def language_scene():
    menu();tap('全局设置');tap('English');time.sleep(4)
    center();tap('Global settings');find('Language',True)
    tap('中文');time.sleep(4);wait_ready();menu();find('全局设置')
def turn_scene():
    swipe(1110,590,260,590,1100);time.sleep(1.2)
    swipe(180,590,980,590,1100);time.sleep(1.2)
def layout_scene():
    menu();tap('双页阅读布局');time.sleep(1.5)
    tap('双页阅读布局');time.sleep(1.5)
    tap('首页放在右侧');time.sleep(.8);tap('首页放在右侧')
def orientation_scene():
    menu();tap('屏幕方向');tap('横屏');time.sleep(1.5)
    tap('屏幕方向');tap('跟随系统')
def jump_scene():
    menu();seek(0,.78);time.sleep(1.5)
    if exists('回到第 ',True):tap('回到第 ',True);time.sleep(1)
    menu()
    item=next(n for n in tree() if label(n).startswith('跳页'))
    tap_node(item);tap('百分比');tap('目标百分比')
    adb('shell','input','text','75');tap('前往');time.sleep(1.5)
def bookmarks_scene():
    menu();tap('书签')
    add=next((n for n in tree() if label(n).startswith('保存第 ')),None)
    if add is None: raise AssertionError('Missing save bookmark')
    number=re.search(r'第 (\d+) 页',label(add)).group(1)
    tap_node(add);find('回到第 '+number+' 页');tap('关闭');close_menu()
    swipe(1100,590,260,590,900);time.sleep(1.2)
    menu();tap('书签');tap('回到第 '+number+' 页');time.sleep(1.2)
def floating_scene():
    open_lens()
    lens=find('浮动放大镜',True);l,t,r,b=map(int,re.findall(r'-?\d+',lens.get('bounds')))
    swipe((l+r)//2,(t+b)//2,(l+r)//2+90,(t+b)//2-90,900)
    tap('放大镜模式',True);tap('悬浮')
    corner=find('拖动右下角',True);l,t,r,b=map(int,re.findall(r'-?\d+',corner.get('bounds')))
    swipe((l+r)//2,(t+b)//2,(l+r)//2+60,(t+b)//2+35,700)
def fixed_scene():
    fixed_lens()
    handle=find('放大镜模式',True);l,t,r,b=map(int,re.findall(r'-?\d+',handle.get('bounds')))
    swipe((l+r)//2,(t+b)//2,(l+r)//2,(t+b)//2-100,700)
    tap('放大镜模式',True);tap('顶部固定');time.sleep(1)
def controller_scene():
    fixed_lens()
    controller=find('阅读圆柄',True);l,t,r,b=map(int,re.findall(r'-?\d+',controller.get('bounds')))
    x=(l+r)//2;y=(t+b)//2
    swipe(x,y,x,y-75,1400);swipe(x,y,x-90,y,650);swipe(x,y,x+90,y,650)
def controller_settings_scene():
    menu();tap('全局设置');tap('控制手柄')
    tap('单屏 · 横屏',True);tap('自由移动')
    seek(0,.55)
def comfort_scene():
    menu();tap('全局设置')
    tap('加键下一页')
    if exists('跟随系统亮度'):tap('跟随系统亮度')
    seek(0,.35)
    swipe(1020,900,1020,400,650)
    if exists('翻页音效'):tap('翻页音效')
def open_crop():
    show_pdf()
    for _ in range(8):
        nodes=tree()
        if matching(nodes,'手动裁边') is not None: return
        trigger=matching(nodes,'裁边与页面比例')
        if trigger is not None:tap_node(trigger)
        time.sleep(.65)
    find('手动裁边')
def crop_scene():
    open_crop(); tap('保留原页'); tap('自动裁边'); tap('手动裁边')
    tap('奇偶页左右裁边镜像');tap('奇偶页左右裁边镜像')
    find('偶数页（镜像）',True);seek(0,.22)
    tap('应用');wait_ready()
def crop_ratio_scene():
    open_crop()
    tap_node(reveal('跟随屏幕比例'))
    n=reveal('自定义 · 宽')
    for e in tree():
        if e.get('class')=='android.widget.EditText' and e.get('content-desc')=='自定义 · 宽':
            n=e
            break
    tap_node(n)
    adb('shell','input','keyevent','KEYCODE_MOVE_END')
    for _ in range(9): adb('shell','input','keyevent','KEYCODE_DEL')
    adb('shell','input','text','0.7')
    back();tap('应用');wait_ready()
def scrub_return_scene():
    menu()
    slider=find('拖动选择页码',True)
    l,t,r,b=bounds(slider); y=(t+b)//2
    start=round(l+(r-l)*.16); target=round(l+(r-l)*.83)
    # Keep the target held long enough for the Android PDF preview to render.
    adb('shell',f'input motionevent DOWN {start} {y}; input motionevent MOVE {target} {y}; sleep 2; input motionevent UP {target} {y}')
    nodes=tree()
    button=matching(nodes,'回到本次连续跳转前的第 2 页')
    if button is None:button=matching(nodes,'回到第 2 页')
    if button is None:raise AssertionError('Return to page 2 missing after scrub')
    tap_node(button);wait_ready();find('第 2–3 页。双击',True)
def scan_scene():
    show_pdf();tap('扫描内容比例修正');seek(0,.28);tap('应用');time.sleep(1)
def header_scene():
    show_pdf();tap('页眉与页脚');tap('启用页眉页脚分离');seek(0,.3);tap('应用');time.sleep(1)
def filter_scene():
    show_pdf();tap('扫描滤镜');tap('彩色增强');seek(0,.65);tap('灰度增强');time.sleep(1)
    tap('应用');time.sleep(1)
def annotation_scene():
    open_lens();tap('标记文字')
    for y in (310,280,340,230):
        swipe(35,y-22,500,y+22,600);time.sleep(1)
        if exists('保存划线'):break
    find('保存划线');tap('写下批注（可留空）');adb('shell','input','text','interesting');tap('保存')
    tap('查看本书摘录');find('本书摘录');tap('搜索原文或批注')
    adb('shell','input','text','interesting');back();find('interesting');time.sleep(.7)
def global_filters_scene():
    menu();tap('全局设置');tap('PDF 文档');tap('扫描滤镜预设');tap('灰度增强');seek(0,.65);tap('保存预设')

def pinch_scene():
    open_lens()
    adb('push','pinch.jar','/data/local/tmp/foldreader-pinch-tests.jar')
    result=adb('shell','uiautomator','runtest','/system/framework/android.test.base.jar','/system/framework/android.test.runner.jar','foldreader-pinch-tests.jar','-c','io.github.tachyonagnes.foldreader.test.ReaderPinchCapture',timeout=120).decode(errors='replace')
    print(result,flush=True)
    if 'OK (1 test)' not in result: raise AssertionError('Pinch test did not pass')
def create_samples():
    p=pathlib.Path('sample-reading.md')
    p.write_text('# A quiet morning\n\nA reader turns a page.\n\n- First idea\n- Second idea\n\n    print("hello")\n',encoding='utf8')
    q=pathlib.Path('sample-book.epub')
    with zipfile.ZipFile(q,'w') as z:
        z.writestr('mimetype','application/epub+zip',compress_type=zipfile.ZIP_STORED)
        z.writestr('META-INF/container.xml','<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>')
        z.writestr('OEBPS/content.opf','<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">sample</dc:identifier><dc:title>Sample Book</dc:title><dc:language>en</dc:language></metadata><manifest><item id="chapter" href="chapter.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="chapter"/></spine></package>')
        z.writestr('OEBPS/chapter.xhtml','<html xmlns="http://www.w3.org/1999/xhtml"><body><h1>Sample Book</h1><p>A short chapter for trying the text reader.</p><p>Reading should feel quiet and comfortable.</p></body></html>')
    t=pathlib.Path('sample-text.txt')
    t.write_text('The Two-Page Reader — sample notes\n\n'+'Read a little every day. Turn the next page to continue.\n'*240,encoding='utf8')
    adb("shell", "mkdir -p '/sdcard/Documents/Reader samples'")
    other=pathlib.Path('unsupported-sample.bin')
    other.write_bytes(bytes([0,1,2,3])*8)
    for path in (p,q,t,other):
        adb('push',path,'/sdcard/Download/'+path.name)
        adb('push',path,'/sdcard/Documents/Reader samples/'+path.name)
        adb('shell','am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/Download/'+path.name)
def system_import(name):
    menu();tap('书库');pick_file(name)
def pick_file(name):
    tap('添加');tap('选择书籍文件');time.sleep(2)
    nodes=tree()
    for desc in ('Show roots','Show navigation drawer','Browse files in other apps'):
        n=matching(nodes,desc,True)
        if n is not None:tap_node(n);break
    if exists('Downloads'):tap('Downloads')
    elif exists('下载'):tap('下载')
    time.sleep(1);tap(name,True);time.sleep(4)
def library_scene():
    system_import('sample-reading.md')
    tap('书库');tap('文档格式');tap('MD');time.sleep(1)
    more=find('更多操作',True);tap_node(more);tap('加入收藏')
def markdown_scene():
    system_import('sample-reading.md');tap('sample-reading.md',True);time.sleep(2)
    menu();tap('全局设置');tap('文字文档');time.sleep(1)
    tap('应用静雅排版预设');time.sleep(1);seek(0,.7)
def epub_scene():
    system_import('sample-book.epub');tap('sample-book.epub',True);time.sleep(2)
    swipe(1100,590,260,590,1000);time.sleep(1);menu();tap('全局设置');tap('文字文档')
def exact_jump_scene():
    menu();tap('跳页',True);tap('目标页码')
    adb('shell','input','text','6');tap('前往')
    find('第 6–7 页',True)
def single_turn_scene():
    menu();tap('双页阅读布局');close_menu();wait_ready()
    swipe(1100,580,300,600,890);time.sleep(2)
    find('第 3 页',True)
def extra_comfort_scene():
    menu();tap('全局设置')
    tap_node(reveal('提高翻页灵敏度'));tap_node(reveal('翻页音效'))
    tap_node(reveal('放大镜移动震动'))
    tap_node(reveal('提高放大镜震动频率',True))
def side_dock_scene():
    adb('shell','wm','size','1540x820');adb('shell','wm','density','240');wait_ready()
    menu()
    if find('双页阅读布局').get('checked')=='false':tap('双页阅读布局')
    close_menu();wait_ready()
    fixed_lens()
    handle=find('放大镜模式',True);l,t,r,b=bounds(handle);x=(l+r)//2;y=(t+b)//2
    swipe(x,y,x+120,y,730)
    find('固定放大区',True)
def book_actions_scene():
    system_import('sample-reading.md')
    tap('书库');tap('搜索书名')
    adb('shell','input','text','sample');back();tap('按最近')
    tap_node(find('更多操作',True));tap('阅读状态');tap('想读')
    tap('全部');tap('想读')
    tap_node(find('更多操作',True));tap('从书库移除');tap('取消')
def notes_export_scene():
    annotation_scene()
    tap('编辑');find('编辑笔记');tap('保存')
    if not exists('本书摘录'):tap('查看本书摘录')
    tap('只看有批注的划线')
    tap('复制')
    tap('导出已选',True)
    for title in ('Save','SAVE','保存'):
        if exists(title):tap(title);break
    else:raise AssertionError('Save button not visible')
    time.sleep(2)
def extra_reader_scene():
    system_import('sample-text.txt')
    tap('sample-text.txt',True);time.sleep(3);wait_ready()
    swipe(1090,570,260,570,1000);time.sleep(2);wait_ready()
    menu();tap('书库');tap('最近');tap('sample-text.txt',True);wait_ready()
    menu();tap('全局设置');tap('文字文档')
    tap_node(reveal('暖纸'));tap_node(reveal('自定义纸色与字色'))
    tap('取消')
def folder_scene():
    menu();tap('书库');pick_folder()
    for _ in range(8):
        if exists('Reader samples',True):break
        time.sleep(.7)
    tap('Reader samples',True)
    find('sample-book.epub',True)
def pick_folder():
    tap('添加');tap('添加书籍文件夹')
    time.sleep(2)
    nodes=tree()
    for desc in ('Show roots','Show navigation drawer'):
        n=matching(nodes,desc,True)
        if n is not None:tap_node(n);break
    nodes=tree()
    names=[label(n) for n in nodes]
    for name in ('Pixel 2','sdk_gphone64_x86_64','Internal storage','内部存储设备'):
        if name in names:
            tap(name);break
    if exists('Documents'):tap('Documents')
    tap('Reader samples');tap('USE THIS FOLDER')
    for _ in range(6):
        nodes=tree()
        allow=next((n for n in nodes if label(n).casefold()=='allow'),None)
        if allow is not None:
            tap_node(allow);break
        time.sleep(.5)
    else:
        raise AssertionError('Folder permission dialog not seen')
def shelf_language_scene():
    menu();tap('书库');tap('English')
    find('Library');tap('Add');find('Choose book files');back()
    tap('中文');find('书库')
def recent_switch_scene():
    system_import('sample-text.txt')
    tap('sample-text.txt',True);wait_ready()
    system_import('sample-reading.md')
    tap('sample-reading.md',True);wait_ready()
    menu();tap('换书');tap('sample-text.txt',True);wait_ready()
    find('sample-text.txt',True)
def grip_tuning_scene():
    fixed_lens()
    menu();tap('全局设置');tap('控制手柄')
    for option in ('提高手柄移动速度','提高手柄大小','调整手柄位置'):
        tap_node(reveal(option,True))
    n=next(n for n in tree() if n.get('content-desc','').startswith('阅读圆柄'))
    l,t,r,b=bounds(n);x=(l+r)//2;y=(t+b)//2
    swipe(x,y,x-150,y-140,750)
    find('固定放大区',True)
def upgrade_smoke():
    fresh()
    find('第 2–3 页。双击',True)
    def snap(name):
        time.sleep(1)
        (out/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
    snap('texture-baseline')
    menu();tap('书签');tap('保存第 3 页');tap('关闭');close_menu()
    adb('logcat','-c')
    adb('install','-r','candidate.apk')
    adb('shell','am','start','-n',activity,'--ez','open_demo','true')
    time.sleep(3);wait_ready()
    find('第 2–3 页。双击',True)
    swipe(1110,590,260,590,1000);wait_ready()
    find('第 4–5 页。双击',True)
    snap('texture-forward')
    swipe(180,590,980,590,950);wait_ready()
    find('第 2–3 页。双击',True)
    snap('texture-back')
    show_pdf();tap('扫描滤镜');tap('灰度增强');tap('应用');wait_ready()
    close_menu();snap('texture-filter')
    adb('shell','input','keyevent','HOME');time.sleep(2)
    adb('shell','am','start','-n',activity,'--ez','open_demo','true')
    time.sleep(2);wait_ready();snap('texture-resume')
    adb('shell','wm','size','780x1460');wait_ready()
    find('第 2 页。双击',True)
    adb('shell','wm','size','1240x1124');wait_ready()
    find('第 2–3 页。双击',True)
    menu();tap('书签');tap('回到第 3 页');wait_ready()
    find('第 2–3 页。双击',True)
    open_lens()
    find('浮动放大镜',True)
    if b'Paper curl unavailable' in adb('logcat','-d','-s','FoldReader:E'):
        raise AssertionError('Paper curl switched to canvas fallback')
    (out/'reuse-smoke.png').write_bytes(adb('exec-out','screencap','-p'))
    (out/'reuse-smoke.txt').write_text('PASS in-place upgrade, forward/back with GPU curl, scan filter, graphics context recreation on resume, size changes, bookmark, and magnifier',encoding='utf8')
    print('PASS reused reader flow',flush=True)
def shelf_with_filters():
    menu();tap('书库');tap('文档格式');tap('PDF')
    tap('搜索书名');adb('shell','input','text','another-title');back()
    find('没有找到符合条件的书。')
def snap(name):
    (out/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
def import_check():
    create_samples()
    fresh();shelf_with_filters()
    pick_file('sample-book.epub')
    find('已添加 1 本')
    find('格式 · PDF')
    find('没有找到符合条件的书。')
    if exists('sample-book.epub',True) or exists('打开'):
        raise AssertionError('The baseline unexpectedly offers access to the imported EPUB')
    snap('import-baseline')
    adb('install','-r','candidate.apk')
    adb('shell','am','start','-n',activity,'--ez','open_demo','true')
    time.sleep(3);wait_ready()
    def open_filtered():
        shelf_with_filters()
        pick_file('sample-book.epub')
        find('已添加 1 本')
        find('格式 · PDF')
        find('没有找到符合条件的书。')
        snap('import-action')
        tap('打开');wait_ready()
        find('sample-book.epub，第',True)
        snap('import-reader')
    if not record('import-open',lambda:None,open_filtered):
        raise AssertionError('Single EPUB import route failed')
    menu();tap('书库')
    find('格式 · PDF')
    pick_file('unsupported-sample.bin')
    find('本未能添加',True)
    if exists('打开') or exists('查看书籍'):
        raise AssertionError('A failed import left an action for a previous import')
    adb('shell','wm','size','780x1460')
    adb('shell','wm','density','260')
    adb('shell','am','start','-n',activity,'--ez','open_demo','true')
    time.sleep(2);wait_ready()
    folder_scene()
    tap('查看书籍');find('本次添加')
    find('sample-reading.md');find('sample-book.epub');find('sample-text.txt')
    if exists('unsupported-sample.bin'):
        raise AssertionError('Folder result lists an unsupported file')
    snap('import-folder-results')
    tap('sample-reading.md');wait_ready();find('sample-reading.md，第',True)
    (out/'import-check.txt').write_text('PASS baseline EPUB hidden by search and format, in-place upgrade, direct open through both filters, failed import clears action, compact folder multi-result opens Markdown',encoding='utf-8')
    print('PASS import flow',flush=True)

def import_folder_check():
    create_samples()
    fresh('780x1460')
    menu();tap('书库')
    tap('搜索书名');adb('shell','input','text','another-title');back()
    pick_folder()
    find('已添加 3 本',True)
    find('没有找到符合条件的书。')
    tap('查看书籍');find('本次添加')
    find('sample-reading.md');find('sample-book.epub');find('sample-text.txt')
    if exists('unsupported-sample.bin'):
        raise AssertionError('Folder result lists an unsupported file')
    snap('import-folder-results')
    tap('sample-reading.md');wait_ready();find('sample-reading.md，第',True)
    snap('import-folder-reader')
    (out/'import-folder-check.txt').write_text('PASS compact folder import, existing search, successful books only, and Markdown opening',encoding='utf-8')
    print('PASS compact folder results',flush=True)


def two_column_sample():
    commands=['0.96 0.95 0.92 rg 0 0 420 594 re f']
    for y in range(25,575,23):
        for x in (30,86,142):
            commands.append(f'0.11 0.23 0.34 rg BT /F1 13 Tf 1 0 0 1 {x} {y} Tm (LEFT) Tj ET')
        for x in (233,289,345):
            commands.append(f'0.29 0.19 0.35 rg BT /F1 13 Tf 1 0 0 1 {x} {y} Tm (RIGHT) Tj ET')
    stream='\n'.join(commands).encode('ascii')
    objects=[
        b'<< /Type /Catalog /Pages 2 0 R >>',
        b'<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
        b'<< /Type /Page /Parent 2 0 R /MediaBox [0 0 420 594] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>',
        b'<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>',
        b'<< /Length '+str(len(stream)).encode()+b' >>\nstream\n'+stream+b'\nendstream',
    ]
    pdf=bytearray(b'%PDF-1.4\n')
    offsets=[0]
    for number, body in enumerate(objects,1):
        offsets.append(len(pdf))
        pdf+=str(number).encode()+b' 0 obj\n'+body+b'\nendobj\n'
    crossref=len(pdf)
    pdf+=b'xref\n0 6\n0000000000 65535 f \n'
    for offset in offsets[1:]: pdf+=f'{offset:010d} 00000 n \n'.encode()
    pdf+=f'trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n{crossref}\n%%EOF\n'.encode()
    sample=pathlib.Path('two-columns.pdf')
    sample.write_bytes(pdf)
    adb('push',sample,'/sdcard/Download/'+sample.name)
    adb('shell','am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/Download/'+sample.name)

def paired_single_selection():
    menu()
    if find('双页阅读布局').get('checked')=='true':
        tap('双页阅读布局')
        time.sleep(1)
    if find('双页放大操控').get('checked')=='false':
        tap('双页放大操控')
    close_menu();wait_ready()
    tap('拖出放大镜',True);time.sleep(1)
    if not exists('固定放大区',True):
        tap('放大镜模式',True);tap('底部固定');time.sleep(1)
    wait_ready()
    find('固定放大区',True)
    l,t,r,b=bounds(find('放大区域，按住',True))
    center_x=screen_size()[0]/2
    if r-l<70 or b-t<40:
        raise AssertionError(f'Unexpected target bounds {(l,t,r,b)}')
    selected='LEFT' if (l+r)/2<center_x else 'RIGHT'
    other='RIGHT' if selected=='LEFT' else 'LEFT'
    return l,t,r,b,selected,other

def cross_marker(marker):
    l,t,r,b,which,other=marker
    center_x=screen_size()[0]/2
    sign=-1 if which=='LEFT' else 1
    begin=round((l+r)/2+sign*(r-l)*.15)
    end=round(center_x-sign*(r-l)*.76)
    swipe(begin,round(t+(b-t)*.25),end,round(t+(b-t)*.82),850)
    find("保存划线")

def column_check():
    two_column_sample()
    adb('shell','am','force-stop',pkg)
    adb('shell','pm','clear',pkg)
    adb('shell','am','start','-W','-a','android.intent.action.MAIN','-c','android.intent.category.LAUNCHER','-n',activity)
    stop_emulator_home()
    for _ in range(4):
        if exists('添加'):break
        stop_emulator_home()
        time.sleep(1)
    tap('添加');tap('选择书籍文件')
    time.sleep(2)
    for _ in range(8):
        nodes=tree()
        drawer=matching(nodes,'Open from')
        sample=matching(nodes,'two-columns.pdf',True)
        folder=matching(nodes,'Download')
        if drawer is not None:
            volume=next((n for label in ('sdk_gphone64_x86_64','Pixel 2','Internal storage') if (n:=matching(nodes,label)) is not None),None)
            if volume is None: raise AssertionError('Internal storage is missing from the system picker')
            tap_node(volume)
        elif sample is not None:
            tap_node(sample)
            break
        elif folder is not None:
            tap_node(folder)
        else:
            tap_node(find('Show roots'))
    else: raise AssertionError('Could not open the test PDF in the system picker')
    time.sleep(2)
    tap('two-columns.pdf',True);wait_ready()
    print('Opened the two-column PDF',flush=True)
    marker=paired_single_selection()
    print('Fixed magnifier source:',repr(marker),flush=True)
    l,t,r,b,selected,other=marker
    def saved_quotes():
        nodes=tree()
        return [n.get('content-desc','') for n in nodes if n.get('content-desc','').startswith('定位到第 ')]
    def save_selection():
        tap('标记文字');time.sleep(2)
        snap('column-before')
        cross_marker(marker)
        snap('column-quote')
        tap('写下批注（可留空）');adb('shell','input','text','Column-check');tap('保存')
        time.sleep(2);snap('column-saved')
        tap('查看本书摘录');find('本书摘录');find('Column-check')
        stored='\n'.join(saved_quotes())
        (out/'column-updated.txt').write_text(repr(marker)+'\n'+stored,encoding='utf-8')
        snap('column-excerpts')
        if other in stored or (selected+' '+selected) not in stored or (selected+selected) in stored:
            raise AssertionError('Expected separated words from the selected column: '+repr(stored))
    if not record('column-scope',lambda:None,save_selection):
        raise AssertionError('Saving the clipped excerpt failed')
    tap('关闭')
    find('完成文字标记')
    # A separate stroke started on the other side of the book remains unrestricted by the target.
    half=(r-l)
    center_x=screen_size()[0]/2
    sign=-1 if selected=='LEFT' else 1
    swipe(round(center_x-sign*.19*half),round(t+(b-t)*.25),
          round(center_x-sign*.80*half),round(t+(b-t)*.82),830)
    find('保存划线')
    snap('column-outside-quote')
    tap('保存');tap('查看本书摘录');find('本书摘录')
    quotes=saved_quotes()
    (out/'column-outside.txt').write_text('\n\n'.join(quotes),encoding='utf-8')
    if len(quotes)!=2 or not any((other+' '+other) in q and selected not in q for q in quotes):
        raise AssertionError('Direct book selection did not save the other column: '+repr(quotes))
    (out/'column-check.txt').write_text('PASS saved word spacing, frame clipping, and direct book selection',encoding='utf-8')
    print('PASS scoped column annotation',flush=True)

def await_book_pages(pages):
    label=f'第 {pages} 页。双击'
    for _ in range(8):
        nodes=tree()
        loading=any('正在准备书页' in node.get('text','') or '正在打开书籍' in node.get('text','') for node in nodes)
        if not loading and matching(nodes,label,True):
            return
        time.sleep(.7)
    find(label,True)
    wait_ready()

def open_demo_from_library(pages):
    adb('shell','am','start','-S','-W','-a','android.intent.action.MAIN','-c','android.intent.category.LAUNCHER','-n',activity)
    stop_emulator_home()
    for _ in range(5):
        if exists('添加'):break
        stop_emulator_home()
        time.sleep(.7)
    tap('添加');tap('打开翻书示例')
    await_book_pages(pages)

def resize_for_reading(size,pages):
    adb('shell','wm','size',size)
    time.sleep(1.4)
    await_book_pages(pages)

def fixed_reading_lens():
    if not exists('固定放大区',True):
        tap('拖出放大镜',True)
        if not exists('固定放大区',True):
            tap('放大镜模式',True);tap('底部固定')
        wait_ready()
    find('固定放大区',True)

def await_marker_side(right):
    width=screen_size()[0]
    for _ in range(5):
        l,t,r,b=bounds(find('放大区域，按住',True))
        if abs((l+r)/2-width/2)>20 and ((l+r)/2>width/2)==right:
            return
        time.sleep(.6)
    raise AssertionError(f'Expected magnifier on {"right" if right else "left"}, marker {(l,t,r,b)}')

def aim_at_leaf(right):
    l,t,r,b=bounds(find('固定放大区，显示书页',True))
    x,y=(l+r)//2,(t+b)//2
    distance=min(420,(r-l)//3)
    swipe(x,y,x+(distance if right else -distance),y,700)
    await_marker_side(right)

def nudge_reading_ball(right):
    l,t,r,b=bounds(find('阅读圆柄',True))
    x,y=(l+r)//2,(t+b)//2
    end=max(4,min(screen_size()[0]-4,x+(95 if right else -95)))
    if abs(end-x)<24:
        raise AssertionError('Grip too close to the edge for this test')
    swipe(x,y,end,y,500)

def fold_resume_check():
    narrow,wide='780x1460','1240x1320'
    adb('shell','wm','size',narrow)
    adb('shell','pm','clear',pkg)
    open_demo_from_library('2')
    resize_for_reading(wide,'2–3')
    fixed_reading_lens();aim_at_leaf(False)
    nudge_reading_ball(True);await_marker_side(True)
    snap('focus-old-right')
    resize_for_reading(narrow,'2')
    snap('focus-old-folded')
    print('BASELINE: right magnified leaf folded to page 2',flush=True)
    adb('install','-r','candidate.apk')
    open_demo_from_library('2')
    def show_right_resume():
        resize_for_reading(wide,'2–3')
        fixed_reading_lens();aim_at_leaf(False)
        nudge_reading_ball(True);await_marker_side(True)
        snap('focus-new-right')
        resize_for_reading(narrow,'3')
        snap('focus-new-folded')
    if not record('fold-resume',lambda:None,show_right_resume):
        raise AssertionError('Fold-resume comparison failed or recording was interrupted')
    print('CANDIDATE: right magnified leaf folded to page 3',flush=True)
    adb('shell','input','keyevent','HOME')
    time.sleep(1)
    open_demo_from_library('3')
    resize_for_reading(wide,'2–3')
    fixed_reading_lens();aim_at_leaf(True)
    nudge_reading_ball(True)
    await_book_pages('4–5');await_marker_side(False)
    nudge_reading_ball(False)
    await_book_pages('2–3');await_marker_side(True)
    resize_for_reading(narrow,'3')
    print('CANDIDATE: backward turn with right-hand magnifier also folded to page 3',flush=True)
    resize_for_reading(wide,'2–3')
    aim_at_leaf(True)
    nudge_reading_ball(False);await_marker_side(False)
    resize_for_reading(narrow,'2')
    snap('focus-new-left-folded')
    (out/'fold-resume.txt').write_text('PASS old right-to-page-2 regression, upgrade and right-to-page-3, persisted reopening, backward turn focus, and left-to-page-2',encoding='utf-8')
    print('PASS folding and reopening the focused page',flush=True)


def fold_paper_frame(raw,top_dock=False):
    from struct import unpack_from
    width,height,pixel_format=unpack_from('<III',raw)
    header=len(raw)-width*height*4
    if (width,height)!=(780,1460) or header not in (12,16) or pixel_format not in (1,2):
        raise AssertionError(f'Unexpected compact screenshot format: {width}x{height}, pixel format {pixel_format}, header {header}')
    pixels=memoryview(raw)[header:]
    def pixel(x,y):
        index=(y*width+x)*4
        return bytes(pixels[index:index+3])
    seam_rows=[y for y in range(height) if pixel(100,y)==pixel(725,y)==bytes((174,182,175))]
    if not seam_rows:
        raise AssertionError('Fixed divider not visible')
    seam=seam_rows[len(seam_rows)//2]
    if (top_dock and seam<height//2) or (not top_dock and seam>height//2):
        raise AssertionError(f'Unexpected placement of fixed divider at y={seam}')
    paper=range(seam+6,height) if top_dock else range(0,seam-4)
    display=range(30,seam-30) if top_dock else range(seam+30,height-30)
    accent=bytes((51,94,73))
    def marker_edge(xs):
        matches={x:[y for y in paper if pixel(x,y)==accent] for x in xs}
        edge=max(matches,key=lambda x:len(matches[x]))
        ys=matches[edge]
        if len(ys)<22 or ys[-1]-ys[0]<170:
            raise AssertionError(f'Expected a source marker within page 3, x={edge}, y={ys}')
        return edge,ys[0],ys[-1]
    left,l_top,l_bottom=marker_edge(range(190,208))
    right,r_top,r_bottom=marker_edge(range(574,591))
    if abs(l_top-r_top)>3 or abs(l_bottom-r_bottom)>3:
        raise AssertionError(f'Marker sides do not align: {(left,l_top,l_bottom)}, {(right,r_top,r_bottom)}')
    green=bytes((219,227,211))
    green_row=max(bytes(pixels[y*width*4:(y+1)*width*4]).count(green) for y in display)
    if green_row<730:
        raise AssertionError(f'Expected page artwork across almost the whole display, found {green_row}px')
    return (left,min(l_top,r_top),right,max(l_bottom,r_bottom)),seam,green_row

def fold_paper_check():
    narrow,wide='780x1460','1240x1320'
    adb('shell','wm','size',narrow)
    adb('shell','pm','clear',pkg)
    open_demo_from_library('2')
    evidence=[]
    def verify_target(label, top_dock=False):
        for attempt in range(5):
            try:
                marker,seam,fill=fold_paper_frame(adb('exec-out','screencap'),top_dock)
                evidence.append(f'{label}: page=3 marker={marker} divider_y={seam} green_row={fill}/780')
                snap(label)
                return marker,seam
            except AssertionError:
                if attempt==4:
                    print([(node.get('content-desc'),node.get('bounds')) for node in tree() if node.get('content-desc')],flush=True)
                    raise
                time.sleep(.6)

    def show_fold():
        resize_for_reading(wide,'2–3')
        fixed_reading_lens();aim_at_leaf(False)
        nudge_reading_ball(True);await_marker_side(True)
        resize_for_reading(narrow,'3')
        marker,seam=verify_target('fold-paper-bottom')
        y=(seam+1460)//2
        swipe(390,y,650,y+120,700)
        await_book_pages('3')
        dragged,_=verify_target('fold-paper-dragged')
        if dragged[1]<=marker[1]+30:
            raise AssertionError(f'Expected drag to move the marker down, got {marker} to {dragged}')
        nodes=tree()
        handle=matching(nodes,'阅读圆柄',True)
        if handle is not None:
            l,t,r,b=bounds(handle);x,y=(l+r)//2,(t+b)//2
        else:
            x,y=642,1239
        swipe(x,y,x-50,y-95,1000)
        await_book_pages('3')
        controller,_=verify_target('fold-paper-controller')
        if controller[1]>=dragged[1]-30:
            raise AssertionError(f'Expected the controller to move the marker up, got {dragged} to {controller}')
    if not record('fold-resume',lambda:None,show_fold):
        raise AssertionError('Folded magnifier containment check failed')

    handle=matching(tree(),'放大镜模式',True)
    if handle is not None: tap_node(handle)
    else: tap_xy(390,580)
    tap('顶部固定')
    await_book_pages('3')
    verify_target('fold-paper-top',top_dock=True)
    (out/'fold-paper.txt').write_text('\n'.join(evidence)+'\n',encoding='utf-8')
    print('PASS compact reading target after folding, direct drag, controller movement and changing the dock',flush=True)



def spread_lens_opening_check():
    narrow,wide='780x1460','1240x1320'
    page_label='第 2–3 页。双击'
    adb('shell','wm','size',narrow)
    adb('shell','pm','clear',pkg)
    open_demo_from_library('2')
    resize_for_reading(wide,'2–3')
    evidence=[]

    def verify(label, expected):
        for attempt in range(6):
            nodes=tree()
            marker=matching(nodes,'放大区域，按住',True)
            book=matching(nodes,page_label,True)
            if marker is not None and book is not None:
                l,t,r,b=bounds(marker)
                bl,bt,br,bb=bounds(book)
                spine=(bl+br)/2
                width=r-l
                if expected=='crosses':
                    correct=l<spine-60 and r>spine+60
                elif expected=='left':
                    correct=bl-3<=l<r<=spine+3
                else:
                    correct=spine-3<=l<r<=br+3
                if correct and width>=130 and bt-3<=t<b<=bb+3:
                    evidence.append(f'{label}: {expected} marker={(l,t,r,b)} book={(bl,bt,br,bb)} spine={spine:g}')
                    snap(label)
                    return l,t,r,b
            if attempt==5:
                labels=[(label_of_node.get('content-desc'),label_of_node.get('bounds')) for label_of_node in nodes if label_of_node.get('content-desc')]
                raise AssertionError(f'{label}: expected marker {expected}; nodes={labels!r}')
            time.sleep(.6)

    fixed_reading_lens()
    verify('dock-old-crosses','crosses')
    print('BASELINE: the first fixed magnifier samples both leaves',flush=True)
    adb('install','-r','reader.apk')
    open_demo_from_library('2–3')
    def show_fixed_opening():
        fixed_reading_lens()
        verify('dock-new-left-restored','left')
        tap('放大镜模式',True);tap('悬浮')
        tap('关闭放大镜')
        fixed_reading_lens()
        verify('dock-new-left-from-floating','left')
        handle=find('放大镜模式',True)
        l,t,r,b=bounds(handle)
        x,y=(l+r)//2,(t+b)//2
        swipe(x,y,x,y-100,700)
        verify('dock-new-left-resized','left')
        nudge_reading_ball(True)
        verify('dock-new-right-controller','right')
        tap('关闭放大区')
        fixed_reading_lens()
        verify('dock-new-right-restored','right')
        tap('放大镜模式',True);tap('顶部固定')
        l,t,r,b=verify('dock-new-right-top','right')
        x,y=(l+r)//2,(t+b)//2
        swipe(x,y,x-225,y,2400)
        verify('dock-new-deliberate-crossing','crosses')
    if not record('fixed-lens',lambda:None,show_fixed_opening):
        raise AssertionError('Fixed magnifier opening or deliberate crossing failed')

    tap('关闭放大区')
    resize_for_reading('1540x820','2–3')
    fixed_reading_lens()
    verify('dock-new-right-side-panel','right')
    (out/'spread-lens-opening.txt').write_text('\n'.join(evidence)+'\n',encoding='utf-8')
    print('PASS fixed magnifier opening, restored focus, manual crossing and side dock',flush=True)



def reflow_location_check():
    name='reflow-location.txt'
    compact,expanded='780x1460','1240x1320'
    saved_page=4
    fixture=pathlib.Path(name)
    fixture.write_text(''.join(f'Reading line {line:03d} | Alder\n' for line in range(1,721)),encoding='utf-8')
    adb('push',fixture,'/sdcard/Download/'+name)
    adb('shell','am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/Download/'+name)
    evidence=[]

    def pages(target=None, single=False):
        seen=[]
        for attempt in range(12):
            nodes=tree()
            loading=any(any(message in label(n) for message in ('正在准备书页','正在打开书籍','正在跳转')) for n in nodes)
            for n in nodes:
                match=re.search(r'第 (\d+)(?:–(\d+))? 页。双击',n.get('content-desc',''))
                if match:
                    shown=tuple(int(value) for value in match.groups() if value)
                    seen.append(shown)
                    if not loading and (not single or len(shown)==1) and (target is None or target in shown):
                        time.sleep(.5)
                        return shown
            time.sleep(.5)
        labels=[(label(n),n.get('content-desc')) for n in nodes if label(n) or n.get('content-desc')]
        raise AssertionError(f'Page {target} did not become ready, saw {seen!r}, nodes={labels!r}')

    def resize(size):
        adb('shell','wm','size',size)
        time.sleep(2)
        return pages(single=size==compact)

    def jump(page):
        menu();tap('跳页',True);tap('目标页码')
        adb('shell','input','text',str(page));tap('前往')
        return pages(target=page)

    def save_mark():
        open_lens();tap('标记文字')
        for y in (61,88,111,145,208):
            swipe(36,y-13,500,y+17,650)
            if exists('保存划线'): break
        find('保存划线')
        tap('保存');tap('关闭放大镜')

    def move_to_anchor(kind):
        menu()
        if kind=='bookmark':
            tap('书签')
            rows=[node for node in tree() if re.fullmatch(r'回到第 \d+ 页',label(node))]
            if len(rows)!=1:
                raise AssertionError(f'Expected the saved bookmark, got {[label(row) for row in rows]}')
            row=rows[0]
            source=label(row)
        else:
            tap('摘录')
            row=find('定位到第 ',True)
            source=row.get('content-desc')
        target=int(re.search(r'第 (\d+) 页',source).group(1))
        tap_node(row)
        shown=pages(target=target)
        return target,shown

    def follow_anchor(kind, version):
        resize(expanded);jump(1)
        target,shown=move_to_anchor(kind)
        snap(f'{version}-{kind}-expanded')
        at=resize(compact)[0]
        snap(f'{version}-{kind}-compact')
        evidence.append(f'{version} {kind}: chosen page {target}, shown {shown}, compact page {at}')
        print(evidence[-1],flush=True)
        return at

    fresh(compact)
    system_import(name);tap('打开')
    pages(target=1,single=True)
    jump(saved_page)
    menu();tap('书签');tap(f'保存第 {saved_page} 页');tap('关闭');close_menu()
    save_mark()
    snap('original-compact')
    old_bookmark=follow_anchor('bookmark','baseline')
    old_excerpt=follow_anchor('excerpt','baseline')
    if old_bookmark==saved_page:
        raise AssertionError('The baseline bookmark did not reproduce the reading-position drift')

    adb('install','-r','reader.apk')
    adb('shell','am','start','-S','-W','-a','android.intent.action.MAIN','-c','android.intent.category.LAUNCHER','-n',activity)
    stop_emulator_home()
    tap(name,True);pages(single=True)
    def show_bookmark():
        candidate_bookmark=follow_anchor('bookmark','candidate')
        if candidate_bookmark!=saved_page:
            raise AssertionError(f'Bookmark returned to page {candidate_bookmark}, expected {saved_page}')
    if not record('reflow-bookmark',lambda:None,show_bookmark):
        raise AssertionError('Reflow bookmark comparison failed')
    candidate_excerpt=follow_anchor('excerpt','candidate')
    if candidate_excerpt!=saved_page:
        raise AssertionError(f'Excerpt returned to page {candidate_excerpt}, expected {saved_page}')
    menu();tap('书库');tap('添加');tap('打开翻书示例')
    pages(target=2,single=True)
    menu();tap('书库');tap(name,True);pages(target=saved_page,single=True)
    snap('candidate-reopened-from-library')
    evidence.append(f'PASS bookmark and excerpt both resumed on compact page {saved_page} after reflow; library reopen agreed.')
    (out/'reflow-location.txt').write_text('\n'.join(evidence)+'\n',encoding='utf-8')
    print(evidence[-1],flush=True)



def tinted_crop_check():
    name='tinted-scan.pdf'
    compact,expanded='780x1460','1240x1320'
    blue,teal,purple,red=bytes((23,88,139)),bytes((21,106,112)),bytes((97,54,129)),bytes((170,49,41))
    adb('push',name,'/sdcard/Download/'+name)
    adb('shell','am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/Download/'+name)
    evidence=[]

    def ready(pages):
        phrase=f'第 {pages} 页。双击'
        for attempt in range(10):
            nodes=tree()
            changing=any(any(message in label(n) for message in ('正在准备书页','正在打开书籍','正在跳转')) for n in nodes)
            if not changing and matching(nodes,phrase,True):
                time.sleep(.55)
                return
            time.sleep(.5)
        raise AssertionError(f'Book view never reached {pages}: '+repr([(label(n),n.get('content-desc')) for n in nodes if label(n) or n.get('content-desc')]))

    def jump(page,pages=None):
        menu();tap('跳页',True);tap('目标页码')
        adb('shell','input','text',str(page));tap('前往')
        ready(str(page) if pages is None else pages)

    def frame_rows():
        from struct import unpack_from
        raw=adb('exec-out','screencap')
        w,h,pixel_format=unpack_from('<III',raw)
        header=len(raw)-w*h*4
        if header not in (12,16) or pixel_format not in (1,2):
            raise AssertionError(f'Unexpected screenshot size {w}x{h}, format={pixel_format}, header={header}')
        return [raw[header+y*w*4:header+(y+1)*w*4] for y in range(h)],w

    def measure(label,groups):
        rows,w=frame_rows()
        measured={}
        for ink,l,r,key in groups:
            stop=w if r is None else r
            start=l*4;end=stop*4
            longest=max(row[start:end].count(ink) for row in rows)
            measured[key]=longest
        evidence.append(f'{label}: {measured}')
        print(evidence[-1],flush=True)
        snap(label)
        return measured

    def open_crop():
        show_pdf();tap('裁边与页面比例')
        find('裁边及比例修正',True)

    compact_ink=[(blue,0,None,'gray body'),(red,0,None,'gray page number')]
    spread_ink=[(teal,0,620,'warm body'),(purple,620,None,'uneven body'),(red,0,620,'warm page number'),(red,620,None,'uneven page number')]
    fresh(compact)
    system_import(name);tap('打开');ready('1')
    old=measure('tinted-old-compact',compact_ink)
    if old['gray body']<400 or old['gray page number']<25:
        raise AssertionError(f'Unexpected baseline gray page pixels: {old}')
    open_crop();snap('tinted-old-preview');tap('取消');close_menu()
    jump(2)
    adb('shell','wm','size',expanded);time.sleep(2);ready('2–3')
    old_spread=measure('tinted-old-spread',spread_ink)
    if old_spread['warm body']<300 or old_spread['uneven body']<300:
        raise AssertionError(f'Unexpected baseline spread pixels: {old_spread}')

    adb('install','-r','reader.apk')
    adb('shell','am','start','-S','-W','-a','android.intent.action.MAIN','-c','android.intent.category.LAUNCHER','-n',activity)
    stop_emulator_home()
    tap(name,True);ready('2–3')
    new_spread=measure('tinted-new-spread',spread_ink)
    if new_spread['warm body']<=old_spread['warm body']*1.2 or abs(new_spread['uneven body']-old_spread['uneven body'])>3:
        raise AssertionError(f'Incorrect spread crop: old={old_spread}, new={new_spread}')
    if new_spread['warm page number']<25 or new_spread['uneven page number']<25:
        raise AssertionError('An edge page number did not survive the spread crop')
    adb('shell','wm','size',compact);time.sleep(2);ready('2');jump(1)
    new=measure('tinted-new-compact',compact_ink)
    if new['gray body']<=old['gray body']*1.2 or new['gray page number']<30:
        raise AssertionError(f'Incorrect compact crop: old={old}, new={new}')

    def show_gray_paper():
        open_crop();tap('保留原页');tap('应用');ready('1')
        original=measure('tinted-restored-page',compact_ink)
        if abs(original['gray body']-old['gray body'])>3:
            raise AssertionError(f'Original page width differs from baseline: {original}')
        open_crop();tap('自动裁边');snap('tinted-new-preview')
        tap('应用');ready('1')
        automatic=measure('tinted-automatic-again',compact_ink)
        if abs(automatic['gray body']-new['gray body'])>3 or automatic['gray page number']<30:
            raise AssertionError(f'Automatic crop was not restored: {automatic}')
    if not record('tinted-crop',lambda:None,show_gray_paper):
        raise AssertionError('Gray paper crop preview and mode selection failed')
    (out/'tinted-crop.txt').write_text('\n'.join(evidence)+'\n',encoding='utf-8')
    print('PASS gray and warm paper crop, edge page numbers, uneven-paper fallback and original page mode',flush=True)



def paper_padding_check():
    from statistics import median
    from struct import unpack_from
    name='tinted-scan.pdf'
    compact,expanded='780x1460','1240x1320'
    gray,warm,white=(198,199,197),(224,209,173),(255,255,255)
    adb('push',name,'/sdcard/Download/'+name)
    adb('shell','am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/Download/'+name)
    evidence=[]

    def check(label, samples):
        raw=adb('exec-out','screencap')
        width,height,format=unpack_from('<III',raw)
        offset=len(raw)-width*height*4
        if offset not in (12,16) or format not in (1,2):
            raise AssertionError(f'Unexpected screenshot {width}x{height}, format={format}, header={offset}')
        pixels=memoryview(raw)[offset:]
        measured={}
        for key,x,y,expected in samples:
            if not (2<=x<width-2 and 2<=y<height-2):
                raise AssertionError(f'Sample {key} is outside the screenshot')
            points=[(row*width+col)*4 for row in range(y-2,y+3) for col in range(x-2,x+3)]
            color=tuple(int(median(pixels[p+ch] for p in points)) for ch in range(3))
            measured[key]=color
            if expected is not None and max(abs(a-b) for a,b in zip(color,expected))>3:
                snap(label)
                raise AssertionError(f'{label} {key}: expected {expected}, saw {color} at {(x,y)}')
        evidence.append(f'{label}: {measured}')
        print(evidence[-1],flush=True)
        snap(label)
        return measured

    def ready(pages):
        await_book_pages(pages)
        time.sleep(.75)

    def open_library():
        for attempt in range(4):
            stop_emulator_home()
            launched=adb('shell','am','start','-S','-W','-a','android.intent.action.MAIN','-c','android.intent.category.LAUNCHER','-n',activity)
            print('Library entry:',launched.decode(errors='replace').strip(),flush=True)
            time.sleep(1.6)
            if exists('添加'):
                return
        raise AssertionError('The emulator did not open the reader library')

    def show_crop():
        show_pdf();tap('裁边与页面比例')
        find('裁边及比例修正',True)

    def preview_sample(label, amount):
        l,t,r,b=bounds(find('裁边预览：',True))
        x=l+(r-l)*74//100;y=t+(b-t)*11//100
        check(label,[('preview top padding',x,y,amount)])

    def magnifier_sample(label, amount):
        open_lens()
        l,t,r,b=bounds(find('浮动放大镜',True))
        x,y=(l+r)//2,(t+b)//2
        swipe(x,y,x,235,820)
        time.sleep(1.6)
        l,t,r,b=bounds(find('浮动放大镜',True))
        if abs((t+b)/2-235)>20:
            raise AssertionError(f'Floating lens did not move to the top band: {(l,t,r,b)}')
        check(label,[('magnifier top padding',(l+r)//2,t+(b-t)//4,amount)])
        tap('关闭放大镜')

    adb('shell','wm','size',compact);adb('shell','pm','clear',pkg)
    open_library();pick_file(name);tap('打开');ready('1')
    check('paper-old-compact',[('top padding',360,100,white),('page',500,362,gray)])
    show_crop();preview_sample('paper-old-preview',white);tap('取消');close_menu()
    magnifier_sample('paper-old-magnifier',white)
    menu()
    cover=find('首页放在右侧',True)
    if cover.get('checked')=='true':tap_node(cover)
    close_menu()
    adb('shell','wm','size',expanded);time.sleep(2);ready('1–2')
    check('paper-old-spread',[('left padding',150,100,white),('right padding',800,100,white),
                              ('left paper',500,362,gray),('right paper',1120,362,warm)])

    adb('install','-r','reader.apk')
    open_library();tap(name,True);ready('1–2')
    check('paper-new-spread',[('left padding',150,100,gray),('right padding',800,100,warm),
                              ('left paper',500,362,gray),('right paper',1120,362,warm)])
    adb('shell','wm','size',compact);time.sleep(2);ready('1')
    check('paper-new-compact',[('top padding',360,100,gray),('page',500,362,gray)])

    def show_matched_paper():
        show_crop();preview_sample('paper-new-preview',gray)
        tap('保留原页');tap('应用');ready('1')
        check('paper-new-original',[('original page padding',360,100,gray),('original page',500,362,gray)])
        show_crop();tap('自动裁边');preview_sample('paper-new-auto-preview',gray)
        tap('应用');ready('1')
        magnifier_sample('paper-new-magnifier',gray)
    if not record('tinted-crop',lambda:None,show_matched_paper):
        raise AssertionError('Matched paper preview or lens check failed')
    show_pdf();tap('扫描滤镜');tap('灰度增强');tap('应用');ready('1')
    filtered=check('paper-new-filtered',[('filtered padding',360,100,None),('filtered paper',500,362,None)])
    padding=filtered['filtered padding']
    if max(padding)-min(padding)>1 or max(abs(a-b) for a,b in zip(padding,filtered['filtered paper']))>3:
        raise AssertionError(f'Expected gray padding to match gray paper, got {filtered}')
    (out/'paper-padding.txt').write_text('\n'.join(evidence)+'\n',encoding='utf-8')
    print('PASS original paper in single and two-page layouts, crop preview, floating magnifier and grayscale padding',flush=True)



def excerpt_target_check():
    from struct import unpack_from
    compact,expanded='780x1460','1240x1320'
    amber=bytes((191,119,27))
    evidence=[]

    def enter_demo(pages):
        for attempt in range(4):
            stop_emulator_home()
            status=adb('shell','am','start','-S','-W','-a','android.intent.action.MAIN','-c','android.intent.category.LAUNCHER','-n',activity)
            print('Library entry:',status.decode(errors='replace').strip(),flush=True)
            time.sleep(1.4)
            if exists('添加'):
                tap('添加');tap('打开翻书示例');await_book_pages(pages)
                return
        raise AssertionError('Reader library did not become ready')

    def read_frame(raw):
        width,height,format=unpack_from('<III',raw)
        start=len(raw)-width*height*4
        if format not in (1,2) or start not in (12,16):
            raise AssertionError(f'Unexpected screenshot format {width}x{height}, {format}, {start}')
        return width,height,[raw[start+y*width*4:start+(y+1)*width*4] for y in range(height)]

    def amber_pixels(frame, points):
        width,height,rows=frame
        counts={}
        for key,(left,top,right,bottom) in points.items():
            left=max(0,left);top=max(0,top);right=min(width,right);bottom=min(height,bottom)
            counts[key]=sum(rows[y][left*4:right*4].count(amber) for y in range(top,bottom))
        return counts

    def divider(frame):
        width,height,rows=frame
        seam=bytes((174,182,175))
        at=[y for y,row in enumerate(rows) if row[400:403]==row[(width-90)*4:(width-90)*4+3]==seam]
        if width!=1240 or height!=1320 or not at:
            raise AssertionError(f'Bottom fixed magnifier divider unavailable on {width}x{height}')
        return at[0],at[-1]+1

    def measure(frame, right):
        width,height,rows=frame
        book_bottom,display_top=divider(frame)
        accent=bytes((51,94,73))
        def edge(xs):
            hits={x:[y for y in range(book_bottom-7) if rows[y][x*4:x*4+3]==accent] for x in xs}
            x=max(hits,key=lambda i:len(hits[i]))
            ys=hits[x]
            if len(ys)<20 or ys[-1]-ys[0]<65:
                raise AssertionError(f'Marker side missing near x={x}: y={ys}')
            return x,ys[0],ys[-1]
        half=width//2
        x0,x1=(half,width) if right else (0,half)
        outside=range(width-14,width-1) if right else range(1,14)
        inside=range(half+1,half+14) if right else range(half-14,half-1)
        ox,ot,ob=edge(outside)
        ix,it,ib=edge(inside)
        # The book's page numbers can add a few pixels near the inner edge.
        marker=(min(ox,ix),ot,max(ox,ix),ob)
        if abs(it-ot)>5 or ib<ob-5:
            raise AssertionError(f'Marker corners disagree: outer={(ox,ot,ob)}, inner={(ix,it,ib)}')
        counts=amber_pixels(frame,{'right page':(half,0,width,book_bottom),
              'marker':(x0,max(0,ot-5),x1,ob+6),
              'magnified excerpt':(0,display_top,width,height)})
        return marker,display_top,counts

    def verify(label, right, excerpt_in_lens):
        for attempt in range(6):
            try:
                marker,display_top,counts=measure(read_frame(adb('exec-out','screencap')),right)
                if counts['right page']<20:
                    raise AssertionError(f'The right page has no underline: {counts}')
                if excerpt_in_lens:
                    if counts['marker']<20 or counts['magnified excerpt']<50:
                        raise AssertionError(f'The excerpt did not reach the source marker and display: {counts}')
                elif counts['magnified excerpt']>=5:
                    raise AssertionError(f'Unexpected excerpt in old view position: {counts}')
                evidence.append(f'{label}: marker={marker} display_y={display_top} amber={counts}')
                print(evidence[-1],flush=True)
                snap(label)
                return display_top
            except AssertionError:
                if attempt==5:
                    snap(label)
                    raise
                time.sleep(.75)

    def recall():
        entry=matching(tree(),'查看本书摘录',True)
        if entry is not None:
            tap_node(entry)
        else:
            book_bottom,_=divider(read_frame(adb('exec-out','screencap')))
            tap_xy(542,book_bottom+2)
        find('本书摘录')
        tap('定位到第 3 页',True)
        await_book_pages('2–3')

    adb('shell','wm','size',compact)
    adb('shell','pm','clear',pkg)
    enter_demo('2');resize_for_reading(expanded,'2–3')
    fixed_reading_lens();tap('标记文字')
    for y in (124,140,205):
        swipe(637,y,859,y+12,620)
        if exists('保存划线'):break
    find('保存划线')
    tap('写下批注（可留空）');adb('shell','input','text','Right_page_excerpt')
    tap('保存');tap('完成文字标记')
    recall();verify('excerpt-old-same-spread',False,False)

    adb('install','-r','reader.apk')
    enter_demo('2–3')
    def show_note_target():
        fixed_reading_lens()
        _,display_top=divider(read_frame(adb('exec-out','screencap')))
        swipe(925,display_top+155,160,display_top+265,1000)
        verify('excerpt-new-before-recall',False,False)
        recall();verify('excerpt-new-same-spread',True,True)
        adb('shell','input','keyevent','KEYCODE_VOLUME_DOWN')
        await_book_pages('4–5')
        recall();verify('excerpt-new-across-spreads',True,True)
        resize_for_reading(compact,'3')
        frame=read_frame(adb('exec-out','screencap'))
        counts=amber_pixels(frame,{'folded page':(0,0,780,440)})
        if counts['folded page']<20:
            raise AssertionError(f'Excerpt underline not visible on folded page 3: {counts}')
        evidence.append(f'folded page 3: amber={counts}')
        snap('excerpt-new-folded')
    if not record('excerpt-return',lambda:None,show_note_target):
        raise AssertionError('Excerpt target or folded reading position check failed')
    (out/'excerpt-target.txt').write_text('\n'.join(evidence)+'\n',encoding='utf-8')
    print('PASS right-hand source excerpt in docked magnification, same and different spreads, and folding',flush=True)


def run():
    apk = 'baseline.apk' if sys.argv[1:] in (['spread-lens-opening-check'], ['reflow-location-check'], ['tinted-crop-check'], ['paper-padding-check'], ['excerpt-target-check']) else 'reader.apk'
    print(adb('install','-r',apk).decode(),flush=True)
    adb('shell','settings','put','secure','anr_show_background','0')
    adb('shell','settings','put','secure','immersive_mode_confirmations','confirmed')
    adb('shell','settings','put','system','font_scale','1.0')
    adb('shell','settings','put','system','show_touches','1')
    adb('shell','wm','size','1240x1124');adb('shell','wm','density','260')
    if sys.argv[1:]==['excerpt-target-check']:
        try:excerpt_target_check()
        except BaseException:
            (out/'excerpt-target-failure.txt').write_text(traceback.format_exc(),encoding='utf-8')
            snap('excerpt-target-failure')
            raise
        return
    if sys.argv[1:]==['paper-padding-check']:
        try:paper_padding_check()
        except BaseException:
            (out/'paper-padding-failure.txt').write_text(traceback.format_exc(),encoding='utf-8')
            snap('paper-padding-failure')
            raise
        return
    if sys.argv[1:]==['tinted-crop-check']:
        try:tinted_crop_check()
        except BaseException:
            (out/'tinted-crop-failure.txt').write_text(traceback.format_exc(),encoding='utf-8')
            snap('tinted-crop-failure')
            raise
        return
    if sys.argv[1:]==['reflow-location-check']:
        try:reflow_location_check()
        except BaseException:
            (out/'reflow-location-failure.txt').write_text(traceback.format_exc(),encoding='utf-8')
            snap('reflow-location-failure')
            raise
        return
    if sys.argv[1:]==['spread-lens-opening-check']:
        try:spread_lens_opening_check()
        except BaseException:
            (out/'spread-lens-opening-failure.txt').write_text(traceback.format_exc(),encoding='utf-8')
            snap('spread-lens-opening-failure')
            raise
        return
    if sys.argv[1:]==['fold-paper-check']:
        try:fold_paper_check()
        except BaseException:
            (out/'fold-paper-failure.txt').write_text(traceback.format_exc(),encoding='utf-8')
            snap('fold-paper-failure')
            raise
        return
    if sys.argv[1:]==['fold-resume-check']:
        try:fold_resume_check()
        except BaseException:
            (out/'fold-resume-failure.txt').write_text(traceback.format_exc(),encoding='utf-8')
            snap('fold-resume-failure')
            raise
        return
    if sys.argv[1:]==['column-check']:
        try:column_check()
        except BaseException:
            (out/'column-check-failure.txt').write_text(traceback.format_exc(),encoding='utf-8')
            snap('column-check-failure')
            raise
        return
    if sys.argv[1:]==['import-folder-check']:
        try:import_folder_check()
        except BaseException:
            (out/'import-folder-failure.txt').write_text(traceback.format_exc(),encoding='utf-8')
            snap('import-folder-failure')
            raise
        return
    if sys.argv[1:]==['import-check']:
        try:import_check()
        except BaseException:
            (out/'import-check-failure.txt').write_text(traceback.format_exc(),encoding='utf-8')
            snap('import-check-failure')
            raise
        return
    if sys.argv[1:]==['upgrade-smoke']:
        try:upgrade_smoke()
        except BaseException:
            (out/'upgrade-failure.txt').write_text(traceback.format_exc(),encoding='utf8')
            (out/'upgrade-failure.png').write_bytes(adb('exec-out','screencap','-p'))
            raise
        return
    create_samples()
    scenes=[
      ('language',fresh,language_scene),('turn',fresh,turn_scene),
      ('layout',fresh,layout_scene),('orientation',fresh,orientation_scene),
      ('jump',fresh,jump_scene),('bookmarks',fresh,bookmarks_scene),
      ('floating-lens',fresh,floating_scene),('pinch-zoom',fresh,pinch_scene),
      ('fixed-lens',fresh,fixed_scene),('controller',fresh,controller_scene),
      ('controller-settings',fresh,controller_settings_scene),('comfort',fresh,comfort_scene),
      ('crop',fresh,crop_scene),('scan-ratio',fresh,scan_scene),
      ('header-footer',fresh,header_scene),('scan-filter',fresh,filter_scene),
      ('filter-presets',fresh,global_filters_scene),('annotations',fresh,annotation_scene),
      ('library',fresh,library_scene),('markdown',fresh,markdown_scene),('epub',fresh,epub_scene),
      ('scrub-return',fresh,scrub_return_scene),('page-ratio',fresh,crop_ratio_scene),('single-turn',fresh,single_turn_scene),
      ('exact-jump',fresh,exact_jump_scene),('reading-settings',fresh,extra_comfort_scene),
      ('side-dock',fresh,side_dock_scene),('library-actions',fresh,book_actions_scene),
      ('excerpts-export',fresh,notes_export_scene),('text-and-progress',fresh,extra_reader_scene),
      ('folder-import',fresh,folder_scene),('shelf-language',fresh,shelf_language_scene),('grip-tuning',fresh,grip_tuning_scene),('switch-book',fresh,recent_switch_scene)]
    selected=set(sys.argv[1:])
    results={}
    for name,prepare,action in scenes:
        if selected and name not in selected:continue
        results[name]=record(name,prepare,action)
    (out/'results.txt').write_text('\n'.join(name+' '+('PASS' if ok else 'FAIL') for name,ok in results.items())+'\n',encoding='utf8')
    print('RESULTS',results,flush=True)
if __name__=='__main__':run()
