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
        System.out.println("PASS: " + assertions + " page-state, geometry and document-copy assertions");
    }
}
