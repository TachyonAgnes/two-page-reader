from pathlib import Path
from zipfile import ZipFile
import subprocess
import time
import traceback

from capture import (activity, adb, await_book_pages, back, bounds, center,
                     find, label, matching, out, pkg, record, screen_size,
                     snap, stop_emulator_home, swipe, tap, tap_node, tree, wait_ready)

VIEW = 'android.intent.action.VIEW'
DEFAULT = 'android.intent.category.DEFAULT'
DISPLAY_PDF = 'tinted-scan.pdf'
DISPLAY_EPUB = 'sample-book.epub'
CONTENT = 'content://com.android.providers.downloads.documents/document/reader-fixture'
TYPES = ('application/pdf', 'application/epub+zip', 'application/x-epub+zip', 'text/plain',
         'text/markdown', 'text/x-markdown', 'text/x-web-markdown', 'application/x-markdown')


def has_handler(mime, data=CONTENT):
    result = adb('shell', 'cmd', 'package', 'query-activities', '--brief', '-p', pkg,
                 '-a', VIEW, '-c', DEFAULT, '-d', data, '-t', mime).decode()
    return '/io.github.tachyonagnes.foldreader.OpenBook' in result


def await_item(text, partial=False, attempts=10):
    for _ in range(attempts):
        nodes = tree()
        node = matching(nodes, text, partial)
        if node is not None:
            return node
        time.sleep(.5)
    raise AssertionError(f'Missing {text}: '+repr([(label(n), n.get('content-desc')) for n in nodes if label(n) or n.get('content-desc')]))


def launch_demo():
    stop_emulator_home()
    launch = adb('shell', 'am', 'start', '-W', '-n', activity, '--ez', 'open_demo', 'true')
    print(launch.decode(), flush=True)

def show_shelf():
    stop_emulator_home()
    adb('shell', 'am', 'start', '-W', '-a', 'android.intent.action.MAIN', '-c',
        'android.intent.category.LAUNCHER', '-n', activity)
    await_item('添加')


def launch_files():
    result = adb('shell', 'am', 'start', '-W', '-a', VIEW, '-t', 'vnd.android.document/root',
                 '-d', 'content://com.android.externalstorage.documents/root/primary').decode()
    if 'Error:' in result or 'unable to resolve' in result:
        result = adb('shell', 'am', 'start', '-W', '-a', 'android.intent.action.VIEW_DOWNLOADS').decode()
    if 'Error:' in result or 'unable to resolve' in result:
        result = adb('shell', 'am', 'start', '-W', '-a', 'android.intent.action.MAIN',
                     '-c', 'android.intent.category.APP_FILES').decode()
    if 'Error:' in result or 'unable to resolve' in result:
        for component in ('com.google.android.documentsui/com.android.documentsui.files.FilesActivity',
                          'com.google.android.documentsui/.files.FilesActivity',
                          'com.android.documentsui/.files.FilesActivity'):
            result = adb('shell', 'am', 'start', '-W', '-n', component).decode()
            if 'Error:' not in result and 'Exception' not in result:
                break
    print(result, flush=True)
    time.sleep(1)


def pick_in_files(filename):
    launch_files()
    for _ in range(6):
        nodes = tree()
        list_view = matching(nodes, 'List view')
        if list_view is not None:
            tap_node(list_view)
            continue
        file = matching(nodes, filename, True)
        if file is not None:
            return file
        folder = matching(nodes, 'Download')
        if folder is not None:
            tap_node(folder)
            continue
        drawer = next((n for value in ('Show roots', 'Show navigation drawer', 'Open navigation drawer')
                       if (n := matching(nodes, value, True)) is not None), None)
        downloads = matching(nodes, 'Downloads')
        if downloads is not None and ('roots' in downloads.get('resource-id', '') or drawer is None):
            tap_node(downloads)
        elif drawer is not None:
            tap_node(drawer)
            nodes = tree()
            downloads = matching(nodes, 'Downloads')
            if downloads is not None:
                tap_node(downloads)
        time.sleep(1)
    return await_item(filename, True)


