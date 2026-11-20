# SPDX-License-Identifier: GPL-3.0-or-later
"""Exercise a saved fixed split on Android. Open the bundled PDF on an interior
two-page spread with the magnifier closed and the desired top/bottom mode saved.
Run with Python, Pillow and adb. Optionally supply the expected body inset in px
for a known PDF section profile (e.g. 78 at 1240×1124 with the default split).
"""
import argparse
import io
import re
import subprocess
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

    def tap(node):
        x, y, right, bottom = bounds(node)
        adb("shell", "input", "tap", (x + right) // 2, (y + bottom) // 2)

    tree = nodes()
    initial = find(tree, "原创示例").attrib["content-desc"]
    assert re.search(r"第 (2–3|4–5) 页", initial), "Start on demo spread 2–3 or 4–5"
    tap(find(tree, "拖出放大镜"))
    try:
        # Reopen from the saved mode; a live mode switch alone missed the original regression.
        tap(find(nodes(), "关闭放大镜"))
        tap(find(nodes(), "拖出放大镜"))
        find(nodes(), "固定放大区")
        for forward in (True, False):
            adb("shell", "input", "keyevent", "KEYCODE_VOLUME_DOWN" if forward else "KEYCODE_VOLUME_UP")
            tree = nodes()
            book = find(tree, "原创示例")
            assert (book.attrib["content-desc"] != initial) == forward, "Page turn did not settle"
            bx, by, br, bb = bounds(book)
            x, y, right, bottom = bounds(find(tree, "放大区域，拖动"))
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
            assert abs(2 * (right - x) - width) <= 2 and abs(2 * (bottom - y) - (db - dy)) <= 2
            assert bx <= x < right <= br and by <= y < bottom <= bb
            assert (x == bx) if forward else (right == br)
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
    finally:
        tree = nodes()
        close = next((n for n in tree if n.get("content-desc") == "关闭放大镜"), None)
        if close is not None:
            tap(close)


if __name__ == "__main__":
    main()
