# SPDX-License-Identifier: GPL-3.0-or-later
"""Check the fixed magnifier on a long landscape Android viewport.

Open the bundled PDF at pages 2–3 with the magnifier closed and a fixed
top or bottom mode selected. With --mixed, open a four-page PDF named
side-mixed.pdf whose first page is 1:2 and next pages are 7:10, on page 1.
"""
import argparse
import io
import re
import subprocess
import time
import xml.etree.ElementTree as ET

from PIL import Image, ImageChops, ImageFilter, ImageStat


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("serial")
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--mixed", action="store_true")
    args = parser.parse_args()

    def adb(*command):
        return subprocess.check_output([args.adb, "-s", args.serial, *map(str, command)], timeout=20)

    def nodes():
        path = "/data/local/tmp/fold-side-test.xml"
        adb("shell", "uiautomator", "dump", path)
        return list(ET.fromstring(adb("exec-out", "cat", path)).iter("node"))

    def find(tree, description):
        return next(node for node in tree if node.get("content-desc", "").startswith(description))

    def bounds(node):
        return tuple(map(int, re.findall(r"-?\d+", node.attrib["bounds"])))

    def center(node):
        left, top, right, bottom = bounds(node)
        return (left + right) // 2, (top + bottom) // 2

    def tap(node):
        adb("shell", "input", "tap", *center(node))

    def sample(tree):
        return bounds(find(tree, "放大区域，按住后拖动"))

    def verify(tree, edge, body):
        book = bounds(find(tree, "原创示例"))
        output = bounds(find(tree, "固定放大区"))
        source = sample(tree)
        shot = Image.open(io.BytesIO(adb("exec-out", "screencap", "-p"))).convert("L")
        screen_width, screen_height = shot.size
        left, top, right, bottom = book
        ox, oy, ox2, oy2 = output
        sx, sy, sx2, sy2 = source
        midpoint = (left + right) // 2
        assert screen_width >= screen_height * 1.6
        assert (top, right, bottom) == (0, screen_width, screen_height), book
        assert (ox, oy, oy2) == (0, 0, screen_height), output
        assert 1 <= left - ox2 <= 5, (book, output)
        assert left <= sx < sx2 <= right and top <= sy < sy2 <= bottom
        assert (sx == left and sx2 <= midpoint) if edge == "left" else (sx2 == right and sx >= midpoint)
        assert (sy == top) if body == "top" else (sy2 == bottom)
        assert abs((ox2 - ox) / (sx2 - sx) - (oy2 - oy) / (sy2 - sy)) < .02
        region = shot.crop(source)
        shown = shot.crop(output).resize(region.size, Image.Resampling.BOX)
        interior = (8, 8, region.width - 8, region.height - 8)
        region, shown = [image.crop(interior).filter(ImageFilter.GaussianBlur(1)) for image in (region, shown)]
        contrast = ImageStat.Stat(region).stddev[0]
        difference = ImageStat.Stat(ImageChops.difference(region, shown)).mean[0]
        assert contrast > 5 and difference < contrast / 4, (contrast, difference)
        print(f"{edge} {body}: book {book}, display {output}, sample {source}, pixel difference {difference:.2f}")
        return book, output, source

    tree = nodes()
    if args.mixed:
        density = int(re.findall(rb"\d+", adb("shell", "wm", "density"))[-1]) / 160
        seam = max(1, int(2.5 * density + .5))
        assert "第 1 页" in find(tree, "side-mixed.pdf").get("content-desc", "")
        tap(find(tree, "拖出放大镜"))
        try:
            time.sleep(2)
            before = nodes()
            old_book = bounds(find(before, "side-mixed.pdf"))
            old_display = bounds(find(before, "固定放大区"))
            assert old_book[0] - old_display[2] == seam
            adb("shell", "input", "keyevent", "KEYCODE_VOLUME_DOWN")
            time.sleep(3)
            after = nodes()
            book = bounds(find(after, "side-mixed.pdf"))
            output = bounds(find(after, "固定放大区"))
            source = sample(after)
            assert "第 2–3 页" in find(after, "side-mixed.pdf").get("content-desc", "")
            assert book[0] < old_book[0] and book[0] - output[2] == seam, (old_book, old_display, book, output)
            assert source[0] == book[0] and source[2] <= (book[0] + book[2]) // 2
            adb("shell", "input", "keyevent", "KEYCODE_VOLUME_UP")
            time.sleep(3)
            restored = nodes()
            book = bounds(find(restored, "side-mixed.pdf"))
            output = bounds(find(restored, "固定放大区"))
            assert book == old_book and output == old_display, (book, output, old_book, old_display)
            print(f"Page aspect transition restored the display: {old_display} -> {bounds(find(after, '固定放大区'))} -> {output}.")
        finally:
            divider = find(nodes(), "分隔方块")
            x, y = center(divider)
            adb("shell", "input", "swipe", x, y, x, y, 900)
        return
    assert "第 2–3 页" in find(tree, "原创示例").get("content-desc", "")
    tap(find(tree, "拖出放大镜"))
    try:
        time.sleep(2)
        tree = nodes()
        book, output, initial = verify(tree, "left", "top")
        adb("shell", "input", "keyevent", "KEYCODE_VOLUME_DOWN")
        time.sleep(2)
        forward = nodes()
        assert "第 4–5 页" in find(forward, "原创示例").get("content-desc", "")
        verify(forward, "left", "top")
        adb("shell", "input", "keyevent", "KEYCODE_VOLUME_UP")
        time.sleep(2)
        backward = nodes()
        assert "第 2–3 页" in find(backward, "原创示例").get("content-desc", "")
        verify(backward, "right", "bottom")
        assert bounds(find(backward, "原创示例")) == book
        assert bounds(find(backward, "固定放大区")) == output
    finally:
        tree = nodes()
        divider = find(tree, "分隔方块")
        x, y = center(divider)
        adb("shell", "input", "swipe", x, y, x, y, 900)
    restored = nodes()
    assert bounds(find(restored, "原创示例")) == (0, 0, book[2], book[3])
    print("Side layout, sampled pixels, both turn directions and close passed.")


if __name__ == "__main__":
    main()