def open_in_files(filename, file=None):
    if file is None:
        file = pick_in_files(filename)
    assert 'documentsui' in file.get('package', ''), f'Wrong file manager: {file.attrib}'
    l, t, r, b = bounds(file)
    x, y = (l+r)//2, (t+b)//2
    swipe(x,y,x,y,900)
    snap('selected-'+filename)
    nodes = tree()
    open_with = matching(nodes, 'Open with')
    more = matching(nodes, 'More options')
    opened_menu = open_with is None and more is not None
    if opened_menu:
        tap_node(more)
        nodes = tree()
        open_with = matching(nodes, 'Open with')
    if open_with is not None:
        snap('open-with-'+('pdf' if filename.endswith('.pdf') else 'epub'))
        tap_node(open_with)
        snap('picker-after-menu-'+filename)
    else:
        if opened_menu:
            back()
        back()
        tap_node(await_item(filename, True))

    for _ in range(12):
        nodes = tree()
        if matching(nodes, filename+'，第 ', True) is not None:
            return
        candidate = next((node for name in ('双页阅读', 'Two-Page Reader', 'Two Page Reader')
                          if (node := matching(nodes, name)) is not None), None)
        if candidate is not None and candidate.get('package') != pkg:
            tap_node(candidate)
            nodes = tree()
            just_once = next((n for value in ('Just once', 'JUST ONCE', '仅此一次')
                              if (n := matching(nodes, value)) is not None), None)
            if just_once is not None:
                tap_node(just_once)
        if matching(nodes, '本未能添加', True) is not None:
            raise AssertionError('Files did not grant access to '+filename)
        time.sleep(.5)
    await_item(filename+'，第 ', True)


def assert_book(filename, pages):
    await_book_pages(pages)
    find(f'{filename}，第 {pages} 页。', True)


