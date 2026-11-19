// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import java.util.ArrayList;
import java.util.List;

/** Page breaks use whole laid-out lines; offsets allow reflow without losing the reading place. */
final class ReflowPages {
    private ReflowPages() { }
    static int[] lineStarts(int[] tops, int height) {
        if (tops.length < 2 || height < 1) throw new IllegalArgumentException("Invalid line layout");
        List<Integer> result = new ArrayList<>(); int line = 0, count = tops.length - 1;
        while (line < count) {
            result.add(line); int end = line + 1;
            while (end < count && tops[end + 1] - tops[line] <= height) end++;
            line = end;
        }
        int[] starts = new int[result.size()]; for (int i = 0; i < starts.length; i++) starts[i] = result.get(i); return starts;
    }
    static int pageForOffset(int[] offsets, int offset) {
        if (offsets.length == 0) return 0;
        int low = 0, high = offsets.length - 1;
        while (low < high) { int middle = (low + high + 1) >>> 1; if (offsets[middle] <= offset) low = middle; else high = middle - 1; }
        return low;
    }
}
