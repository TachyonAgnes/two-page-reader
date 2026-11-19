// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import java.io.File;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

/** Actual session control flow with a simple fake Android layout and canvas. */
public final class ReflowSessionTests {
    private static int checks;
    private static void yes(boolean condition) { checks++; if (!condition) throw new AssertionError("session check " + checks); }
    public static void main(String[] args) throws Exception {
        File file = Files.createTempFile("fold-session", ".txt").toFile();
        Files.write(file.toPath(), "a\nb\nc\nd\ne\nf\ng".getBytes(StandardCharsets.UTF_8));
        try (ReflowSession session = new ReflowSession(file, DocumentFormat.TEXT, () -> true)) {
            int[] pages = session.configure(100, 40, 12, 5, 0xffeeeeee, 0xff222222, () -> true);
            yes(Arrays.equals(pages, new int[] {0,6,12}));
            yes(session.configure(100, 40, 12, 5, 0xffeeeeee, 0xff222222, () -> true) == pages);
            Bitmap first = session.render(0, 100, 40, () -> true);
            yes(first.width == 100 && first.height == 40 && first.color == 0xffeeeeee);
            yes(Canvas.last.top == 5 && Canvas.last.bottom == 35 && Canvas.last.translateY == 5);
            first.recycle();
            Bitmap last = session.render(2, 200, 80, () -> true);
            yes(Canvas.last.scaleX == 2 && Canvas.last.scaleY == 2 && Canvas.last.bottom == 15 && Canvas.last.translateY == -55);
            last.recycle();
            int[] smaller = session.configure(100, 30, 12, 5, 0xffeeeeee, 0xff222222, () -> true);
            yes(Arrays.equals(smaller, new int[] {0,4,8,12}) && ReflowPages.pageForOffset(smaller, 6) == 1);
            final int[] calls = {0}; boolean cancelled = false;
            try { session.render(0, 100, 30, () -> calls[0]++ == 0); } catch (InterruptedIOException expected) { cancelled=true; }
            yes(cancelled && Bitmap.last.recycled);
        }
        yes(!file.exists());
        System.out.println("PASS " + checks + " reflow session, clipping, resize and ownership checks with fake platform");
    }
}
