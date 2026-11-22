# SPDX-License-Identifier: GPL-3.0-or-later
"""Exercise direct magnifier controls on an open book in an Android emulator."""
import argparse
import io
import re
import subprocess
import xml.etree.ElementTree as ET

from PIL import Image, ImageChops, ImageStat


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("serial")
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--side", action="store_true", help="Two-page reading on a long landscape screen")
    parser.add_argument("--marker", choices=["single", "dual"], help="Exercise direct marker input and paired trackball input on the demo PDF")
    args = parser.parse_args()

    def adb(*command):
        return subprocess.check_output([args.adb, "-s", args.serial, *map(str, command)], timeout=20)

    def tree():
        path = "/data/local/tmp/fold-lens-controls.xml"
        adb("shell", "uiautomator", "dump", path)
        return list(ET.fromstring(adb("exec-out", "cat", path)).iter("node"))

    def rect(node):
        return tuple(map(int, re.findall(r"-?\d+", node.get("bounds"))))

    def locate(nodes, prefix):
        return next(n for n in nodes if n.get("content-desc", "").startswith(prefix))

    def center(node):
        x, y, r, b = rect(node)
        return (x + r) // 2, (y + b) // 2

    def tap(node):
        adb("shell", "input", "tap", *center(node))

    def drag(node, dx, dy):
        x, y = center(node)
        adb("shell", "input", "swipe", x, y, x + dx, y + dy, 320)

    def size(box):
        return box[2] - box[0], box[3] - box[1]

    def screen():
        return Image.open(io.BytesIO(adb("exec-out", "screencap", "-p"))).convert("L")

    grip = "放大镜模式，点按选择"
    lens = "浮动放大镜"
    panel = "固定放大区"
    corner = "拖动右下角"
    modes = ("悬浮", "顶部固定", "底部固定")

    def menu(nodes):
        tap(locate(nodes, grip))
        popup = tree()
        options = {n.get("text"): n for n in popup if n.get("text")}
        assert set(options) == set(modes), options.keys()
        assert all(n.get("class") != "android.widget.SeekBar" for n in popup)
        return options

    def select(nodes, mode):
        tap(menu(nodes)[mode])
        return tree()

    nodes = tree()
    if args.marker:
        book = "原创示例"
        marker = "放大区域，按住后拖动"
        ball = "阅读圆柄"
        for prefix in ("关闭放大区", "关闭放大镜"):
            control = next((n for n in nodes if n.get("content-desc", "").startswith(prefix)), None)
            if control is not None:
                tap(control); nodes = tree(); break
        tap(locate(nodes, book)); nodes = tree()
        layout = "单页" if args.marker == "single" else "双页"
        if not locate(nodes, "阅读布局，当前").get("content-desc").startswith("阅读布局，当前" + layout):
            tap(locate(nodes, "阅读布局，当前")); nodes = tree()
        if locate(nodes, "放大镜操控，当前").get("content-desc").startswith("放大镜操控，当前自由"):
            tap(locate(nodes, "放大镜操控，当前")); nodes = tree()
        locate(nodes, "放大镜操控，当前双页操控")
        tap(locate(nodes, "收起阅读工具")); nodes = tree()
        tap(locate(nodes, "拖出放大镜")); nodes = select(tree(), "底部固定")
        doc = locate(nodes, book)
        initial = doc.get("content-desc")
        if args.marker == "dual":
            assert re.search(r"第 \d+–\d+ 页", initial), "Open a populated two-page spread"
        l, t, r, b = rect(doc)
        spine = (l + r) // 2
        if args.side:
            assert rect(locate(nodes, panel))[2] <= l
        width, height = size(rect(locate(nodes, marker)))
        step = max(12, min(width // 3, (r - l) // 16))
        y = (t + b) // 2
        positions = []
        for wanted in (spine - step, spine + step, spine, spine - step):
            x0, y0 = center(locate(nodes, marker))
            adb("shell", "input", "draganddrop", x0, y0, wanted, y, 1000)
            nodes = tree()
            box = rect(locate(nodes, marker))
            x1, y1 = center(locate(nodes, marker))
            assert abs(x1 - wanted) <= 2 and abs(y1 - y) <= 2, (box, (wanted, y), (x0, y0))
            assert size(box) == (width, height) and locate(nodes, book).get("content-desc") == initial
            positions.append(x1)
        # The same spread still responds to a paired ball by landing at the top right, then the bottom left.
        drag(locate(nodes, ball), 40, 0); nodes = tree()
        right, top = center(locate(nodes, marker))
        assert right > spine and top <= y, (right, top, spine, y)
        drag(locate(nodes, ball), -40, 0); nodes = tree()
        left, bottom = center(locate(nodes, marker))
        assert left < spine and bottom >= top and locate(nodes, book).get("content-desc") == initial, (left, bottom, initial)
        if int(re.search(r"第 (\d+)", initial).group(1)) > 1:
            adb("shell", "input", "swipe", left, bottom, min(r - 4, left + (r - l) // 2), bottom, 75)
            nodes = tree()
            assert locate(nodes, book).get("content-desc") != initial, "Immediate marker swipe should turn the page"
            adb("shell", "input", "keyevent", "KEYCODE_VOLUME_DOWN")
            nodes = tree()
            assert locate(nodes, book).get("content-desc") == initial
        tap(locate(nodes, "关闭放大区"))
        print(f"PASS {args.marker} PDF, marker centers {positions}, paired ball {(right, top)} then {(left, bottom)}")
        return

    if any(n.get("content-desc", "").startswith("拖出放大镜") for n in nodes):
        tap(locate(nodes, "拖出放大镜")); nodes = tree()
    nodes = select(nodes, "悬浮")
    hit = size(rect(locate(nodes, grip)))
    assert hit == size(rect(locate(nodes, corner))) == size(rect(locate(nodes, "关闭放大镜")))
    before = rect(locate(nodes, lens))
    menu(nodes); adb("shell", "input", "keyevent", "KEYCODE_BACK"); nodes = tree()
    assert rect(locate(nodes, lens)) == before

    # Make space to move the glass, then enlarge it at the new reading position.
    drag(locate(nodes, corner), -100, -45); nodes = tree()
    smaller = rect(locate(nodes, lens))
    assert smaller[:2] == before[:2] and size(smaller)[0] < size(before)[0]
    drag(locate(nodes, lens), -42, 35); nodes = tree()
    before = rect(locate(nodes, lens))
    assert before != smaller
    frame = screen()
    drag(locate(nodes, corner), 38, 26); nodes = tree()
    larger = rect(locate(nodes, lens))
    assert all(abs(a - b) <= 1 for a, b in zip(larger, (before[0], before[1], before[2] + 38, before[3] + 26))), (before, larger)
    # Compare the overlapping document pixels away from the center cross and controls.
    x, y, r, b = before
    region = (x + 12, y + 15, x + (r - x) // 2 - 26, b - 28)
    reference = frame.crop(region)
    diff = ImageStat.Stat(ImageChops.difference(reference, screen().crop(region))).mean[0]
    assert ImageStat.Stat(reference).stddev[0] > 3 and diff < 2.0, diff
    drag(locate(nodes, grip), 0, 19); nodes = tree()
    final = rect(locate(nodes, lens))
    assert final[:3] == larger[:3] and abs(final[3] - larger[3] - 19) <= 1

    for mode in modes[1:]:
        nodes = select(nodes, mode)
        assert size(rect(locate(nodes, grip))) == hit == size(rect(locate(nodes, "关闭放大区")))
        initial = rect(locate(nodes, panel))
        if args.side:
            book_left = rect(locate(nodes, "原创示例"))[0]
            assert size(initial)[0] > hit[0] and 0 < book_left - initial[2] <= 8, (initial, book_left)
        menu(nodes); adb("shell", "input", "keyevent", "KEYCODE_BACK"); nodes = tree()
        assert rect(locate(nodes, panel)) == initial
        dx, dy = (32, 0) if args.side else (0, 32 if mode == "顶部固定" else -32)
        drag(locate(nodes, grip), dx, dy); nodes = tree()
        changed = rect(locate(nodes, panel))
        w, h = size(initial); new_w, new_h = size(changed)
        assert abs(new_w - w - abs(dx)) <= 1 and abs(new_h - h - abs(dy)) <= 1, (initial, changed)
        drag(locate(nodes, grip), -dx, -dy); nodes = tree()
        assert rect(locate(nodes, panel)) == initial
    nodes = select(nodes, "悬浮")
    assert size(rect(locate(nodes, lens))) == size(final)
    tap(locate(nodes, "关闭放大镜")); nodes = tree(); tap(locate(nodes, "拖出放大镜")); nodes = tree()
    assert size(rect(locate(nodes, lens))) == size(final)
    tap(locate(nodes, "关闭放大镜"))
    print(f"PASS three modes, drag/cancel/reopen, {hit} hit boxes, fixed corner {before[:2]}, mean pixel difference {diff:.3f}")


if __name__ == "__main__":
    main()
