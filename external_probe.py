import time
import traceback

from capture import adb, back, center, find, label, matching, out, pkg, record, snap, tree, wait_ready
from external_open import (TYPES, assert_book, await_item, first_turn, has_handler, shelf_count, show_shelf)

PROBE = 'io.github.tachyonagnes.readerfixture'
COMPONENT = PROBE+'/.SampleFiles'
NAMES = ['Sample scan.pdf', 'Sample book.epub', 'Sample text.txt', 'Sample markdown.md']


def launch(fixture=None):
    args = ['shell', 'am', 'start', '-S', '-W', '-n', COMPONENT]
    if fixture is not None:
        adb('shell','am','force-stop',pkg)
        args.extend(['--ei', 'fixture', str(fixture)])
    print(adb(*args).decode(), flush=True)


def pick_app():
    for _ in range(10):
        nodes = tree()
        choice = next((node for name in ('双页阅读', 'Two-Page Reader', 'Two Page Reader')
                          if (node := matching(nodes, name)) is not None), None)
        if choice is not None:
            from capture import tap_node
            tap_node(choice)
            return
        time.sleep(.5)
    raise AssertionError('Two Page Reader is absent from the Android chooser')


def open_pdf_for_demo():
    from capture import tap_node
    for node in tree():
        if label(node).casefold() == NAMES[0].casefold() and node.get('package') == PROBE:
            tap_node(node)
            break
    else:
        raise AssertionError('Missing sample PDF in the sender')
    pick_app()
    assert_book(NAMES[0], '2')
    center()
    find('书签')
    snap('chooser-restored-pdf')


def run():
    for setting, value in [('anr_show_background','0'), ('immersive_mode_confirmations','confirmed')]:
        adb('shell','settings','put','secure',setting,value)
    adb('shell','settings','put','system','show_touches','1')
    adb('shell','wm','size','780x1460')
    adb('shell','wm','density','260')
    print(adb('install','-r','baseline.apk').decode(), flush=True)
    assert not has_handler('application/pdf')
    print(adb('install','-r','candidate.apk').decode(), flush=True)
    print(adb('install','-r','fixture.apk').decode(), flush=True)
    for mime in TYPES:
        assert has_handler(mime), mime
    assert not has_handler('image/png')

    launch(0)
    assert_book(NAMES[0], '1')
    first_turn()
    assert_book(NAMES[0], '2')
    back()
    await_item('添加')
    shelf_count(NAMES[0], 1)
    adb('shell','am','force-stop',pkg)
    if not record('system-chooser',launch,open_pdf_for_demo,size='390x730'):
        raise AssertionError('Android chooser could not resume the PDF')
    back()
    back()
    await_item('添加')
    shelf_count(NAMES[0], 1)

    adb('shell','wm','size','1240x1320')
    launch(1)
    wait_ready()
    find(NAMES[1]+'，第 ',True)
    snap('epub-expanded')
    back()
    await_item('添加')
    adb('shell','wm','size','780x1460')
    for item in (2,3):
        launch(item)
        wait_ready()
        find(NAMES[item]+'，第 ',True)
        snap('opened-'+NAMES[item].rsplit('.',1)[-1])
        back()
        await_item('添加')
    adb('shell','am','force-stop',pkg)
    adb('shell','pm','disable-user','--user','0',PROBE)
    show_shelf()
    from capture import tap
    tap(NAMES[1])
    wait_ready()
    find(NAMES[1]+'，第 ',True)
    snap('epub-after-disabling-sender')
    back()
    await_item('添加')
    tap(NAMES[0])
    assert_book(NAMES[0],'2')
    snap('pdf-after-disabling-sender')
    result = ('PASS Android resolves every supported MIME type in the update.\n'
              'PASS a separate app sent PDF, EPUB, TXT and Markdown via ACTION_VIEW.\n'
              'PASS selecting Two Page Reader in the Android chooser resumed PDF page 2 after force stop. One shelf entry.\n'
              'PASS EPUB and PDF reopened from the shelf after disabling the source app and revoking its URI access.\n')
    (out/'external-probe.txt').write_text(result,encoding='utf8')
    print(result,flush=True)


if __name__=='__main__':
    try:
        run()
    except BaseException:
        (out/'external-probe-failure.txt').write_text(traceback.format_exc(),encoding='utf8')
        (out/'launch-events.txt').write_bytes(adb('shell','logcat','-d','-s','ActivityTaskManager','AndroidRuntime'))
        try:
            snap('external-probe-failure')
            (out/'probe-window.txt').write_text(str([n.attrib for n in tree()]),encoding='utf8')
        except Exception:
            pass
        raise
