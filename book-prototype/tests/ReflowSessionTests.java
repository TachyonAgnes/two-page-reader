// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.text.StaticLayout;
import android.text.TextPaint;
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
            int[] pages = session.configure(100, 40, 12, 5, 0xffeeeeee, 0xff222222, "serif", 1.35f, () -> true);
            yes(Arrays.equals(pages, new int[] {0,6,12}));
            yes(session.configure(100, 40, 12, 5, 0xffeeeeee, 0xff222222, "serif", 1.35f, () -> true) == pages);
            yes(TextPaint.last.typeface.family.equals("serif") && StaticLayout.Builder.spacing == 1.35f);
            yes(session.configure(100, 40, 12, 5, 0xfff5ebd6, 0xff594231, "serif", 1.35f, () -> true) == pages);
            yes(TextPaint.last.color == 0xff594231);
            Bitmap first = session.render(0, 100, 40, () -> true);
            yes(first.width == 100 && first.height == 40 && first.color == 0xfff5ebd6);
            yes(Canvas.last.top == 5 && Canvas.last.bottom == 35 && Canvas.last.translateY == 5);
            first.recycle();
            Bitmap last = session.render(2, 200, 80, () -> true);
            yes(Canvas.last.scaleX == 2 && Canvas.last.scaleY == 2 && Canvas.last.bottom == 15 && Canvas.last.translateY == -55);
            last.recycle();
            MagnifierTile region = new MagnifierTile(2, 1200, 480, 384, 384);
            Bitmap detail = session.renderTile(region, () -> true);
            yes(detail.width == 384 && detail.height == 96 && detail.color == 0xfff5ebd6);
            yes(Canvas.last.scaleX == 12 && Canvas.last.scaleY == 12 && Canvas.last.tileX == -384 && Canvas.last.tileY == -384);
            yes(Canvas.last.bottom == 15 && Canvas.last.translateY == -55); detail.recycle();
            int[] smaller = session.configure(100, 30, 12, 5, 0xffeeeeee, 0xff222222, "sans-serif", 1.65f, () -> true);
            yes(Arrays.equals(smaller, new int[] {0,4,8,12}) && ReflowPages.pageForOffset(smaller, 6) == 1);
            yes(TextPaint.last.typeface.family.equals("sans-serif") && StaticLayout.Builder.spacing == 1.65f);
            final int[] calls = {0}; boolean cancelled = false;
            try { session.render(0, 100, 30, () -> calls[0]++ == 0); } catch (InterruptedIOException expected) { cancelled=true; }
            yes(cancelled && Bitmap.last.recycled);
        }
        yes(!file.exists());
        System.out.println("PASS " + checks + " reflow session, clipping, resize and ownership checks with fake platform");
    }
}
