# SPDX-License-Identifier: GPL-3.0-or-later
"""Exercise direct magnifier controls on an open book in an Android emulator."""
import argparse
import io
import pathlib
import re
import subprocess
import time
import xml.etree.ElementTree as ET

from PIL import Image, ImageChops, ImageStat


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("serial")
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--side", action="store_true", help="Two-page reading on a long landscape screen")
    parser.add_argument("--marker", choices=["single", "dual"], help="Exercise direct marker input and paired trackball input on the demo PDF")
    parser.add_argument("--optics", action="store_true", help="Compare floating and fixed optics on a single page with a unique, textured grid (requires OpenCV and NumPy)")
    parser.add_argument("--zoom", action="store_true", help="Test physical pinch zoom and compare the output to a textured PDF page")
    parser.add_argument("--edges", action="store_true", help="Exercise floating lens movement and controls at each screen edge")
    parser.add_argument("--edge-only", choices=["left", "right", "top", "bottom"], help="Run one edge case")
    args = parser.parse_args()

    def adb(*command):
        return subprocess.check_output([args.adb, "-s", args.serial, *map(str, command)], timeout=20)

    def tree():
        path = "/data/local/tmp/fold-lens-controls.xml"
        for _ in range(5):
            if b"dumped to" in adb("shell", "uiautomator", "dump", path):
                return list(ET.fromstring(adb("exec-out", "cat", path)).iter("node"))
            time.sleep(.5)
        raise RuntimeError("The device did not provide its current accessibility tree")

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
    if args.edges:
        screen_width, screen_height = screen().size
        if any(n.get("content-desc", "").startswith("拖出放大镜") for n in nodes):
            tap(locate(nodes, "拖出放大镜")); nodes = tree()
        nodes = select(nodes, "悬浮")
        initial = rect(locate(nodes, lens))
        lens_width, lens_height = size(initial)
        assert initial[0] > 0 and initial[1] > 0 and initial[2] < screen_width and initial[3] < screen_height
        results = {}
        for edge in ((args.edge_only,) if args.edge_only else ("left", "right", "top", "bottom")):
            x, y = center(locate(nodes, lens))
            dx, dy = min(60, lens_width // 4), min(60, lens_height // 4)
            start, end = {
                "left": ((x + dx, y), (1, y)),
                "right": ((x - dx, y), (screen_width - 2, y)),
                "top": ((x, y + dy), (x, 1)),
                "bottom": ((x, y - dy), (x, screen_height - 2)),
            }[edge]
            adb("shell", "input", "swipe", *start, *end, 450)
            nodes = tree()
            box = rect(locate(nodes, lens))
            if edge == "left":
                assert box[0] == 0 and abs(box[2] - lens_width / 2) <= 3, box
            elif edge == "right":
                assert box[2] == screen_width and abs(box[0] - (screen_width - lens_width / 2)) <= 3, box
            elif edge == "top":
                assert box[1] == 0 and abs(box[3] - lens_height / 2) <= 3, box
            else:
                assert box[3] == screen_height and abs(box[1] - (screen_height - lens_height / 2)) <= 3, box
            controls = [rect(locate(nodes, label)) for label in (grip, corner, "关闭放大镜")]
            for i, a in enumerate(controls):
                assert 0 <= a[0] < a[2] <= screen_width and 0 <= a[1] < a[3] <= screen_height, (edge, controls)
                for b in controls[i + 1:]:
                    assert a[2] <= b[0] or b[2] <= a[0] or a[3] <= b[1] or b[3] <= a[1], (edge, controls)
            menu(nodes); adb("shell", "input", "keyevent", "KEYCODE_BACK"); nodes = tree()
            if edge == "left":
                drag(locate(nodes, corner), -30, -20); nodes = tree()
            tap(locate(nodes, "关闭放大镜")); nodes = tree()
            tap(locate(nodes, "拖出放大镜")); nodes = tree()
            if edge == "left":
                assert size(rect(locate(nodes, lens))) == (lens_width - 30, lens_height - 20)
                drag(locate(nodes, corner), 30, 20); nodes = tree()
            assert size(rect(locate(nodes, lens))) == (lens_width, lens_height)
            results[edge] = box
        tap(locate(nodes, "关闭放大镜"))
        print("PASS floating lens edge positions, visible controls, mode menu and reopen:", results)
        return
    if args.optics or args.zoom:
        import cv2
        import numpy as np

        def match(ref, output, source):
            # Recover the source of several separate pieces of ink, independently of the renderer.
            w, h = output.size
            l, t, r, b = source
            sx, sy = (r - l) / w, (b - t) / h
            offsets = []
            for fx, fy in ((.15, .2), (.63, .2), (.2, .6), (.62, .58)):
                x, y = round(fx * w), round(fy * h)
                pw, ph = round(w * .18), round(h * .22)
                tile = np.asarray(output.crop((x, y, x + pw, y + ph)).resize(
                    (max(1, round(pw * sx)), max(1, round(ph * sy))), Image.Resampling.BOX))
                if tile.std() < 10:
                    continue
                ex, ey = l + x * sx, t + y * sy
                search_x, search_y = max(0, int(ex) - 6), max(0, int(ey) - 6)
                search = ref[search_y:round(ey) + tile.shape[0] + 7, search_x:round(ex) + tile.shape[1] + 7]
                _, score, _, pos = cv2.minMaxLoc(cv2.matchTemplate(search, tile, cv2.TM_CCOEFF_NORMED))
                dx, dy = search_x + pos[0] - ex, search_y + pos[1] - ey
                assert score >= .78 and max(abs(dx), abs(dy)) <= 2, (round(score, 2), dx, dy, source)
                offsets.append(max(abs(dx), abs(dy)))
            assert len(offsets) >= 2, "Use a PDF with identifiable detail throughout the source"
            return round(max(offsets), 2)

        def floating(ref, nodes):
            l, t, r, b = rect(locate(nodes, lens))
            half_x, half_y = (r - l) / 4, (b - t) / 4
            return match(ref, screen().crop((l,t,r,b)), (l + half_x, t + half_y, r - half_x, b - half_y))

        if args.zoom:
            if any(n.get("content-desc", "").startswith("关闭放大镜") for n in nodes):
                tap(locate(nodes, "关闭放大镜")); nodes = tree()
            reference = np.asarray(screen())
            tap(locate(nodes, "拖出放大镜")); nodes = select(tree(), "悬浮")
            frame = rect(locate(nodes, lens))
            script = pathlib.Path(__file__).resolve().parent.parent / "test-pinch-device.ps1"
            subprocess.run(["powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File",
                            str(script), "-Serial", args.serial, "-Adb", args.adb], check=True, timeout=90)
            l, t, r, b = frame
            errors = {}
            for zoom in (1, 2, 3, 4):
                raw = adb("exec-out", "cat", f"/data/local/tmp/foldreader-zoom-{zoom}.png")
                output = Image.open(io.BytesIO(raw)).convert("L").crop(frame)
                cx, cy = (l + r) / 2, (t + b) / 2
                half_x, half_y = (r - l) / (2 * zoom), (b - t) / (2 * zoom)
                errors[zoom] = match(reference, output, (cx - half_x, cy - half_y, cx + half_x, cy + half_y))
            tap(locate(tree(), "关闭放大镜"))
            print("PASS pinch zoom pixel alignment at 1x, 2x, 3x and 4x (px):", errors)
            return

        if any(n.get("content-desc", "").startswith("拖出放大镜") for n in nodes):
            tap(locate(nodes, "拖出放大镜")); nodes = tree()
        nodes = select(nodes, "悬浮")
        tap(locate(nodes, "关闭放大镜")); nodes = tree()
        reference = np.asarray(screen())
        tap(locate(nodes, "拖出放大镜")); nodes = tree()
        errors = [floating(reference, nodes)]
        drag(locate(nodes, corner), 75, 38); nodes = tree()
        errors.append(floating(reference, nodes))
        glass = locate(nodes, lens)
        drag(glass, 0, 5 - center(glass)[1]); nodes = tree()
        errors.append(floating(reference, nodes))
        for mode in modes[1:]:
            nodes = select(nodes, mode)
            shot = screen()
            source = rect(locate(nodes, "放大区域，按住后拖动"))
            errors.append(match(np.asarray(shot), shot.crop(rect(locate(nodes, panel))), source))
            # Keep holding the divider while comparing the cached book to the moving display.
            gx, gy = center(locate(nodes, grip))
            offset = 100 if mode == "顶部固定" else -100
            adb("shell", "input", "motionevent", "DOWN", gx, gy)
            try:
                adb("shell", "input", "motionevent", "MOVE", gx, gy + offset)
                nodes = tree()
                shot = screen()
                source = rect(locate(nodes, "放大区域，按住后拖动"))
                errors.append(match(np.asarray(shot), shot.crop(rect(locate(nodes, panel))), source))
            finally:
                adb("shell", "input", "motionevent", "UP", gx, gy + offset)
        tap(locate(nodes, "关闭放大区"))
        print("PASS source mapping at open, corner resize, screen edge and fixed panels during/after resizing (px):", errors)
        return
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
    # At 2x, when the glass center moves by D the same ink moves by -D on screen.
    x, y, r, b = before
    candidates = []
    for top in range(y + 24, b - 52, 18):
        for left in range(x + 24, r - 52, 18):
            region = (left, top, left + 32, top + 32)
            cx, cy = (x + r) / 2, (y + b) / 2
            if any(left - 20 <= rx <= left + 52 and top - 20 <= ry <= top + 52
                   for rx, ry in ((cx, cy), (cx + 38, cy + 26))):
                continue
            patch = frame.crop(region)
            candidates.append((ImageStat.Stat(patch).stddev[0], region, patch))
    contrast, region, reference = max(candidates, key=lambda item: item[0])
    translated = tuple(value - (19 if i % 2 == 0 else 13) for i, value in enumerate(region))
    diff = ImageStat.Stat(ImageChops.difference(reference, screen().crop(translated))).mean[0]
    assert contrast > 3 and diff < 2.0, (contrast, diff, region)
    drag(locate(nodes, grip), 0, 19); nodes = tree()
    final = rect(locate(nodes, lens))
    assert final[:3] == larger[:3] and abs(final[3] - larger[3] - 19) <= 1

    for mode in modes[1:]:
        nodes = select(nodes, mode)
        assert size(rect(locate(nodes, grip))) == hit == size(rect(locate(nodes, "关闭放大区")))
        initial = rect(locate(nodes, panel))
        if args.side:
            book_left = rect(locate(nodes, "原创示例"))[0]
            density = int(re.findall(rb"\d+", adb("shell", "wm", "density"))[-1]) / 160
            assert size(initial)[0] > hit[0] and book_left - initial[2] == int(32 * density + .5), (initial, book_left)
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