def first_turn():
    w, h = screen_size()
    swipe(int(w*.81), h//2, int(w*.15), h//2, 620)


def shelf_count(title, expected):
    nodes = tree()
    actual = len([n for n in nodes if label(n) == title and n.get('package') == pkg])
    assert actual == expected, f'Expected {expected} result for {title}, got {actual}'


def stage_documents():
    with ZipFile('fixture.apk') as fixture:
        Path(DISPLAY_EPUB).write_bytes(fixture.read('assets/Sample book.epub'))
    for filename in (DISPLAY_PDF, DISPLAY_EPUB):
        download = '/sdcard/Download/'+filename
        staged = '/data/local/tmp/'+filename
        adb('push', filename, staged)
        for attempt in range(8):
            adb('shell', 'mkdir', '-p', '/sdcard/Download')
            try:
                adb('shell', 'cp', staged, download)
                break
            except subprocess.CalledProcessError:
                if attempt == 7:
                    raise
                time.sleep(2)
        adb('shell', 'am', 'broadcast', '-a', 'android.intent.action.MEDIA_SCANNER_SCAN_FILE',
            '-d', 'file://'+download)
    return adb('shell', 'sha256sum', '/sdcard/Download/'+DISPLAY_PDF)


def run():
    adb('shell', 'settings', 'put', 'secure', 'anr_show_background', '0')
    adb('shell', 'settings', 'put', 'secure', 'immersive_mode_confirmations', 'confirmed')
    adb('shell', 'settings', 'put', 'system', 'font_scale', '1.0')
    adb('shell', 'settings', 'put', 'system', 'show_touches', '1')
    adb('shell', 'wm', 'size', '780x1460')
    adb('shell', 'wm', 'density', '260')
    stop_emulator_home()
    print(adb('install', '-r', 'baseline.apk').decode(), flush=True)
    assert not has_handler('application/pdf'), 'Baseline already resolves a PDF open'
    print('Baseline has no external PDF handler. Saving page 3 of the existing sample before upgrade.', flush=True)
    launch_demo()
    await_book_pages('2')
    first_turn()
    await_book_pages('3')
    snap('previous-version-page-3')
    back()
    print(adb('install', '-r', 'candidate.apk').decode(), flush=True)
    launch_demo()
    await_book_pages('3')
    snap('upgraded-demo-page-3')
    back()
    for mime in TYPES:
        assert has_handler(mime), f'Android cannot resolve {mime}'
    assert not has_handler('image/png'), 'Unrelated MIME type is registered'
    assert not has_handler('application/pdf', 'file:///sdcard/Download/tinted-scan.pdf'), 'File URLs must not be advertised'

    digest_before = stage_documents()
    print('Opening the downloaded PDF for the first time from Files.', flush=True)
    open_in_files(DISPLAY_PDF)
    assert_book(DISPLAY_PDF, '1')
    first_turn()
    assert_book(DISPLAY_PDF, '2')
    back()
    await_item('添加')
    shelf_count(DISPLAY_PDF, 1)
    adb('shell', 'am', 'force-stop', pkg)
    file_to_open = []
    def prepare_recording():
        file_to_open.append(pick_in_files(DISPLAY_PDF))
    def resume_pdf():
        open_in_files(DISPLAY_PDF, file_to_open[0])
        assert_book(DISPLAY_PDF, '2')
        snap('system-open-resume')
        first_turn()
        assert_book(DISPLAY_PDF, '3')
        # Show the real title and page number at the end of the recording.
        center()
        find('书签')
        snap('system-open-progress')

    if not record('external-open', prepare_recording, resume_pdf, size='390x730'):
        raise AssertionError('Files did not open the saved PDF directly on page 2')
    back()  # Close tools.
    back()  # Return to the shelf.
    await_item('添加')
    shelf_count(DISPLAY_PDF, 1)
    adb('shell', 'am', 'force-stop', pkg)
    open_in_files(DISPLAY_PDF)
    assert_book(DISPLAY_PDF, '3')
    back()
    await_item('添加')
    shelf_count(DISPLAY_PDF, 1)
    adb('shell', 'wm', 'size', '1240x1320')
    open_in_files(DISPLAY_EPUB)
    wait_ready()
    find(DISPLAY_EPUB+'，第 ', True)
    snap('expanded-epub-view')
    back()
    await_item('添加')
    shelf_count(DISPLAY_PDF, 1)
    shelf_count(DISPLAY_EPUB, 1)
    adb('shell', 'am', 'force-stop', pkg)
    show_shelf()
    tap(DISPLAY_EPUB)
    wait_ready()
    find(DISPLAY_EPUB+'，第 ', True)
    snap('epub-reopen-from-shelf')
    assert digest_before == adb('shell', 'sha256sum', '/sdcard/Download/'+DISPLAY_PDF), 'Source PDF changed'
    result = ('PASS all supported VIEW MIME types; unrelated types and file: URLs excluded.\n'
              'PASS separate demo progress survived the in-place upgrade. Android Files reopened the PDF at pages 2 and 3 after force stops. One shelf entry.\n'
              'PASS Android Files opened an EPUB in the expanded window. The shelf reopened it after force stop.\n'
              'PASS source PDF digest remained unchanged.\n')
    (out/'external-open-check.txt').write_text(result, encoding='utf8')
    print(result, flush=True)


if __name__ == '__main__':
    try:
        run()
    except BaseException as error:
        detail = traceback.format_exc()
        if isinstance(error, subprocess.CalledProcessError) and error.output:
            detail += "\n" + error.output.decode("utf8", errors="replace")
        (out/'external-open-check-failure.txt').write_text(detail, encoding='utf8')
        print(detail, flush=True)
        try:
            snap('external-open-check-failure')
            (out/'window-on-failure.txt').write_text(str([n.attrib for n in tree()]), encoding='utf8')
            (out/'launch-events.txt').write_bytes(adb('shell','logcat','-d','-s','ActivityTaskManager','DocumentsUI','AndroidRuntime'))
        except Exception:
            pass
        raise
