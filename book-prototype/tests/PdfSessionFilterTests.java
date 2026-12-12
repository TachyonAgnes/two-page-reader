// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.graphics.Bitmap;
import android.graphics.pdf.PdfRenderer;
import java.io.File;
import java.nio.file.Files;
import java.util.Map;
import java.util.concurrent.CancellationException;

/** Real PdfSession control flow with a synthetic PDF renderer and host bitmap primitives. */
public final class PdfSessionFilterTests {
    private static int checks;
    private static void yes(boolean value) { checks++; if (!value) throw new AssertionError("PDF session check " + checks); }
    public static void main(String[] args) throws Exception {
        int rawPaper = 0xffc6b7a4, ink = 0xff332b24;
        Bitmap page = new Bitmap(10, 10); page.eraseColor(rawPaper); page.setPixel(5, 5, ink); PdfRenderer.fixture = page;
        File cache = Files.createTempFile("pdf-filter-session", ".pdf").toFile();
        try (PdfSession session = new PdfSession(cache)) {
            PageLayout.Settings full = new PageLayout.Settings(0, 0, 0, 0, 0, 0);
            PdfImageFilter.Settings enhanced = new PdfImageFilter.Settings(1, 25, 5, 80, 0);
            PdfPageSections.Settings normal = PdfPageSections.defaults();
            PdfSession.RenderedPage originalPage = session.renderPage(0, 10, 20, full, normal, PdfImageFilter.defaults(), () -> true);
            Bitmap original = originalPage.image; yes(originalPage.body.top == 0 && originalPage.body.bottom == 1);
            yes(originalPage.body.contentLeft == 0 && originalPage.body.contentRight == 1 && originalPage.body.readingTop == .25f && originalPage.body.readingBottom == .75f);
            yes(Math.abs(originalPage.contentRatio - 1f) < .001f);
            PageLayout.Settings narrowed = full.withScanWidth(.8f);
            PdfSession.RenderedPage narrowPage = session.renderPage(0, 20, 10, narrowed, normal, PdfImageFilter.defaults(), () -> true);
            yes(Math.abs(narrowPage.contentRatio - .8f) < .001f);
            yes(narrowPage.body.contentLeft == .3f && narrowPage.body.contentRight == .7f && narrowPage.body.readingTop == 0 && narrowPage.body.readingBottom == 1);
            yes(narrowPage.image.getPixel(5, 1) == rawPaper && narrowPage.image.getPixel(6, 1) == rawPaper);
            yes(narrowPage.image.getPixel(19, 1) == rawPaper);
            yes(narrowPage.image.getPixel(10, 5) == ink);
            PdfSession.RenderedPage narrowSplit = session.renderPage(0, 10, 20, narrowed,
                    new PdfPageSections.Settings(true, .2f, .2f), enhanced, () -> true);
            yes(Math.abs(narrowSplit.contentRatio - .8f) < .001f);
            yes(narrowSplit.body.top > 0 && narrowSplit.body.bottom < 1);
            PdfSession.RenderedPage halfSplit = session.renderPage(0, 20, 20, full.withScanWidth(.5f),
                    new PdfPageSections.Settings(true, .2f, .2f), PdfImageFilter.defaults(), () -> true);
            yes(halfSplit.body.contentLeft == .25f && halfSplit.body.contentRight == .75f);
            yes(halfSplit.body.readingTop == halfSplit.body.top && halfSplit.body.readingBottom == halfSplit.body.bottom);
            yes(halfSplit.image.getPixel(0, 10) == rawPaper && halfSplit.image.getPixel(10, 10) == ink);
            halfSplit.image.recycle();
            narrowPage.image.recycle(); narrowSplit.image.recycle();
            PageLayout.Settings trimmed = new PageLayout.Settings(2, 0, .1f, 0, .1f, 0);
            PdfSession.RenderedPage trimmedPage = session.renderPage(0, 10, 20, trimmed, normal, PdfImageFilter.defaults(), () -> true);
            yes(Math.abs(trimmedPage.contentRatio - .8f) < .001f); trimmedPage.image.recycle();
            PageLayout.Settings correctedCrop = trimmed.withScanWidth(1.5f);
            PdfSession.RenderedPage correctedFiltered = session.renderPage(0, 24, 20, correctedCrop, normal, enhanced, () -> true);
            yes(Math.abs(correctedFiltered.contentRatio - 1.2f) < .001f);
            yes(correctedFiltered.image.getPixel(12, 10) != correctedFiltered.image.getPixel(0, 0));
            correctedFiltered.image.recycle();
            yes(original.getPixel(0, 0) == rawPaper && original.getPixel(0, 5) == rawPaper && original.getPixel(0, 19) == rawPaper);
            yes(original.getPixel(5, 10) == ink);
            Bitmap originalTile = session.renderTile(new MagnifierTile(0, 20, 40, 0, 0), originalPage.detail, () -> true);
            yes(originalTile.getPixel(0, 0) == rawPaper && originalTile.getPixel(0, 39) == rawPaper);
            yes(originalTile.getPixel(10, 20) == ink);
            original.recycle(); originalTile.recycle();
            Bitmap filtered = session.render(0, 10, 20, full, normal, enhanced, () -> true);
            int paper = filtered.getPixel(0, 5);
            yes(paper != rawPaper && filtered.getPixel(0, 0) == paper && filtered.getPixel(0, 19) == paper);
            yes((filtered.getPixel(5, 10) & 255) < (paper & 255));
            PdfPageSections.Settings separated = new PdfPageSections.Settings(true, .2f, .2f);
            PdfSession.RenderedPage splitPage = session.renderPage(0, 10, 20, full, separated, enhanced, () -> true);
            Bitmap split = splitPage.image; yes(splitPage.body.top == .35f && splitPage.body.bottom == .65f);
            MagnifierTarget forward = MagnifierTarget.afterTurn(1, false, 0, 1, 0, 40, 1000, 1000, 500, 1000, 500, 100, splitPage.body);
            yes(forward.left == 0 && forward.top == 390);
            MagnifierTarget backward = MagnifierTarget.afterTurn(-1, false, 0, 1, 0, 40, 1000, 1000, 500, 1000, 500, 100, splitPage.body);
            yes(backward.right() == 1000 && backward.bottom() == 690);
            yes(split.getPixel(0, 0) == paper && split.getPixel(0, 4) == paper && split.getPixel(0, 19) == paper);
            yes((split.getPixel(5, 10) & 255) < (paper & 255));
            Bitmap manual = session.render(0, 10, 20, full, new PdfPageSections.Settings(true, .2f, .2f, .5f, .5f), enhanced, () -> true);
            yes(manual.getPixel(0, 0) == paper && manual.getPixel(0, 19) == paper && (manual.getPixel(5, 10) & 255) < (paper & 255));
            Bitmap gray = session.render(0, 10, 20, full, separated, new PdfImageFilter.Settings(2, 25, 5, 50, 0), () -> true);
            int grayPaper = gray.getPixel(0, 4);
            yes(((grayPaper >>> 16) & 255) == ((grayPaper >>> 8) & 255) && ((grayPaper >>> 8) & 255) == (grayPaper & 255));
            yes(gray.getPixel(0, 0) == grayPaper && gray.getPixel(0, 19) == grayPaper);
            Bitmap stripes = new Bitmap(10, 10);
            for (int y = 0; y < 10; y++) for (int x = 0; x < 10; x++) stripes.setPixel(x, y, 0xff000000 | (y * 20 << 16) | (x * 20));
            PdfRenderer.fixture = stripes;
            PdfSession.RenderedPage compactPage = session.renderPage(0, 10, 8, full, new PdfPageSections.Settings(true, .2f, .2f, .5f, .5f), PdfImageFilter.defaults(), () -> true);
            yes(Math.abs(compactPage.contentRatio - 1.25f) < .001f);
            Bitmap compact = compactPage.image; yes(compactPage.body.top == .125f && compactPage.body.bottom == .875f);
            for (int y = 0; y < 8; y++) for (int x = 0; x < 10; x++) yes(compact.getPixel(x, y) == stripes.getPixel(x, y + 1));
            PdfRenderer.fixture = page;
            boolean cancelled = false;
            try { session.render(0, 10, 20, full, separated, enhanced, () -> false); }
            catch (CancellationException expected) { cancelled = true; }
            yes(cancelled); yes(page.getPixel(0, 0) == rawPaper && page.getPixel(5, 5) == ink);
            try (PdfThumbnailSession thumbnail = new PdfThumbnailSession(cache)) {
                yes(thumbnail.matches(cache));
                Bitmap preview = thumbnail.render(0, 10, 20, () -> true);
                yes(preview.getPixel(0, 0) == 0xffffffff && preview.getPixel(0, 5) == rawPaper && preview.getPixel(5, 10) == ink);
                preview.recycle();
                boolean previewCancelled = false;
                try { thumbnail.render(0, 10, 20, () -> false); } catch (CancellationException expected) { previewCancelled = true; }
                yes(previewCancelled);
                final int[] checks = {0}; previewCancelled = false;
                try { thumbnail.render(0, 10, 20, () -> checks[0]++ == 0); } catch (CancellationException expected) { previewCancelled = true; }
                yes(previewCancelled && Bitmap.lastCreated.recycled);
            }
            documentTiles(session, full, normal);
            reuseRenderedSpread(session, full, normal, enhanced);
            yes(cache.exists()); // The preview never owns or deletes the active document.
        }
        yes(!cache.exists());
        System.out.println("PASS " + checks + " PDF page, document-detail, filter and section checks");
    }
    private static void reuseRenderedSpread(PdfSession session, PageLayout.Settings crop,
                                            PdfPageSections.Settings sections, PdfImageFilter.Settings enhanced) {
        PdfRenderer.fixturePageCount = 8;
        try {
            int opened = PdfRenderer.opened;
            PdfImageFilter.Settings original = PdfImageFilter.defaults();
            PdfSession.RenderedSpread first = session.renderSpread(0, 5, 0, 10, 20, crop, sections, original, () -> true);
            yes(PdfRenderer.opened == opened + 6);
            SharedResource<Map<Integer, Bitmap>> frame = first.images.retain();
            Bitmap outgoing = frame.value().get(0);
            Bitmap shared = frame.value().get(2);
            first.close();

            try (PdfSession.RenderedSpread second = session.renderSpread(2, 7, 2, 10, 20, crop, sections, original, () -> true)) {
                yes(PdfRenderer.opened == opened + 8);
                yes(second.images.value().get(2) == shared);
                yes(!outgoing.recycled && !shared.recycled);
                frame.close();
                yes(outgoing.recycled && !shared.recycled);

                try (PdfSession.RenderedSpread backward = session.renderSpread(0, 5, 0, 10, 20, crop, sections, original, () -> true)) {
                    yes(PdfRenderer.opened == opened + 10);
                    yes(backward.images.value().get(2) == shared);
                }
                boolean cancelled = false;
                int[] checks = {0};
                try {
                    session.renderSpread(0, 5, 0, 10, 20, crop, sections, original, () -> checks[0]++ < 4).close();
                } catch (CancellationException expected) {
                    cancelled = true;
                }
                yes(cancelled && !shared.recycled && PdfRenderer.opened == opened + 10);
                try (PdfSession.RenderedSpread filtered = session.renderSpread(0, 5, 0, 10, 20, crop, sections, enhanced, () -> true)) {
                    yes(PdfRenderer.opened == opened + 16);
                    yes(filtered.images.value().get(2) != shared && !shared.recycled);
                }
                try (PdfSession.RenderedSpread resized = session.renderSpread(0, 5, 0, 20, 10, crop, sections, enhanced, () -> true)) {
                    yes(PdfRenderer.opened == opened + 22);
                    yes(resized.images.value().get(2).getWidth() == 20);
                }
            }
            yes(shared.recycled);
        } finally {
            PdfRenderer.fixturePageCount = 0;
        }
    }
    private static void documentTiles(PdfSession session, PageLayout.Settings full, PdfPageSections.Settings normal) {
        // A 4:1 reduction samples only dark stripes. The white ones must survive in the lens.
        Bitmap original = new Bitmap(832, 144);
        for (int y = 0; y < 144; y++) for (int x = 0; x < 832; x++)
            original.setPixel(x, y, (x & 1) == 0 ? 0xff223344 : 0xffffffff);
        PdfRenderer.fixture = original;
        PdfSession.RenderedPage base = session.renderPage(0, 208, 36, full, normal, PdfImageFilter.defaults(), () -> true);
        MagnifierTile middle = new MagnifierTile(0, 832, 144, 384, 0);
        Bitmap detail = session.renderTile(middle, base.detail, () -> true);
        yes(base.image.getPixel(96, 4) == base.image.getPixel(97, 4));
        yes(detail.getPixel(0, 16) == 0xff223344 && detail.getPixel(1, 16) == 0xffffffff);
        base.image.recycle(); detail.recycle();

        // Different local paper tones and a high-frequency edge at the boundary of two tiles.
        for (int y = 0; y < 144; y++) for (int x = 0; x < 832; x++)
            original.setPixel(x, y, x > 600 ? 0xffdbceb5 : (x + y) % 13 == 0 ? 0xff342b2a : 0xff8e7982);
        PdfImageFilter.Settings color = new PdfImageFilter.Settings(1, 23, 6, 110, 140);
        base = session.renderPage(0, 208, 36, full, normal, color, () -> true);
        Bitmap reference = session.render(0, 832, 144, full, normal, color, () -> true);
        int opens = PdfRenderer.opened;
        for (int left = 0; left < 832; left += MagnifierTile.EDGE) {
            detail = session.renderTile(new MagnifierTile(0, 832, 144, left, 0), base.detail, () -> true);
            for (int y = 0; y < detail.getHeight(); y++) for (int x = 0; x < detail.getWidth(); x++)
                yes(detail.getPixel(x, y) == reference.getPixel(left + x, y));
            detail.recycle();
        }
        yes(PdfRenderer.opened == opens + 1);
        base.image.recycle(); reference.recycle();

        // Compare every placed slice and the untouched paper gaps after asymmetric mirrored crop.
        PdfRenderer.secondFixture = original;
        PageLayout.Settings crop = new PageLayout.Settings(2, 0, .125f, 0, .25f, 0, true).withScanWidth(.5f);
        PdfPageSections.Settings sections = new PdfPageSections.Settings(true, .25f, .25f, .5f, .5f);
        PdfImageFilter.Settings gray = new PdfImageFilter.Settings(2, 0, 4, 40, 0);
        for (int index = 0; index < 2; index++) {
            base = session.renderPage(index, 260, 240, crop, sections, gray, () -> true);
            detail = session.renderTile(new MagnifierTile(index, 260, 240, 0, 0), base.detail, () -> true);
            for (int y = 0; y < 240; y++) for (int x = 0; x < 260; x++)
                yes(detail.getPixel(x, y) == base.image.getPixel(x, y));
            base.image.recycle(); detail.recycle();
        }
        PdfRenderer.secondFixture = null;
    }
}
