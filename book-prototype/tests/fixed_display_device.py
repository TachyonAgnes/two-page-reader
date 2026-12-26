# SPDX-License-Identifier: GPL-3.0-or-later
"""Exercise a saved fixed split on Android. Open the bundled PDF on an interior
two-page spread with the magnifier closed and the desired top/bottom mode saved.
Run with Python, Pillow and adb. Optionally supply the expected body inset in px
for a known PDF section profile. The test also operates the divider and floating trackball.
"""
import argparse
import io
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image, ImageChops, ImageFilter, ImageStat


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("serial")
    parser.add_argument("placement", choices=("top", "bottom"))
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--body-inset", type=int)
    parser.add_argument("--screenshots", type=Path)
    parser.add_argument("--rotate", action="store_true", help="Exercise emulator rotation and restore its user-rotation setting")
    args = parser.parse_args()

    def adb(*command):
        return subprocess.check_output([args.adb, "-s", args.serial, *map(str, command)], timeout=15)

    def nodes():
        path = "/data/local/tmp/fold-fixed-display-test.xml"
        adb("shell", "uiautomator", "dump", path)
        return list(ET.fromstring(adb("exec-out", "cat", path)).iter("node"))

    def find(tree, prefix):
        return next(node for node in tree if node.get("content-desc", "").startswith(prefix))

    def bounds(node):
        return tuple(map(int, re.findall(r"-?\d+", node.attrib["bounds"])))

    def center(node):
        x, y, right, bottom = bounds(node)
        return (x + right) // 2, (y + bottom) // 2

    def tap(node):
        adb("shell", "input", "tap", *center(node))

    def drag(node, dx, dy, duration=280):
        x, y = center(node)
        adb("shell", "input", "swipe", x, y, x + dx, y + dy, duration)

    def close_split(tree):
        tap(find(tree, "关闭放大区"))

    density = int(re.findall(rb"\d+", adb("shell", "wm", "density"))[-1]) / 160
    seam = max(1, int(32 * density + .5))  # Paper band, excluding the touch slop.

    def move_ball_to(tree, destination):
        ball = find(tree, "阅读圆柄")
        x, y = center(ball)
        tap(ball)
        tap(ball)
        drag(ball, destination[0] - x, destination[1] - y)
        moved_tree = nodes()
        assert center(find(moved_tree, "阅读圆柄")) == destination
        return moved_tree

    tree = nodes()
    initial = find(tree, "原创示例").attrib["content-desc"]
    assert re.search(r"第 (2–3|4–5) 页", initial), "Start on demo spread 2–3 or 4–5"
    tap(find(tree, "拖出放大镜"))
    try:
        # Reopen from the saved mode; a live mode switch alone missed the original regression.
        close_split(nodes())
        tap(find(nodes(), "拖出放大镜"))
        find(nodes(), "固定放大区")
        for forward in (True, False):
            adb("shell", "input", "keyevent", "KEYCODE_VOLUME_DOWN" if forward else "KEYCODE_VOLUME_UP")
            tree = nodes()
            book = find(tree, "原创示例")
            assert (book.attrib["content-desc"] != initial) == forward, "Page turn did not settle"
            bx, by, br, bb = bounds(book)
            x, y, right, bottom = bounds(find(tree, "放大区域，按住后拖动"))
            dx, dy, dr, db = bounds(find(tree, "固定放大区"))
            screenshot = Image.open(io.BytesIO(adb("exec-out", "screencap", "-p")))
            if args.screenshots is not None:
                args.screenshots.mkdir(exist_ok=True, parents=True)
                name = f"fixed-{args.placement}-{'forward' if forward else 'back'}-body.png"
                screenshot.save(args.screenshots / name)
            frame = screenshot.convert("L")
            width, height = frame.size
            assert (bx, br, dx, dr) == (0, width, 0, width)
            assert (dy == 0 and db < by) if args.placement == "top" else (db == height and dy > bb)
            assert (by - db if args.placement == "top" else dy - bb) == seam
            band_middle = (by + db) // 2 if args.placement == "top" else (dy + bb) // 2
            for control in ("标记文字", "查看本书摘录", "放大镜模式，点按选择", "关闭放大区"):
                assert abs(center(find(tree, control))[1] - band_middle) <= 1, control
            assert abs(2 * (right - x) - width) <= 2 and abs(2 * (bottom - y) - (db - dy)) <= 2
            assert bx <= x < right <= br and by <= y < bottom <= bb
            assert (x == bx) if forward else (right == br)
            if forward:
                body_top = y
            if args.body_inset is not None:
                gap = y - by if forward else bb - bottom
                assert abs(gap - args.body_inset) <= 1, (gap, args.body_inset)

            region = frame.crop((x, y, right, bottom))
            display = frame.crop((dx, dy, dr, db)).resize(region.size, Image.Resampling.BOX)
            # Exclude the four corner strokes and binding shadow, then compare actual document ink.
            interior = (region.width // 16, 5, region.width * 15 // 16, region.height - 5)
            region, display = [img.crop(interior).filter(ImageFilter.GaussianBlur(1)) for img in (region, display)]
            contrast = ImageStat.Stat(region).stddev[0]
            difference = ImageStat.Stat(ImageChops.difference(region, display)).mean[0]
            assert contrast > 5 and difference < contrast / 4, (contrast, difference)
            print(f"{args.placement} {'forward' if forward else 'back'}: source {(x,y,right,bottom)}, "
                  f"display {(dx,dy,dr,db)}, mean grayscale difference {difference:.2f}")

        def move_reading_grip(dx, dy):
            drag(find(nodes(), "阅读圆柄"), dx, dy, 100)
            result = nodes()
            assert find(result, "原创示例").attrib["content-desc"] == initial
            return bounds(find(result, "放大区域，按住后拖动"))

        step = round(48 * density)
        # Horizontal commands align the indicated corner with that leaf's body edge.
        left = move_reading_grip(-step, 3)
        assert left[0] == bx and left[1] == y
        again = move_reading_grip(step, 3)
        assert again[2] == br and again[1] == body_top and again[1] < left[1]

        ball = find(nodes(), "阅读圆柄")
        gx, gy = center(ball)
        # An outward flick from the current right leaf turns a spread at any height.
        tap(ball)
        assert find(nodes(), "原创示例").attrib["content-desc"] == initial
        drag(find(nodes(), "阅读圆柄"), step, 3, 100)
        time.sleep(2)
        advanced = nodes()
        assert find(advanced, "原创示例").attrib["content-desc"] != initial
        drag(find(advanced, "阅读圆柄"), -step, 3, 100)
        time.sleep(2)
        returned = nodes()
        assert find(returned, "原创示例").attrib["content-desc"] == initial
        move_reading_grip(-step, 3)
        again = move_reading_grip(step, 3)
        # Release direction and dead zone decide the change, independently of speed.
        slow = nodes()
        drag(find(slow, "阅读圆柄"), -step, 0, 900)
        assert bounds(find(nodes(), "放大区域，按住后拖动")) == left
        assert move_reading_grip(step, 3) == again
        diagonal = nodes()
        drag(find(diagonal, "阅读圆柄"), -step, round(step * .95), 100)
        assert bounds(find(nodes(), "放大区域，按住后拖动"))[0] == again[0]

        def right_marker_y():
            # The demo leaves the outer paper margin empty. Read the dashed top-right corner
            # without opening the UI inspector while the same finger remains on the control.
            shot = Image.open(io.BytesIO(adb("exec-out", "screencap", "-p"))).convert("RGB")
            pixels = shot.load()
            colors = {(25, 28, 32), (236, 238, 241)}
            for row in range(by, bb):
                run = range(br - round(11 * density), br - round(2 * density))
                if sum(pixels[col, row] in colors for col in run) >= 3:
                    return row
            raise AssertionError("No right source marker visible")

        def finger(action, offset=0):
            adb("shell", "input", "motionevent", action, gx, gy + offset)

        offset = round(12 * density)
        start_y = right_marker_y()
        finger("DOWN")
        try:
            time.sleep(.20)
            finger("MOVE", offset)
            time.sleep(.65)
            first_y = right_marker_y()
            time.sleep(.65)
            second_y = right_marker_y()
            assert start_y < first_y < second_y, (start_y, first_y, second_y)
            finger("MOVE")
            centered_y = right_marker_y()
            time.sleep(.35)
            assert right_marker_y() == centered_y
            finger("MOVE", -offset)
            time.sleep(.42)
            up_y = right_marker_y()
            time.sleep(.42)
            last_y = right_marker_y()
            assert centered_y > up_y > last_y, (centered_y, up_y, last_y)
        finally:
            finger("UP", -offset)
        released_y = right_marker_y()
        time.sleep(.35)
        assert right_marker_y() == released_y
        print(f"Held deflection moved the marker {start_y} -> {first_y} -> {second_y} px; "
              f"reversed {centered_y} -> {up_y} -> {last_y}. Centering and release stopped it.")

        tree = nodes()
        marker = bounds(find(tree, "放大区域，按住后拖动"))
        custom = (round(width * (.24 if gx > width / 2 else .78)), round(height * .69))
        tree = move_ball_to(tree, custom)
        assert bounds(find(tree, "放大区域，按住后拖动")) == marker
        assert find(tree, "原创示例").attrib["content-desc"] == initial

        if args.rotate:
            old_rotation = adb("shell", "wm", "user-rotation").decode().strip().split()
            try:
                for rotation in (0, 1):
                    adb("shell", "wm", "user-rotation", "lock", rotation)
                    rotated = nodes()
                    rw = bounds(find(rotated, "固定放大区"))[2]
                    if rw != width:
                        rx, _, rr, _ = bounds(find(rotated, "放大区域，按住后拖动"))
                        assert rr == rw and abs(2 * (rr - rx) - rw) <= 2
                        rgx, rgy = center(find(rotated, "阅读圆柄"))
                        assert 0 < rgx < rw and 0 < rgy < width
                        print(f"Rotation retained the selected right edge at {rr} of {rw} px.")
                        break
                else:
                    raise AssertionError("Enable system orientation in the reader and use a rotatable emulator")
            finally:
                adb("shell", "wm", "user-rotation", *old_rotation)
            restored = nodes()
            assert bounds(find(restored, "放大区域，按住后拖动"))[2] == width
            assert center(find(restored, "阅读圆柄")) == custom

        # The book follows the seam when resizing, and choosing the other edge keeps its height.
        h = db - dy
        grow = -round(24 * density) if h > 135 * density else round(24 * density)
        edge = 1 if args.placement == "top" else -1
        drag(find(nodes(), "放大镜模式，点按选择"), 0, edge * grow)
        resized = nodes()
        _, top, _, end = bounds(find(resized, "固定放大区"))
        assert abs(end - top - h - grow) <= 1
        assert center(find(resized, "阅读圆柄")) == custom
        _, book_top, _, book_bottom = bounds(find(resized, "原创示例"))
        assert (book_top - end if edge == 1 else top - book_bottom) == seam
        tap(find(resized, "放大镜模式，点按选择"))
        tap(next(n for n in nodes() if n.get("text") == ("底部固定" if edge == 1 else "顶部固定")))
        switched = nodes()
        _, opposite_top, _, opposite_end = bounds(find(switched, "固定放大区"))
        assert (opposite_end == height) if edge == 1 else (opposite_top == 0)
        assert opposite_end - opposite_top == end - top
        assert center(find(switched, "阅读圆柄")) == custom
        close_split(switched)
        tap(find(nodes(), "拖出放大镜"))
        reopened = nodes()
        assert bounds(find(reopened, "固定放大区")) == (0, opposite_top, width, opposite_end)
        assert center(find(reopened, "阅读圆柄")) == custom
        tap(find(reopened, "放大镜模式，点按选择"))
        tap(next(n for n in nodes() if n.get("text") == ("顶部固定" if edge == 1 else "底部固定")))
        drag(find(nodes(), "放大镜模式，点按选择"), 0, -edge * grow)
        restored = nodes()
        assert bounds(find(restored, "固定放大区")) == (dx, dy, dr, db)
        move_ball_to(restored, (gx, gy))
        print(f"Seam {seam} px. Trackball stayed at {custom} through resize, edge switch and reopen.")
    finally:
        tree = nodes()
        if any(n.get("content-desc", "").startswith("关闭放大区") for n in tree):
            close_split(tree)


if __name__ == "__main__":
    main()
