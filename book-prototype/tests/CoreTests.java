package io.github.tachyonagnes.foldreader;

public final class CoreTests {
    private static int assertions;
    private static void eq(int expected, int actual) {
        assertions++;
        if (expected != actual) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
    private static void yes(boolean condition) {
        assertions++;
        if (!condition) throw new AssertionError("Condition was false");
    }
    private static void near(float expected, float actual) {
        assertions++;
        if (Math.abs(expected - actual) > .01f) throw new AssertionError(expected + " != " + actual);
    }
    public static void main(String[] args) throws Exception {
        SpreadState s = new SpreadState(8, true);
        eq(-1, s.leftPage()); eq(0, s.rightPage()); yes(!s.begin(-1));
        yes(s.begin(1)); s.settle(true);
        eq(1, s.leftPage()); eq(2, s.rightPage());
        yes(s.begin(1)); eq(2, s.frontPage()); eq(3, s.backPage());
        eq(1, s.underLeftPage()); eq(4, s.underRightPage());
        s.setProgress(.35f); s.settle(false);
        eq(1, s.leftPage()); yes(!s.turning); near(0, s.progress);
        yes(s.begin(1)); yes(!s.begin(1)); s.settle(true); s.settle(true);
        eq(3, s.leftPage()); eq(4, s.rightPage());
        yes(s.begin(-1)); eq(3, s.frontPage()); eq(2, s.backPage());
        eq(1, s.underLeftPage()); eq(4, s.underRightPage()); s.settle(true);
        eq(1, s.leftPage());
        yes(s.begin(1)); s.setProgress(.9f); s.cancel(); eq(1, s.leftPage());
        s.jumpTo(7); eq(7, s.leftPage()); eq(-1, s.rightPage()); yes(!s.begin(1));
        s.jumpTo(999); eq(7, s.leftPage()); s.jumpTo(-5); eq(0, s.rightPage());
        s.jumpTo(4); s.setSinglePage(true); eq(4, s.leftPage()); eq(-1, s.rightPage());
        yes(s.begin(1)); s.settle(true); eq(5, s.leftPage());
        s.setSinglePage(false); eq(5, s.leftPage()); eq(6, s.rightPage());
        s.setCoverAlone(false); eq(4, s.leftPage()); eq(5, s.rightPage());
        SpreadState one = new SpreadState(1, true);
        eq(-1, one.leftPage()); eq(0, one.rightPage()); yes(!one.begin(1));
        one.setSinglePage(true); eq(0, one.leftPage()); yes(!one.begin(-1));
        SpreadState odd = new SpreadState(5, false);
        odd.jumpTo(4); eq(4, odd.leftPage()); eq(-1, odd.rightPage());
        boolean rejected = false;
        try { new SpreadState(0, true); } catch (IllegalArgumentException expected) { rejected = true; }
        yes(rejected);
        for (int direction : new int[] {1, -1}) {
            float[] start = TurnGeometry.mesh(0, direction, 100, 160, 16, 4);
            float[] end = TurnGeometry.mesh(1, direction, 100, 160, 16, 4);
            near(0, start[0]); near(0, end[0]);
            near(direction * 100, start[32]); near(-direction * 100, end[32]);
            near(0, start[1]); near(160, start[start.length - 1]);
            for (float p : new float[] {0, .25f, .5f, .75f, 1}) {
                float[] mesh = TurnGeometry.mesh(p, direction, 100, 160, 16, 4);
                for (float v : mesh) yes(Float.isFinite(v));
                for (int row = 0; row <= 4; row++) near(0, mesh[row * 17 * 2]);
            }
        }
        float[] forward = TurnGeometry.mesh(.4f, 1, 100, 160, 16, 4);
        float[] reverse = TurnGeometry.mesh(.4f, -1, 100, 160, 16, 4);
        yes(Math.abs(forward[1 + 32]) > .1f); // Perspective deforms outer top edge.
        for (int i = 0; i < forward.length; i += 2) {
            near(forward[i], -reverse[i]); near(forward[i + 1], reverse[i + 1]);
        }
        yes(!TurnGeometry.backVisible(.4f)); yes(TurnGeometry.backVisible(.6f));
        java.io.File directory = java.nio.file.Files.createTempDirectory("fold-reader-test").toFile();
        try {
            byte[] firstBytes = new byte[] {1, 2, 3};
            java.io.File first = DocumentFiles.copy(new java.io.ByteArrayInputStream(firstBytes), directory, () -> true);
            java.io.File second = DocumentFiles.copy(new java.io.ByteArrayInputStream(new byte[] {4, 5}), directory, () -> true);
            yes(!first.equals(second));
            yes(java.util.Arrays.equals(firstBytes, java.nio.file.Files.readAllBytes(first.toPath())));
            eq(2, java.nio.file.Files.readAllBytes(second.toPath()).length);
            boolean cancelled = false;
            try { DocumentFiles.copy(new java.io.ByteArrayInputStream(firstBytes), directory, () -> false); }
            catch (java.io.InterruptedIOException expected) { cancelled = true; }
            yes(cancelled); eq(2, directory.list().length);
            java.io.InputStream broken = new java.io.InputStream() {
                @Override public int read() throws java.io.IOException { throw new java.io.IOException("test failure"); }
            };
            try { DocumentFiles.copy(broken, directory, () -> true); throw new AssertionError("Expected failure"); }
            catch (java.io.IOException expected) { }
            eq(2, directory.list().length);
        } finally {
            for (java.io.File item : directory.listFiles()) item.delete();
            directory.delete();
        }
        cropAndLayoutTests();
        dragTests();
        System.out.println("PASS: " + assertions + " page-state, geometry, document-copy, crop/layout and drag assertions");
    }
    private static void dragTests() {
        // All four start-side/direction combinations keep the real sheet faces and navigate one spread.
        for (float startX : new float[] {250, 750}) for (int direction : new int[] {-1, 1}) {
            SpreadState state = new SpreadState(8, true); state.jumpTo(3); // Visible pages 4–5.
            TurnDrag drag = new TurnDrag(startX, 1000, 500, 8);
            drag.update(-direction * 4, 0); eq(0, drag.direction); near(0, drag.progress);
            drag.update(-direction * 160, 5); eq(direction, drag.direction); yes(state.begin(drag.direction));
            eq(direction == 1 ? 4 : 3, state.frontPage()); eq(direction == 1 ? 5 : 2, state.backPage());
            boolean shortcut = (startX >= 500 ? 1 : -1) != direction;
            near(shortcut ? .32f : .16f, drag.progress);
            yes(drag.shouldComplete(0, 1) == shortcut);
            drag.update(-direction * 320, 5); state.setProgress(drag.progress);
            yes(drag.shouldComplete(0, 1)); state.settle(drag.shouldComplete(0, 1));
            eq(direction == 1 ? 5 : 1, state.leftPage());
        }
        TurnDrag reversal = new TurnDrag(750, 1000, 500, 8);
        reversal.update(160, 0); eq(-1, reversal.direction);
        reversal.update(-40, 0); eq(-1, reversal.direction); near(0, reversal.progress);
        yes(!reversal.shouldComplete(-2000, 1)); // Dragging back cancels; it must not become a forward turn.
        TurnDrag vertical = new TurnDrag(750, 1000, 500, 8);
        vertical.update(5, 20); yes(vertical.cancelled); vertical.update(-400, 20); eq(0, vertical.direction);
        TurnDrag flick = new TurnDrag(750, 1000, 500, 8);
        flick.update(40, 0); yes(flick.shouldComplete(1000, 1)); yes(!flick.shouldComplete(-1000, 1));
        SpreadState first = new SpreadState(8, true);
        TurnDrag boundary = new TurnDrag(750, 1000, 500, 8); boundary.update(200, 0);
        yes(!first.begin(boundary.direction)); eq(0, first.rightPage());
        first.jumpTo(7); boundary = new TurnDrag(250, 1000, 500, 8); boundary.update(-200, 0);
        yes(!first.begin(boundary.direction)); eq(7, first.leftPage());
    }
    private static void cropAndLayoutTests() {
        int w = 100, h = 200;
        int[] pixels = new int[w * h]; java.util.Arrays.fill(pixels, 0xffffffff);
        PageLayout.Bounds blank = PageLayout.detect(pixels, w, h);
        near(0, blank.left); near(1, blank.bottom);
        for (int y = 40; y < 160; y++) for (int x = 20; x < 80; x++) pixels[y * w + x] = 0xff202020;
        PageLayout.Bounds text = PageLayout.detect(pixels, w, h);
        near(.17f, text.left); near(.185f, text.top); near(.83f, text.right); near(.815f, text.bottom);
        pixels[195 * w + 50] = 0xff999999; // Separate page number, never ignored as noise.
        pixels[100 * w + 1] = 0xfffafafa; // Faint edge annotation.
        PageLayout.Bounds notes = PageLayout.detect(pixels, w, h);
        near(0, notes.left); near(.995f, notes.bottom);
        java.util.Arrays.fill(pixels, 0xfff4eedc); // Yellow/scanned paper: conservative full-page fallback.
        PageLayout.Bounds tinted = PageLayout.detect(pixels, w, h);
        near(0, tinted.top); near(1, tinted.right);
        java.util.Arrays.fill(pixels, 0xffffffff); pixels[100 * w + 50] = 0xff222222;
        PageLayout.Bounds sparse = PageLayout.detect(pixels, w, h);
        near(.3f, sparse.left); near(.7f, sparse.right); // Do not enlarge a tiny mark to fill the screen.
        PageLayout.Settings manual = new PageLayout.Settings(2, .75f, .1f, .2f, .05f, .15f);
        PageLayout.Bounds cut = manual.bounds(PageLayout.FULL);
        near(.1f, cut.left); near(.85f, cut.bottom);
        PageLayout.Settings original = new PageLayout.Settings(0, 0, .1f, .1f, .1f, .1f);
        near(0, original.bounds(text).left); near(1, original.bounds(text).right);
        near(text.left, PageLayout.defaults().bounds(text).left);
        for (float bad : new float[] {Float.NaN, Float.POSITIVE_INFINITY, -.1f, .5f}) {
            boolean rejected = false;
            try { new PageLayout.Settings(2, 0, bad, 0, 0, 0); } catch (IllegalArgumentException expected) { rejected = true; }
            yes(rejected);
        }
        for (float bad : new float[] {Float.NaN, -1, .01f, 5}) {
            boolean rejected = false;
            try { new PageLayout.Settings(1, bad, 0, 0, 0, 0); } catch (IllegalArgumentException expected) { rejected = true; }
            yes(rejected);
        }
        float[] portrait = PageLayout.leaf(1800, 2400, false, 0);
        near(900, portrait[0]); near(2400, portrait[1]);
        float[] landscape = PageLayout.leaf(2400, 1800, false, 0);
        near(1200, landscape[0]); near(1800, landscape[1]);
        float[] single = PageLayout.leaf(900, 2400, true, 0);
        near(900, single[0]); near(2400, single[1]);
        float[] custom = PageLayout.leaf(2400, 1800, false, .5f);
        near(900, custom[0]); near(1800, custom[1]);
        yes(!PageLayout.orientationKey(1800, 2400).equals(PageLayout.orientationKey(2400, 1800)));
        for (float ratio : new float[] {.15f, .5f, 1, 4}) {
            float[] leaf = PageLayout.leaf(4000, 6000, false, ratio);
            int[] raster = PageLayout.raster(leaf[0], leaf[1]);
            yes(raster[0] > 0 && raster[0] <= 1200 && raster[1] > 0 && raster[1] <= 1800);
            near(ratio, raster[0] / (float) raster[1]);
        }
        java.util.Arrays.fill(pixels, 0xffffffff);
        pixels[0] = 0xff111111; pixels[pixels.length - 1] = 0xffeeeeee;
        PageLayout.Bounds edge = PageLayout.detect(pixels, w, h);
        near(0, edge.left); near(0, edge.top); near(1, edge.right); near(1, edge.bottom);
        // The selected content must fit both screen orientations and extreme custom aspect ratios.
        for (int[] viewport : new int[][] {{900, 2400}, {1200, 1800}, {1200, 300}, {300, 1800}}) {
            float[] fit = PageLayout.fit(1000, 1400, cut, viewport[0], viewport[1]);
            float l = cut.left * 1000 * fit[0] + fit[1], r = cut.right * 1000 * fit[0] + fit[1];
            float t = cut.top * 1400 * fit[0] + fit[2], b = cut.bottom * 1400 * fit[0] + fit[2];
            yes(l >= -.01f && t >= -.01f && r <= viewport[0] + .01f && b <= viewport[1] + .01f);
            near((cut.right - cut.left) * 1000 / ((cut.bottom - cut.top) * 1400), (r - l) / (b - t));
        }
    }
}
