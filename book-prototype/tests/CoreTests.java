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
        curlFrameTests();
        frameOwnershipTests();
        safeRenderTests();
        readyGateTests();
        pageScrubTests();
        pairingTests();
        zoomTests();
        pdfSectionTests();
        System.out.println("PASS: " + assertions + " page-state, geometry, document-copy, crop/layout and drag assertions");
    }
    private static void zoomTests() {
        DetailViewport detail = new DetailViewport(); near(2, detail.zoom());
        detail.zoomAt(.5f, 100, 100, 600, 900, 200, 200); float[] a = detail.region(600, 900, 200, 200);
        near(0, a[0]); near(150, a[1]); near(600, a[2]); near(750, a[3]);
        detail.zoomAt(2, 100, 100, 600, 900, 200, 200); a = detail.region(600, 900, 200, 200);
        near(150, a[0]); near(300, a[1]); near(450, a[2]); near(600, a[3]);
        detail.pan(40, -40, 600, 900, 200, 200); a = detail.region(600, 900, 200, 200);
        near(90, a[0]); near(360, a[1]);
        detail.pan(10000, 10000, 600, 900, 200, 200); a = detail.region(600, 900, 200, 200);
        near(0, a[0]); near(0, a[1]);
        detail.zoomAt(100, 100, 100, 600, 900, 200, 200); near(6, detail.zoom());
        detail.reset(); near(2, detail.zoom()); a = detail.region(600, 900, 400, 150);
        near((a[2] - a[0]) / (a[3] - a[1]), 400f / 150f);
        DetailViewport anchored = new DetailViewport(); float[] before = anchored.region(1000, 1400, 300, 200);
        float anchorX = before[0] + (before[2] - before[0]) / 3, anchorY = before[1] + .6f * (before[3] - before[1]);
        anchored.zoomAt(1.5f, 100, 120, 1000, 1400, 300, 200); float[] after = anchored.region(1000, 1400, 300, 200);
        near(anchorX, after[0] + (after[2] - after[0]) / 3); near(anchorY, after[1] + .6f * (after[3] - after[1]));
        yes(PageLayout.defaults().mirrorEven);
        LensGeometry lens = new LensGeometry(0, 0, 1000, 1600); lens.aim(50, 70);
        float[] placed = lens.layout(1000, 1600, 0, 0, 0, 0, 280, 180, 8);
        near(-90, placed[0]); near(-20, placed[1]); near(280, placed[2]); near(180, placed[3]); near(50, lens.targetX()); near(70, lens.targetY());
        lens.aim(990, 1590); placed = lens.layout(1000, 1600, 0, 0, 0, 0, 280, 180, 8);
        near(850, placed[0]); near(1500, placed[1]); near(990, lens.targetX()); near(1590, lens.targetY());
        placed = lens.layout(1000, 1600, 20, 40, 30, 50, 280, 180, 8);
        near(850, placed[0]); near(1500, placed[1]); near(280, placed[2]); near(180, placed[3]); near(990, lens.targetX()); near(1590, lens.targetY());
        placed = lens.layout(150, 300, 0, 0, 0, 0, 280, 180, 8);
        near(83, placed[0]); near(134, placed[2]); near(180, placed[3]);
        placed = lens.layout(500, 150, 10, 10, 20, 10, 280, 180, 8);
        near(280, placed[2]); near(114, placed[3]); // Height is clamped without narrowing the lens.
        float[] usable = LensGeometry.available(500, 150, 10, 10, 20, 10, 8);
        near(454, usable[0]); near(114, usable[1]);
        for (float x : new float[] {0, 500, 1000}) for (float y : new float[] {0, 800, 1600}) {
            lens.aim(x, y);
            float[] edge = lens.layout(1000, 1600, 0, 0, 0, 0, 280, 180, 8);
            near(x, edge[0] + edge[2] / 2f); near(y, edge[1] + edge[3] / 2f);
            yes(edge[0] < 1000 && edge[0] + edge[2] > 0 && edge[1] < 1600 && edge[1] + edge[3] > 0);
        }
        lens.aim(990, 1590);
        LensGeometry fixed = new LensGeometry(20, 40, 960, 1400); fixed.aim(150, 300);
        float[] fixedTop = SplitViewport.filledPanel(1000, 1500, 40, 50, 180, 1, 160, LensGeometry.TOP);
        near(0, fixedTop[0]); near(0, fixedTop[1]); near(1000, fixedTop[2]); near(180, fixedTop[3]);
        fixed.aim(900, 1300);
        float[] fixedTopMoved = SplitViewport.filledPanel(1000, 1500, 40, 50, 180, 1, 160, LensGeometry.TOP);
        for (int i = 0; i < 4; i++) near(fixedTop[i], fixedTopMoved[i]);
        float[] fixedBottom = SplitViewport.filledPanel(1000, 1500, 40, 50, 180, 1, 160, LensGeometry.BOTTOM);
        near(0, fixedBottom[0]); near(1320, fixedBottom[1]);
        float zoom = SplitViewport.fixedZoom();
        near(2, zoom); near(500, SplitViewport.sourceWidth(1000));
        MagnifierTarget sample = MagnifierTarget.atCenter(-500, -500, 500, 180 / zoom).inside(20, 40, 960, 1400);
        near(20, sample.left); near(40, sample.top);
        sample = MagnifierTarget.atCenter(5000, 5000, 500, 180 / zoom).inside(20, 40, 960, 1400);
        near(980, sample.right()); near(1440, sample.bottom());
        // Odd display dimensions must still sample precisely half a pixel at either edge.
        sample = MagnifierTarget.atCenter(2000, 2000, SplitViewport.sourceWidth(1001), 181 / zoom).inside(0, 0, 1001, 799);
        near(500.5f, sample.width); near(90.5f, sample.height);
        near(1001, sample.right()); near(799, sample.bottom());
        near(480, PageLayout.leaf(960, 1400, false, 0)[0]);
        near(280, PageLayout.leaf(960, 1400, false, .2f)[0]);
        near(960, PageLayout.leaf(960, 1400, true, 0)[0]);
        near(480, SplitViewport.pageWidth(960, false)); near(960, SplitViewport.pageWidth(960, true));
        near(480, SplitViewport.pageWidth(960, false)); // Independent of a narrower custom page ratio.
        near(20, SplitViewport.resizeHeightDelta(LensGeometry.TOP, 20));
        near(20, SplitViewport.resizeHeightDelta(LensGeometry.BOTTOM, -20));
        near(40, SplitViewport.resizeHeightDelta(LensGeometry.FLOATING, 20));
        int[] margins = SplitViewport.bookMargins(1500, 10, 10, LensGeometry.BOTTOM, 180, 1);
        eq(10, margins[0]); eq(181, margins[1]);
        near(1500 - margins[1], SplitViewport.dividerTop(fixedBottom, LensGeometry.BOTTOM, 1));
        margins = SplitViewport.bookMargins(1500, 10, 10, LensGeometry.TOP, 180, 1);
        eq(181, margins[0]); eq(10, margins[1]); near(fixedTop[1] + fixedTop[3] + 1, margins[0]);
        margins = SplitViewport.bookMargins(1500, 10, 10, LensGeometry.FLOATING, 180, 16);
        eq(10, margins[0]); eq(10, margins[1]);
        yes("portrait".equals(SplitViewport.orientationKey(900, 1200, 0, 0, 0, 0)));
        yes("landscape".equals(PageLayout.orientationKey(900, 800))); // The split book is shorter than the physical portrait viewport.
        yes("landscape".equals(SplitViewport.orientationKey(1200, 900, 0, 0, 0, 0)));
        // Reserve the control strip between the document and the magnified image at every density.
        eq(594, SplitViewport.sideBookLeft(1350, 590, 180, 48, .641f));
        eq(228, SplitViewport.sideBookLeft(1350, 590, 180, 48, 1f));
        for (int rootH : new int[] {400, 700, 1400}) for (int safeT : new int[] {0, 30}) for (int safeB : new int[] {0, 24})
            for (int desired : new int[] {96, 180, 1000})
            for (int gap : new int[] {1, 32, 48, 64}) for (int placement : new int[] {LensGeometry.TOP, LensGeometry.BOTTOM}) {
                float[] frame = SplitViewport.filledPanel(1000, rootH, safeT, safeB, desired, gap, 160, placement);
                int[] vertical = SplitViewport.bookMargins(rootH, safeT, safeB, placement, frame[3], gap);
                yes(rootH - vertical[0] - vertical[1] > 0);
                float bookH = rootH - vertical[0] - vertical[1];
                yes(Math.round(frame[3]) / SplitViewport.minimumZoom(frame[3], bookH, 2) <= bookH + .001f);
                float divider = SplitViewport.dividerTop(frame, placement, gap);
                if (placement == LensGeometry.TOP) {
                    near(frame[1] + frame[3], divider);
                    yes(vertical[0] >= divider + gap);
                } else {
                    near(frame[1], divider + gap);
                    yes(rootH - vertical[1] <= divider);
                }
            }
        for (int rootH = 200; rootH < 800; rootH++) {
            float[] frame = SplitViewport.filledPanel(1000, rootH, 17, 23, 2000, 1, 160, LensGeometry.BOTTOM);
            int[] vertical = SplitViewport.bookMargins(rootH, 17, 23, LensGeometry.BOTTOM, frame[3], 1);
            float bookH = rootH - vertical[0] - vertical[1];
            yes(Math.round(frame[3]) / SplitViewport.minimumZoom(frame[3], bookH, 2) <= bookH + .001f);
        }
        MagnifierTarget corner = MagnifierTarget.afterTurn(1, false, 1, 2, 20, 40, 960, 1000, 480, 800, 480, 100, PageBody.FULL);
        near(20, corner.left); near(140, corner.top);
        corner = MagnifierTarget.afterTurn(-1, false, 1, 2, 20, 40, 960, 1000, 480, 800, 480, 100, PageBody.FULL);
        near(980, corner.right()); near(940, corner.bottom());
        corner = MagnifierTarget.afterTurn(1, false, -1, 0, 20, 40, 960, 1000, 480, 800, 480, 100, PageBody.FULL);
        near(500, corner.left); near(140, corner.top);
        corner = MagnifierTarget.afterTurn(-1, false, 7, -1, 20, 40, 960, 1000, 480, 800, 480, 100, PageBody.FULL);
        near(500, corner.right()); near(940, corner.bottom());
        corner = MagnifierTarget.afterTurn(1, true, 4, -1, 20, 40, 960, 1000, 960, 800, 480, 100, PageBody.FULL);
        near(20, corner.left); near(140, corner.top);
        corner = MagnifierTarget.afterTurn(-1, true, 4, -1, 20, 40, 960, 1000, 960, 800, 480, 100, PageBody.FULL);
        near(980, corner.right()); near(940, corner.bottom());
        PageBody singleBody = new PageBody(.2f, .8f, .25f, .75f, .2f, .8f);
        float[] singleBounds = MagnifierTarget.singleContentBounds(20, 40, 960, 1000, 960, 1000, singleBody);
        near(260, singleBounds[0]); near(240, singleBounds[1]); near(740, singleBounds[2]); near(840, singleBounds[3]);
        float singleZoom = SplitViewport.singlePageZoom(960, singleBounds[2] - singleBounds[0]); near(4, singleZoom);
        near(.5f, 960 / SplitViewport.singlePageZoom(960, 1));
        MagnifierTarget firstHalf = MagnifierTarget.singleSide(singleBounds, false, true, 960 / singleZoom, 100, 40, 1000);
        MagnifierTarget secondHalf = MagnifierTarget.singleSide(singleBounds, true, false, 960 / singleZoom, 100, 40, 1000);
        MagnifierTarget rightTop = MagnifierTarget.singleSide(singleBounds, true, true, 960 / singleZoom, 100, 40, 1000);
        MagnifierTarget leftBottom = MagnifierTarget.singleSide(singleBounds, false, false, 960 / singleZoom, 100, 40, 1000);
        near(260, firstHalf.left); near(500, firstHalf.right()); near(240, firstHalf.top);
        near(500, secondHalf.left); near(740, secondHalf.right()); near(840, secondHalf.bottom());
        near(500, rightTop.left); near(240, rightTop.top);
        near(260, leftBottom.left); near(840, leftBottom.bottom());
        yes(firstHalf.atTurnSide(-1, true, 4, -1, singleBounds[0], singleBounds[2] - singleBounds[0]));
        yes(!firstHalf.atTurnSide(1, true, 4, -1, singleBounds[0], singleBounds[2] - singleBounds[0]));
        yes(secondHalf.atTurnSide(1, true, 4, -1, singleBounds[0], singleBounds[2] - singleBounds[0]));
        yes(!secondHalf.atTurnSide(-1, true, 4, -1, singleBounds[0], singleBounds[2] - singleBounds[0]));
        singleBounds = MagnifierTarget.singleContentBounds(20, 40, 960, 1000, 400, 800, singleBody);
        near(400, singleBounds[0]); near(600, singleBounds[2]); near(300, singleBounds[1]); near(780, singleBounds[3]);
        PageBody fittedPage = new PageBody(0, 1, 200f / 780, 581f / 780, 0, 1);
        MagnifierTarget foldedPaper = MagnifierTarget.visibleSinglePaper(0, 0, 780, 576, 780, 576, fittedPage);
        near(200, foldedPaper.left); near(581, foldedPaper.right());
        float foldedZoom = foldedPaper.minimumZoom(2, 780, 880);
        near(780f / 381, foldedZoom);
        MagnifierTarget foldedSample = MagnifierTarget.atCenter(585, 90, 780 / foldedZoom, 880 / foldedZoom).inside(foldedPaper);
        near(foldedPaper.left, foldedSample.left); near(foldedPaper.right(), foldedSample.right());
        yes(foldedSample.top >= foldedPaper.top && foldedSample.bottom() <= foldedPaper.bottom());
        near(3, foldedPaper.minimumZoom(3, 780, 880));
        MagnifierTarget sectionedPaper = MagnifierTarget.visibleSinglePaper(20, 40, 960, 1000, 960, 1000, singleBody);
        near(260, sectionedPaper.left); near(740, sectionedPaper.right());
        near(40, sectionedPaper.top); near(1040, sectionedPaper.bottom());
        MagnifierTarget retainedPaper = MagnifierTarget.visibleSinglePaper(20, 40, 960, 560, 620, 850, PageBody.FULL);
        near(40, retainedPaper.top); near(600, retainedPaper.bottom());
        near(2.5f, retainedPaper.minimumZoom(2, 780, 1400));
        corner = MagnifierTarget.afterTurn(1, false, 1, 2, 20, 40, 960, 1000, 280, 800, 120, 100, PageBody.FULL);
        near(220, corner.left); near(140, corner.top);
        corner = MagnifierTarget.afterTurn(-1, false, 1, 2, 20, 40, 960, 1000, 280, 800, 120, 100, PageBody.FULL);
        near(780, corner.right()); near(940, corner.bottom());
        corner = MagnifierTarget.afterTurn(1, false, 1, 2, 20, 40, 960, 1000, 280, 800, 480, 100, PageBody.FULL);
        near(20, corner.left); near(500, corner.right());
        PageBody body = new PageBody(.2f, .8f);
        corner = MagnifierTarget.afterTurn(1, false, 1, 2, 0, 40, 1000, 1000, 500, 1000, 500, 100, body);
        near(0, corner.left); near(240, corner.top);
        corner = MagnifierTarget.afterTurn(-1, false, 1, 2, 0, 40, 1000, 1000, 500, 1000, 500, 100, body);
        near(1000, corner.right()); near(840, corner.bottom());
        yes(MagnifierTarget.afterTurn(0, false, 1, 2, 20, 40, 960, 1000, 480, 800, 480, 100, body) == null);
        yes(MagnifierTarget.afterTurn(1, false, -1, -1, 20, 40, 960, 1000, 480, 800, 480, 100, body) == null);
        yes(LensGeometry.contains(100, 100, 200, 200, 14));
        yes(LensGeometry.contains(0, 100, 200, 200, 14));
        yes(LensGeometry.contains(14, 0, 200, 200, 14));
        yes(!LensGeometry.contains(0, 0, 200, 200, 14));
        yes(!LensGeometry.contains(199, 1, 200, 200, 14));
        yes(!LensGeometry.contains(-1, 100, 200, 200, 14));
        yes(LensGeometry.contains(3, 3, 8, 8, 14));
        yes(LensGeometry.contains(140, 90, 280, 180, 14));
        yes(LensGeometry.contains(279, 90, 280, 180, 14));
        yes(!LensGeometry.contains(279, 179, 280, 180, 14));
        yes(!PreviewLayout.sideBySide(519, 1, 1)); yes(PreviewLayout.sideBySide(520, 1, 1));
        yes(!PreviewLayout.sideBySide(599, 1, 1.3f)); yes(PreviewLayout.sideBySide(600, 1, 1.3f));
        yes(PreviewLayout.sideBySide(1040, 2, 1)); eq(198, PreviewLayout.sideWidth(520, 1));
        float[] slots = PreviewLayout.slots(200, 400, 8, true);
        near(8, slots[0]); near(8, slots[1]); near(192, slots[2]); near(196, slots[3]);
        near(8, slots[4]); near(204, slots[5]); near(192, slots[6]); near(392, slots[7]);
        slots = PreviewLayout.slots(400, 200, 8, false);
        near(8, slots[0]); near(8, slots[1]); near(196, slots[2]); near(192, slots[3]);
        near(204, slots[4]); near(8, slots[5]); near(392, slots[6]); near(192, slots[7]);
        slots = PreviewLayout.slots(4, 4, 8, true); yes(slots[2] > slots[0] && slots[3] > slots[1] && slots[5] > slots[3]);
        lens.setBookFrame(0, 0, 2000, 1000); near(1980, lens.targetX()); near(993.75f, lens.targetY());
        lens.aim(-100, 2000); near(0, lens.targetX()); near(1000, lens.targetY());
        for (float x : new float[] {2, 180, 550}) {
            LensGeometry glass = new LensGeometry(0, 0, 900, 700);
            glass.aim(x, 240);
            float[] initial = glass.layout(900, 700, 10, 20, 0, 0, 240, 150, 8);
            LensGeometry.ResizeAnchor anchor = new LensGeometry.ResizeAnchor(initial);
            anchor.apply(glass, 320, 194);
            float[] grown = glass.layout(900, 700, 10, 20, 0, 0, 320, 194, 8);
            near(initial[0], grown[0]); near(initial[1], grown[1]);
            near(grown[0] + 160, glass.targetX());
            near(grown[1] + 97, glass.targetY());
            near(1f, LensGeometry.magnification(.1f));
            near(4f, LensGeometry.magnification(16));
            near(2f, LensGeometry.magnification(Float.NaN));
            glass.aim(glass.targetX() + 28, glass.targetY() + 17);
            float[] moved = glass.layout(900, 700, 10, 20, 0, 0, 320, 194, 8);
            near(initial[0] + 28, moved[0]); near(initial[1] + 17, moved[1]);
            anchor.restore(glass); near(initial[0] + 120, glass.targetX()); near(240, glass.targetY());
        }
        near(0, SplitViewport.sideFraction(510, 540, 900)); near(1, SplitViewport.sideFraction(970, 540, 900));
        near(.5f, SplitViewport.sideFraction(720, 540, 900)); near(0, SplitViewport.sideFraction(540, 540, 540));
        java.util.concurrent.atomic.AtomicInteger retired = new java.util.concurrent.atomic.AtomicInteger();
        SharedResource<String> pages = new SharedResource<>("spread", ignored -> retired.incrementAndGet());
        PageSnapshot<String> snapshot = new PageSnapshot<>(pages, 1, 2, false, 0, body, PageBody.FULL);
        yes(snapshot.leftBody == body && snapshot.rightBody == PageBody.FULL);
        pages.close(); eq(0, retired.get()); yes("spread".equals(snapshot.pages())); eq(1, snapshot.left); eq(2, snapshot.right);
        snapshot.close(); snapshot.close(); eq(1, retired.get());
        tileRequests();
    }
    private static void tileRequests() {
        class Loader implements MagnifierTiles.Loader<String> {
            MagnifierTile requested;
            java.util.function.BooleanSupplier active;
            java.util.function.Consumer<String> finish;
            public void load(MagnifierTile tile, java.util.function.BooleanSupplier valid, java.util.function.Consumer<String> done) {
                requested = tile; active = valid; finish = done;
            }
        }
        Loader loader = new Loader(), newBook = new Loader();
        java.util.List<String> retired = new java.util.ArrayList<>();
        MagnifierTiles<String> cache = new MagnifierTiles<>(loader, retired::add, () -> {});
        MagnifierTile left = new MagnifierTile(3, 9600, 12000, 0, 0), right = new MagnifierTile(3, 9600, 12000, 384, 0);
        java.util.Set<MagnifierTile> none = java.util.Collections.emptySet();
        cache.request(new java.util.LinkedHashSet<>(java.util.Collections.singleton(left)), java.util.Collections.singleton(right));
        yes(loader.requested.equals(left)); eq(384, left.width); eq(384, left.height);
        cache.request(new java.util.LinkedHashSet<>(java.util.Collections.singleton(right)), none);
        yes(!loader.active.getAsBoolean()); loader.finish.accept("old position");
        yes(retired.contains("old position") && loader.requested.equals(right));
        loader.finish.accept("sharp"); yes("sharp".equals(cache.image(right)) && cache.image(left) == null);
        cache.request(new java.util.LinkedHashSet<>(java.util.Arrays.asList(right, left)), none);
        cache.use(newBook); yes(!loader.active.getAsBoolean() && retired.contains("sharp"));
        cache.request(new java.util.LinkedHashSet<>(java.util.Collections.singleton(left)), none);
        loader.finish.accept("old settings"); yes(retired.contains("old settings") && newBook.requested.equals(left));
        java.util.function.Consumer<String> firstTry = newBook.finish; firstTry.accept(null);
        yes(newBook.finish != firstTry); newBook.finish.accept("recovered");
        cache.resolution(14400, 18000);
        yes(cache.previousLevel().iterator().next().getValue().equals("recovered"));
        MagnifierTile zoomed = new MagnifierTile(3, 14400, 18000, 0, 0);
        cache.request(java.util.Collections.singleton(zoomed), none);
        cache.close(); newBook.finish.accept("after close"); cache.close(); eq(5, retired.size());
    }
    private static void pairingTests() {
        for (int count = 1; count <= 12; count++) for (boolean firstPageRight : new boolean[] {true, false}) {
            SpreadState state = new SpreadState(count, firstPageRight);
            eq(firstPageRight ? -1 : 0, state.leftPage());
            eq(firstPageRight ? 0 : count > 1 ? 1 : -1, state.rightPage());
            for (int target = 0; target < count; target++) {
                state.jumpTo(target); eq(target, state.focusedPage());
                int left = firstPageRight ? ((target + 1) / 2) * 2 - 1 : (target / 2) * 2;
                eq(left, state.leftPage()); eq(left + 1 < count ? left + 1 : -1, state.rightPage());
                boolean canAdvance = left + 2 < count;
                yes(state.canTurn(1) == canAdvance);
                if (canAdvance) {
                    yes(state.begin(1)); eq(left + 1, state.frontPage());
                    eq(left + 2, state.backPage()); eq(left + 3 < count ? left + 3 : -1, state.underRightPage());
                    state.settle(true); eq(left + 2, state.leftPage());
                    yes(state.begin(-1)); eq(left + 2, state.frontPage()); eq(left + 1, state.backPage());
                    state.settle(true); eq(left, state.leftPage());
                }
                state.jumpTo(target); state.setCoverAlone(!firstPageRight); eq(target, state.focusedPage());
                int alternate = !firstPageRight ? ((target + 1) / 2) * 2 - 1 : (target / 2) * 2;
                eq(alternate, state.leftPage());
                state.setSinglePage(true); eq(target, state.leftPage()); state.setSinglePage(false); eq(target, state.focusedPage());
                state.setCoverAlone(firstPageRight);
            }
        }
        SpreadState reading = new SpreadState(5, true);
        yes(!reading.focusVisiblePage(-1));
        yes(!reading.focusVisiblePage(2));
        reading.jumpTo(1);
        yes(reading.focusVisiblePage(2));
        eq(1, reading.leftPage()); eq(2, reading.rightPage()); eq(2, reading.focusedPage());
        yes(!reading.focusVisiblePage(2));
        yes(reading.begin(1)); yes(!reading.focusVisiblePage(1)); reading.cancel();
        reading.setSinglePage(true);
        eq(2, reading.leftPage()); eq(2, reading.focusedPage());
        yes(!reading.focusVisiblePage(1));
        reading.setSinglePage(false);
        eq(1, reading.leftPage()); eq(2, reading.rightPage()); eq(2, reading.focusedPage());
        yes(reading.focusVisiblePage(1));
        reading.setSinglePage(true); eq(1, reading.leftPage());
    }
    private static void pdfSectionTests() {
        PdfPageSections.Settings defaults = PdfPageSections.defaults();
        yes(!defaults.enabled); near(.1f, defaults.header); near(.1f, defaults.footer);
        PdfPageSections.Settings enabled = new PdfPageSections.Settings(true, .1f, .2f);
        near(0, PdfPageSections.effectiveRatio(enabled, .75f)); near(.75f, PdfPageSections.effectiveRatio(defaults, .75f));
        PdfPageSections.Plan p = PdfPageSections.plan(100, 100, 100, 200, enabled);
        eq(100, p.width); eq(100, p.height); eq(0, p.left);
        eq(10, p.sourceHeaderEnd); eq(80, p.sourceFooterStart); eq(10, p.headerHeight);
        eq(60, p.bodyTop); eq(70, p.bodyHeight); eq(180, p.footerTop); eq(20, p.footerHeight);
        p = PdfPageSections.plan(100, 200, 100, 120, enabled);
        eq(60, p.width); eq(120, p.height); eq(20, p.left); eq(p.headerHeight, p.bodyTop); eq(120, p.footerTop + p.footerHeight);
        p = PdfPageSections.plan(100, 100, 100, 200, defaults);
        eq(0, p.sourceHeaderEnd); eq(100, p.sourceFooterStart); eq(50, p.bodyTop); eq(100, p.bodyHeight);
        PdfPageSections.Settings gapSettings = new PdfPageSections.Settings(true, .2f, .2f);
        PdfPageSections.Plan roomy = PdfPageSections.plan(10, 10, 10, 20, gapSettings);
        PdfPageSections.Plan compressed = PdfPageSections.plan(10, 10, 10, 14, gapSettings);
        eq(roomy.width, compressed.width); eq(roomy.headerHeight, compressed.headerHeight);
        eq(roomy.bodyHeight, compressed.bodyHeight); eq(roomy.footerHeight, compressed.footerHeight);
        eq(7, roomy.bodyTop); eq(4, compressed.bodyTop); // Removed space, not text scale.
        PdfPageSections.Settings trimmed = new PdfPageSections.Settings(true, .2f, .2f, .5f, .5f);
        p = PdfPageSections.plan(10, 10, 10, 8, trimmed);
        eq(10, p.width); eq(1, p.headerHeight); eq(1, p.bodyTop); eq(6, p.bodyHeight); eq(7, p.footerTop); eq(1, p.footerHeight);
        near(1, PdfPageSections.sourceScale(10, 10, 10, 8, trimmed));
        near(.8f, PdfPageSections.sourceScale(10, 10, 10, 8, gapSettings));
        float limitedScale = PdfPageSections.sourceScale(4000, 10000, 1200, 1800, trimmed);
        yes(4000d * 10000d * limitedScale * limitedScale <= 4_000_001d);
        for (int sourceH : new int[] {1, 2, 7, 100, 1800}) for (int outH : new int[] {3, 125, 1800}) {
            for (float header : new float[] {0, .001f, .1f, .4f}) for (float footer : new float[] {0, .1f, .4f}) {
                PdfPageSections.Plan q = PdfPageSections.plan(83, sourceH, 120, outH, new PdfPageSections.Settings(true, header, footer));
                yes(q.sourceHeaderEnd >= 0 && q.sourceFooterStart >= q.sourceHeaderEnd && q.sourceFooterStart <= sourceH);
                yes(q.width > 0 && q.width <= 120 && q.height > 0 && q.height <= outH && q.left >= 0);
                yes(q.bodyTop >= q.headerHeight && q.bodyTop + q.bodyHeight <= q.footerTop);
                eq(outH, q.footerTop + q.footerHeight);
                eq(q.height, q.headerHeight + q.bodyHeight + q.footerHeight);
            }
        }
        for (int[] viewport : new int[][] {{900, 2400}, {1200, 1800}, {540, 960}, {1800, 900}}) {
            PdfPageSections.Plan q = PdfPageSections.plan(600, 800, viewport[0], viewport[1], enabled);
            yes(q.left >= 0 && q.left + q.width <= viewport[0]);
            eq(viewport[1], q.footerTop + q.footerHeight);
            yes(q.bodyTop >= q.headerHeight && q.bodyTop + q.bodyHeight <= q.footerTop);
        }
        for (float a : new float[] {0, .2f, .5f, 1}) for (float b : new float[] {0, .3f, 1}) {
            PdfPageSections.Plan q = PdfPageSections.plan(100, 100, 100, 200, new PdfPageSections.Settings(true, .2f, .3f, a, b));
            eq(Math.round(20 * a), q.sourceHeaderStart); eq(100 - Math.round(30 * b), q.sourceFooterEnd);
            eq(20, q.sourceBodyStart); eq(70, q.sourceBodyEnd);
            yes(q.bodyTop >= q.headerHeight && q.bodyTop + q.bodyHeight <= q.footerTop);
        }
        for (int sourceH : new int[] {1, 2, 7, 101, 1800}) for (int outH : new int[] {1, 3, 25, 120})
            for (float a : new float[] {0, .3f, 1}) for (float b : new float[] {0, .4f, 1}) {
                PdfPageSections.Plan q = PdfPageSections.plan(83, sourceH, 120, outH, new PdfPageSections.Settings(true, .4f, .4f, a, b));
                yes(q.width > 0 && q.width <= 120 && q.bodyTop >= q.headerHeight);
                yes(q.bodyTop + q.bodyHeight <= q.footerTop); eq(outH, q.footerTop + q.footerHeight);
            }
        int cream = 0xffe8ddc9;
        eq(cream, PdfPageSections.pageColor(new int[] {cream, cream, 0xff141414, cream, 0xffffffff}));
        eq(0xff303438, PdfPageSections.pageColor(new int[] {0xff303438, 0xff303438, 0xffffffff}));
        for (float bad : new float[] {-0.01f, .401f, Float.NaN, Float.POSITIVE_INFINITY}) {
            boolean rejected = false;
            try { new PdfPageSections.Settings(true, bad, .1f); } catch (IllegalArgumentException error) { rejected = true; }
            yes(rejected);
            rejected = false;
            try { new PdfPageSections.Settings(true, .1f, bad); } catch (IllegalArgumentException error) { rejected = true; }
            yes(rejected);
        }
        for (float bad : new float[] {-.01f, 1.01f, Float.NaN}) {
            boolean rejected = false;
            try { new PdfPageSections.Settings(true, .1f, .1f, bad, 0); } catch (IllegalArgumentException error) { rejected = true; }
            yes(rejected);
        }
    }
    private static void pageScrubTests() {
        SpreadState state = new SpreadState(9, true); state.jumpTo(1);
        PageScrub seek = new PageScrub(); seek.begin(state, state.focusedPage());
        for (int page = 0; page < 9; page++) { eq(page, seek.preview(page)); eq(1, state.focusedPage()); }
        eq(8, seek.finish(state, false)); eq(-1, seek.finish(state, false)); eq(1, state.focusedPage());
        yes(PageScrub.jump(state, 8)); eq(8, state.focusedPage()); eq(7, state.leftPage()); eq(8, state.rightPage());
        seek.begin(state, 8); eq(0, seek.preview(-20)); eq(-1, seek.finish(state, true)); eq(8, state.focusedPage());
        seek.begin(state, 8); eq(8, seek.preview(999));
        eq(-1, seek.finish(new SpreadState(9, true), false)); eq(8, state.focusedPage());
        seek.begin(state, 5); seek.cancel(); eq(-1, seek.finish(state, false)); eq(8, state.focusedPage());
        state.jumpTo(1); yes(!PageScrub.jump(state, 2)); eq(2, state.focusedPage());
        eq(1, state.leftPage()); eq(2, state.rightPage());
        yes(PageScrub.jump(state, -10)); eq(-1, state.leftPage()); eq(0, state.rightPage());
        state.setCoverAlone(false); yes(PageScrub.jump(state, 7)); eq(6, state.leftPage()); eq(7, state.rightPage());
        state.setSinglePage(true); yes(PageScrub.jump(state, 8)); eq(8, state.leftPage()); eq(-1, state.rightPage());
        SpreadState one = new SpreadState(1, true); seek.begin(one, 0); eq(0, seek.preview(42));
        eq(0, seek.finish(one, false)); yes(!PageScrub.jump(one, 0));
        JumpHistory history = new JumpHistory(); yes(!history.active());
        history.record(4, 1234); history.arm(100); yes(!history.expire(5099));
        history.record(50, 9999); eq(4, history.origin().page); eq(1234, history.origin().textOffset);
        history.pause(); yes(!history.expire(100000)); history.arm(200000);
        yes(!history.expire(204999)); yes(history.expire(205000)); yes(!history.active());
        history.record(7, -1); JumpHistory.Origin origin = history.take(); eq(7, origin.page); eq(-1, origin.textOffset); yes(!history.active());
        history.record(9, 42); history.arm(1000); history.clear(); yes(!history.active() && !history.expire(50000));
        PagePreviewState previews = new PagePreviewState(); yes(previews.request(10));
        PagePreviewState.Request first = previews.begin(); eq(10, first.page); yes(previews.current(first));
        yes(previews.request(20)); yes(!previews.current(first) && previews.begin() == null);
        yes(previews.finish(first)); PagePreviewState.Request latest = previews.begin(); eq(20, latest.page);
        yes(!previews.request(20) && previews.current(latest)); yes(!previews.finish(latest));
        previews.request(30); PagePreviewState.Request hidden = previews.begin(); previews.hide();
        yes(!previews.current(hidden) && !previews.finish(hidden) && !previews.canBegin());
    }
    private static void readyGateTests() {
        ReadyGate gate = new ReadyGate();
        gate.await(5); yes(!gate.complete(5, false)); yes(!gate.complete(4, true));
        gate.await(6); yes(!gate.complete(5, true)); yes(!gate.complete(6, false));
        yes(gate.complete(6, true)); yes(!gate.complete(6, true));
        gate.await(7); yes(gate.complete(7, true));
        gate.await(8); gate.clear(); yes(!gate.complete(8, true));
    }
    private static void safeRenderTests() {
        class Driver implements SafeRender.Driver {
            int creates, draws, destroys; boolean noConfig, swapFailure;
            public void create() { creates++; if (noConfig) throw new IllegalStateException("no EGL config"); }
            public void draw() { draws++; if (swapFailure) throw new IllegalStateException("EGL swap failed"); }
            public void destroy() { destroys++; }
        }
        java.util.concurrent.atomic.AtomicInteger failures = new java.util.concurrent.atomic.AtomicInteger();
        Driver unsupported = new Driver(); unsupported.noConfig = true;
        SafeRender first = new SafeRender(unsupported, problem -> failures.incrementAndGet());
        yes(!first.render()); eq(1, unsupported.creates); eq(1, unsupported.destroys); eq(1, failures.get());
        yes(!first.render()); first.close(); eq(1, unsupported.creates); eq(1, unsupported.destroys); eq(1, failures.get());
        Driver usable = new Driver(); SafeRender second = new SafeRender(usable, problem -> failures.incrementAndGet());
        yes(second.render()); yes(second.render()); eq(1, usable.creates); eq(2, usable.draws);
        usable.swapFailure = true; yes(!second.render()); eq(1, usable.destroys); eq(2, failures.get());
        second.close(); eq(1, usable.destroys); yes(!second.render());
        Driver restored = new Driver(); SafeRender third = new SafeRender(restored, problem -> failures.incrementAndGet());
        yes(third.render()); third.close(); third.close(); eq(1, restored.creates); eq(1, restored.destroys);
    }
    private static void curlFrameTests() {
        SpreadState state = new SpreadState(8, true); state.jumpTo(2); yes(state.begin(1)); state.setProgress(.4f);
        CurlFrameSpec frame = new CurlFrameSpec(state, .2f, 0);
        eq(1, frame.left); eq(2, frame.right); eq(2, frame.front); eq(3, frame.back); eq(1, frame.underLeft); eq(4, frame.underRight);
        state.settle(true); eq(2, frame.front); near(.4f, frame.progress); // queued frame cannot observe later state mutations.
        yes(state.begin(-1)); CurlFrameSpec reverse = new CurlFrameSpec(state, .8f, 0);
        eq(3, reverse.front); eq(2, reverse.back); eq(1, reverse.underLeft); eq(4, reverse.underRight);
        state.cancel(); state.jumpTo(0); yes(state.begin(1)); frame = new CurlFrameSpec(state, .5f, 0);
        eq(-1, frame.underLeft); eq(0, frame.front); eq(1, frame.back); eq(2, frame.underRight);
        state.cancel(); state.jumpTo(6); yes(state.begin(1)); frame = new CurlFrameSpec(state, .5f, 0);
        eq(7, frame.back); eq(-1, frame.underRight);
        for (float width : new float[] {150, 900, 1800}) for (float height : new float[] {300, 2400}) {
            for (int direction : new int[] {-1, 1}) for (float grip : new float[] {0, .2f, .5f, .8f, 1}) {
                for (float p : new float[] {.001f, .01f, .25f, .5f, .75f, .99f, .999f}) {
                    SpreadState test = new SpreadState(10, true); test.jumpTo(4); yes(test.begin(direction)); test.setProgress(p);
                    CurlFrameSpec pose = new CurlFrameSpec(test, grip, height * .1f);
                    float dx = pose.offsetX(width), dy = pose.offsetY(width, height);
                    yes(Float.isFinite(dx) && Float.isFinite(dy)); yes(-direction * dx > 0);
                    // A positive cylinder radius remains possible when the fold reaches the spine.
                    yes(dx * dx + dy * dy < 2 * width * Math.abs(dx) + .1f);
                }
            }
        }
    }
    private static void frameOwnershipTests() throws Exception {
        java.util.concurrent.atomic.AtomicInteger disposed = new java.util.concurrent.atomic.AtomicInteger();
        SharedResource<String> images = new SharedResource<>("pixels", ignored -> disposed.incrementAndGet());
        SharedResource<String> glLease = images.retain(); images.close(); eq(0, disposed.get());
        Thread gl = new Thread(() -> { if (!glLease.value().equals("pixels")) throw new AssertionError(); glLease.close(); });
        gl.start(); gl.join(); eq(1, disposed.get());
        boolean rejected = false; try { images.retain(); } catch (IllegalStateException expected) { rejected = true; } yes(rejected);
        LatestFrame<SharedResource<Integer>> mailbox = new LatestFrame<>();
        SharedResource<Integer> first = new SharedResource<>(1, ignored -> disposed.incrementAndGet());
        SharedResource<Integer> second = new SharedResource<>(2, ignored -> disposed.incrementAndGet());
        mailbox.offer(first); mailbox.offer(second); eq(2, disposed.get()); // superseded frame retires immediately.
        SharedResource<Integer> taken = mailbox.take(); eq(2, taken.value()); yes(mailbox.take() == null);
        mailbox.close(); eq(2, disposed.get()); taken.close(); eq(3, disposed.get()); // claimed frame survives mailbox close.
        mailbox.offer(new SharedResource<>(3, ignored -> disposed.incrementAndGet())); eq(4, disposed.get());
        mailbox.close(); eq(4, disposed.get());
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
        TurnDrag normal = new TurnDrag(750, 1000, 500, 8, TurnDrag.DEFAULT_SENSITIVITY);
        normal.update(-230, 0); yes(normal.shouldComplete(0, 1)); // Former .28 threshold rejected this deliberate slow swipe.
        TurnDrag steady = new TurnDrag(750, 1000, 500, 8, 0);
        TurnDrag sensitive = new TurnDrag(750, 1000, 500, 8, 100);
        steady.update(-150, 0); sensitive.update(-150, 0);
        yes(!steady.shouldComplete(0, 1)); yes(sensitive.shouldComplete(0, 1));
        sensitive.update(30, 0); yes(!sensitive.shouldComplete(-3000, 1)); // Reversal returns the same leaf.
        TurnDrag lowClamped = new TurnDrag(750, 1000, 500, 8, -5);
        TurnDrag highClamped = new TurnDrag(750, 1000, 500, 8, 105);
        lowClamped.update(-150, 0); highClamped.update(-150, 0);
        yes(!lowClamped.shouldComplete(0, 1)); yes(highClamped.shouldComplete(0, 1));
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
        java.util.Arrays.fill(pixels, 0xfff4eedc); // A blank tinted page keeps its original bounds.
        PageLayout.Bounds tinted = PageLayout.detect(pixels, w, h);
        near(0, tinted.top); near(1, tinted.right);
        for (int paper : new int[] {0xffc8c6c2, 0xffe0d1ad}) {
            java.util.Arrays.fill(pixels, paper);
            pixels[1] = paper + 2; // Small in-range variation in the paper sample.
            for (int y = 40; y < 160; y++) for (int x = 20; x < 80; x++) pixels[y * w + x] = 0xff202020;
            PageLayout.Bounds cropped = PageLayout.detect(pixels, w, h);
            near(text.left, cropped.left); near(text.top, cropped.top); near(text.right, cropped.right); near(text.bottom, cropped.bottom);
            pixels[195 * w + 50] = paper - 5; // A faint darker footnote still counts.
            pixels[100 * w + 1] = paper + 5; // A lighter mark can also be content on a scan.
            PageLayout.Bounds marked = PageLayout.detect(pixels, w, h);
            near(0, marked.left); near(.995f, marked.bottom);
            pixels[0] = 0xff665a42; // Inconsistent corners keep the conservative fallback.
            PageLayout.Bounds varying = PageLayout.detect(pixels, w, h);
            near(0, varying.top); near(1, varying.right);
        }
        java.util.Arrays.fill(pixels, 0xffffffff); pixels[100 * w + 50] = 0xff222222;
        PageLayout.Bounds sparse = PageLayout.detect(pixels, w, h);
        near(.3f, sparse.left); near(.7f, sparse.right); // Do not enlarge a tiny mark to fill the screen.
        // Corrected content keeps every crop edge inside the viewport and changes only its aspect ratio.
        for (float widthFactor : new float[] {.5f, .8f, 1f, 1.5f}) {
            for (int[] target : new int[][] {{600, 900}, {900, 600}, {137, 211}}) {
                PageLayout.Bounds sourceCrop = new PageLayout.Bounds(.1f, .2f, .9f, .95f);
                float[] fit = PageLayout.fitScan(1000, 1400, sourceCrop, target[0], target[1], widthFactor);
                near(fit[0] / fit[1], widthFactor);
                float x1 = sourceCrop.left * 1000 * fit[0] + fit[2];
                float y1 = sourceCrop.top * 1400 * fit[1] + fit[3];
                float x2 = sourceCrop.right * 1000 * fit[0] + fit[2];
                float y2 = sourceCrop.bottom * 1400 * fit[1] + fit[3];
                yes(x1 >= -.001f && y1 >= -.001f && x2 <= target[0] + .001f && y2 <= target[1] + .001f);
                near(x1, target[0] - x2); near(y1, target[1] - y2);
            }
        }
        PageLayout.Settings manual = new PageLayout.Settings(2, .75f, .1f, .2f, .05f, .15f);
        PageLayout.Bounds cut = manual.bounds(PageLayout.FULL);
        PageLayout.Settings mirrored = new PageLayout.Settings(2, 0, .1f, .05f, .25f, .02f, true);
        PageLayout.Bounds first = mirrored.bounds(PageLayout.FULL, 0), second = mirrored.bounds(PageLayout.FULL, 1);
        near(.1f, first.left); near(.75f, first.right); near(.25f, second.left); near(.9f, second.right);
        near(first.top, second.top); near(first.bottom, second.bottom);
        PageLayout.Settings autoMirror = new PageLayout.Settings(1, 0, .1f, 0, .25f, 0, true);
        near(text.left, autoMirror.bounds(text, 1).left); near(text.right, autoMirror.bounds(text, 1).right);
        yes(!PageLayout.mirrored(2, true, 0)); yes(PageLayout.mirrored(2, true, 1));
        yes(!PageLayout.mirrored(2, false, 1)); yes(!PageLayout.mirrored(1, true, 1)); yes(!PageLayout.mirrored(0, true, 1));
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
        java.util.Arrays.fill(pixels, 0xffffffff);
        pixels[0] = 0xfffafafa; // A faint mark in a white corner must not be learned as paper color.
        pixels[100 * w + 50] = 0xff202020;
        PageLayout.Bounds faintCorner = PageLayout.detect(pixels, w, h);
        near(0, faintCorner.left); near(0, faintCorner.top);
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
