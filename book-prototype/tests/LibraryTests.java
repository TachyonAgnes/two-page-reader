// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.SharedPreferences;
import java.util.*;
import java.util.concurrent.*;

/** Actual catalog persistence exercised with a host-only SharedPreferences implementation. */
public final class LibraryTests {
    private static int checks;
    private static void yes(boolean value) { checks++; if (!value) throw new AssertionError("check " + checks); }
    public static void main(String[] args) throws Exception {
        FakePrefs lens = new FakePrefs();
        FakePrefs feedback = new FakePrefs();
        yes(!FeedbackPreferences.pageSound(feedback) && !FeedbackPreferences.magnifierHaptic(feedback));
        FeedbackPreferences.savePageSound(feedback, true);
        yes(FeedbackPreferences.pageSound(feedback) && !FeedbackPreferences.magnifierHaptic(feedback));
        FeedbackPreferences.saveMagnifierHaptic(feedback, true);
        yes(FeedbackPreferences.pageSound(feedback) && FeedbackPreferences.magnifierHaptic(feedback));
        FeedbackPreferences.savePageSound(feedback, false);
        yes(!FeedbackPreferences.pageSound(feedback) && FeedbackPreferences.magnifierHaptic(feedback));
        yes(FeedbackPreferences.hapticFrequency(feedback) == 50);
        FeedbackPreferences.saveHapticFrequency(feedback, 200); yes(FeedbackPreferences.hapticFrequency(feedback) == 100);
        FeedbackPreferences.saveHapticFrequency(feedback, -1); yes(FeedbackPreferences.hapticFrequency(feedback) == 0);
        HapticGate gate = new HapticGate();
        yes(gate.move(0, 40, 50) == 0 && gate.move(500, 59, 50) == 0);
        float slow = gate.move(1000, 1, 50); yes(slow > 0);
        yes(gate.move(1100, 100, 50) == 0 && gate.move(1400, 1, 50) > 0);
        gate.reset(); yes(gate.move(2000, 50, 50) == 0); float fast = gate.move(2200, 50, 50); yes(fast > slow);
        gate.reset(); yes(gate.move(0, 50, 0) == 0 && gate.move(100, 50, 0) == 0);
        gate.reset(); yes(gate.move(0, 50, 100) > 0);
        gate.reset(); yes(gate.move(0, 60, 50) == 0 && gate.move(1300, 60, 50) == 0);
        FakePrefs previousTrackball = new FakePrefs();
        previousTrackball.edit().putInt("lens.trackball.flickSensitivity", 88).putInt("lens.trackball.moveSpeed", 100).apply();
        yes(LensSizePreferences.trackballSpeed(previousTrackball) == 50);
        previousTrackball.edit().putInt("lens.trackball.flickSensitivity", 30).putInt("lens.trackball.moveSpeed", 40).apply();
        yes(LensSizePreferences.trackballSpeed(previousTrackball) == 20);
        yes(LensSizePreferences.trackballSize(lens) == 42);
        LensSizePreferences.saveTrackballSize(lens, 5);
        yes(LensSizePreferences.trackballSize(lens) == 28);
        LensSizePreferences.saveTrackballSize(lens, 100);
        yes(LensSizePreferences.trackballSize(lens) == 70);
        yes(LensSizePreferences.trackballSpeed(lens) == 50);
        yes(LensSizePreferences.trackballDeadZone(lens) == 10);
        LensSizePreferences.saveTrackballDeadZone(lens, 75);
        yes(LensSizePreferences.trackballDeadZone(lens) == 75);
        LensSizePreferences.saveTrackballDeadZone(lens, 500);
        yes(LensSizePreferences.trackballDeadZone(lens) == 100);
        LensSizePreferences.saveTrackballDeadZone(lens, -1);
        yes(LensSizePreferences.trackballDeadZone(lens) == 0);
        LensSizePreferences.saveTrackballSpeed(lens, 20);
        yes(LensSizePreferences.trackballSpeed(lens) == 20);
        LensSizePreferences.saveTrackballSpeed(lens, 120);
        yes(LensSizePreferences.trackballSpeed(lens) == 100);
        yes(LensSizePreferences.trackballMode(lens) == LensSizePreferences.TRACKBALL_AUTO);
        LensSizePreferences.saveTrackballMode(lens, LensSizePreferences.TRACKBALL_FREE);
        yes(LensSizePreferences.trackballMode(lens) == LensSizePreferences.TRACKBALL_FREE);
        lens.edit().putInt("lens.trackball.mode", 42).apply();
        yes(LensSizePreferences.trackballMode(lens) == LensSizePreferences.TRACKBALL_AUTO);
        FakePrefs profiles = new FakePrefs();
        profiles.edit().putInt("lens.trackball.mode", LensSizePreferences.TRACKBALL_FREE).apply();
        for (int profile = 0; profile < 4; profile++) yes(LensSizePreferences.trackballMode(profiles, profile) == LensSizePreferences.TRACKBALL_FREE);
        LensSizePreferences.saveTrackballMode(profiles, 1, LensSizePreferences.TRACKBALL_SPREAD);
        LensSizePreferences.saveTrackballMode(profiles, 3, LensSizePreferences.TRACKBALL_AUTO);
        yes(LensSizePreferences.trackballMode(profiles, 0) == LensSizePreferences.TRACKBALL_FREE);
        yes(LensSizePreferences.trackballMode(profiles, 1) == LensSizePreferences.TRACKBALL_SPREAD);
        yes(LensSizePreferences.trackballMode(profiles, 2) == LensSizePreferences.TRACKBALL_FREE);
        yes(LensSizePreferences.trackballMode(profiles, 3) == LensSizePreferences.TRACKBALL_AUTO);
        yes(LensSizePreferences.trackballManualMode(profiles, 1) == LensSizePreferences.TRACKBALL_SPREAD);
        LensSizePreferences.saveTrackballMode(profiles, 1, LensSizePreferences.TRACKBALL_FREE);
        LensSizePreferences.saveTrackballMode(profiles, 1, LensSizePreferences.TRACKBALL_AUTO);
        yes(LensSizePreferences.trackballManualMode(profiles, 1) == LensSizePreferences.TRACKBALL_FREE);
        yes(LensSizePreferences.trackballManualMode(profiles, 2) == LensSizePreferences.TRACKBALL_FREE);
        LensSizePreferences.saveTrackballMode(profiles, 2, LensSizePreferences.TRACKBALL_AUTO);
        yes(LensSizePreferences.trackballManualMode(profiles, 2) == LensSizePreferences.TRACKBALL_FREE);
        yes(LensSizePreferences.trackballManualMode(new FakePrefs(), 3) == LensSizePreferences.TRACKBALL_SPREAD);
        LensSizePreferences.saveTrackballMode(profiles, 1, LensSizePreferences.trackballManualMode(profiles, 1));
        yes(LensSizePreferences.trackballMode(profiles, 1) == LensSizePreferences.TRACKBALL_FREE);
        LensSizePreferences.saveProfileGrip(profiles, 0, .1f, .2f);
        LensSizePreferences.saveProfileGrip(profiles, 2, .7f, .8f);
        yes(LensSizePreferences.profileGripFraction(profiles, 0, true) == .1f);
        yes(LensSizePreferences.profileGripFraction(profiles, 2, true) == .7f);
        yes(LensSizePreferences.profileGripFraction(profiles, 1, true) == .86f);
        FakePrefs profileHeight = new FakePrefs();
        yes(!LensSizePreferences.hasProfileHeight(profileHeight, 0));
        LensSizePreferences.saveMode(profileHeight, LensGeometry.TOP);
        LensSizePreferences.saveFloatingSize(profileHeight, 280, 180, true);
        yes(!LensSizePreferences.hasProfileHeight(profileHeight, 0));
        LensSizePreferences.saveProfileHeight(profileHeight, 0, 250);
        LensSizePreferences.saveProfileHeight(profileHeight, 2, 500);
        LensSizePreferences.saveMode(profileHeight, LensGeometry.TOP);
        LensSizePreferences.saveFloatingSize(profileHeight, 280, 250, true);
        yes(LensSizePreferences.profileHeight(profileHeight, 0) == 250);
        yes(LensSizePreferences.profileHeight(profileHeight, 2) == 500);
        yes(!LensSizePreferences.hasProfileHeight(profileHeight, 1));
        FakePrefs migratedHeight = new FakePrefs();
        migratedHeight.edit().putFloat("lens.height.dp", 220).apply();
        yes(LensSizePreferences.hasProfileHeight(migratedHeight, 3));
        yes(LensSizePreferences.profileHeight(migratedHeight, 3) == 220);
        LensSizePreferences.saveFloatingSize(migratedHeight, 306, 147, false);
        LensSizePreferences.saveMode(migratedHeight, LensGeometry.TOP);
        LensSizePreferences.saveProfileHeight(migratedHeight, 2, 290);
        yes(LensSizePreferences.profileHeight(migratedHeight, 3) == 220 && LensSizePreferences.height(migratedHeight) == 147);
        yes(LensSizePreferences.profileHeight(migratedHeight, 2) == 290 && LensSizePreferences.width(migratedHeight) == 306);
        yes(LensSizePreferences.sideFraction(migratedHeight) == 0);
        LensSizePreferences.saveSideFraction(migratedHeight, .4f);
        yes(LensSizePreferences.sideFraction(migratedHeight) == .4f && LensSizePreferences.profileHeight(migratedHeight, 2) == 290);
        yes(LensSizePreferences.width(lens) == 280 && LensSizePreferences.height(lens) == 180);
        yes(LensSizePreferences.floatingZoom(lens) == 2f);
        LensSizePreferences.saveFloatingZoom(lens, 3.25f);
        yes(LensSizePreferences.floatingZoom(lens) == 3.25f);
        yes(LensSizePreferences.width(lens) == 280 && LensSizePreferences.height(lens) == 180);
        LensSizePreferences.saveFloatingZoom(lens, .5f);
        yes(LensSizePreferences.floatingZoom(lens) == 1f);
        LensSizePreferences.saveFloatingZoom(lens, 7f);
        yes(LensSizePreferences.floatingZoom(lens) == 4f);
        LensSizePreferences.saveFloatingZoom(lens, Float.NaN);
        yes(LensSizePreferences.floatingZoom(lens) == 2f);
        yes(LensSizePreferences.pageWidth(lens) && LensSizePreferences.mode(lens) == LensGeometry.FLOATING);
        yes(LensSizePreferences.gripFraction(lens, true, true) == .86f && LensSizePreferences.gripFraction(lens, true, false) == .90f);
        LensSizePreferences.saveGrip(lens, true, .18f, .74f);
        yes(LensSizePreferences.gripFraction(lens, false, true) == .18f && LensSizePreferences.gripFraction(lens, false, false) == .74f);
        LensSizePreferences.saveGrip(lens, false, .81f, .24f);
        yes(LensSizePreferences.gripFraction(lens, true, true) == .18f && LensSizePreferences.gripFraction(lens, true, false) == .74f);
        yes(LensSizePreferences.gripFraction(lens, false, true) == .81f && LensSizePreferences.gripFraction(lens, false, false) == .24f);
        LensSizePreferences.saveFloatingSize(lens, 340, 160, true);
        yes(LensSizePreferences.width(lens) == 340 && LensSizePreferences.height(lens) == 160);
        yes(!lens.contains("lens.x") && !lens.contains("lens.y") && !lens.contains("lens.targetX") && !lens.contains("lens.targetY"));
        LensSizePreferences.saveFloatingSize(lens, Float.NaN, Float.POSITIVE_INFINITY, true);
        yes(LensSizePreferences.width(lens) == 280 && LensSizePreferences.height(lens) == 180);
        LensSizePreferences.saveFloatingSize(lens, 1, 2000, true);
        yes(LensSizePreferences.width(lens) == 96 && LensSizePreferences.height(lens) == 1200);
        LensSizePreferences.saveFloatingSize(lens, 1800, 160, true);
        yes(LensSizePreferences.width(lens) == 1800);
        LensSizePreferences.saveFloatingSize(lens, 5000, 160, true);
        yes(LensSizePreferences.width(lens) == 4096);
        LensSizePreferences.saveMode(lens, LensGeometry.BOTTOM);
        LensSizePreferences.saveFloatingSize(lens, 340, 160, false);
        yes(!LensSizePreferences.pageWidth(lens) && LensSizePreferences.mode(lens) == LensGeometry.BOTTOM);
        yes(LensSizePreferences.width(lens) == 340 && LensSizePreferences.height(lens) == 160);
        LensSizePreferences.saveMode(lens, LensGeometry.TOP);
        LensSizePreferences.saveFloatingSize(lens, 340, 160, true);
        yes(LensSizePreferences.pageWidth(lens) && LensSizePreferences.mode(lens) == LensGeometry.TOP);
        lens.edit().putInt("lens.mode", 99).apply(); yes(LensSizePreferences.mode(lens) == LensGeometry.FLOATING);
        FakePrefs olderLens = new FakePrefs(); olderLens.edit().putFloat("lens.width.dp", 340).putFloat("lens.height.dp", 160).putBoolean("lens.pageWidth", false).apply();
        yes(LensSizePreferences.pageWidth(olderLens) && LensSizePreferences.mode(olderLens) == LensGeometry.FLOATING);
        yes(LensSizePreferences.width(olderLens) == 340 && LensSizePreferences.height(olderLens) == 160);
        LensSizePreferences.saveMode(olderLens, LensGeometry.BOTTOM);
        LensSizePreferences.saveFloatingSize(olderLens, 340, 160, false);
        yes(!LensSizePreferences.pageWidth(olderLens) && LensSizePreferences.mode(olderLens) == LensGeometry.BOTTOM);
        FakePrefs pairing = new FakePrefs();
        yes(PagePairingPreferences.load(pairing, "content://a"));
        pairing.edit().putBoolean("cover", false).apply();
        yes(!PagePairingPreferences.load(pairing, "content://a") && !PagePairingPreferences.load(pairing, "content://b"));
        PagePairingPreferences.save(pairing, "content://a", true);
        yes(PagePairingPreferences.load(pairing, "content://a") && !PagePairingPreferences.load(pairing, "content://b"));
        PagePairingPreferences.save(pairing, "content://b", false); pairing.edit().putBoolean("cover", true).apply();
        yes(PagePairingPreferences.load(pairing, "content://a") && !PagePairingPreferences.load(pairing, "content://b"));
        yes(PagePairingPreferences.load(pairing, "content://new"));
        yes(PagePairingPreferences.hasOverride(pairing, "content://b"));
        PagePairingPreferences.clear(pairing, "content://b");
        yes(!PagePairingPreferences.hasOverride(pairing, "content://b") && PagePairingPreferences.load(pairing, "content://b"));
        FakePrefs pagePrefs = new FakePrefs();
        yes(PageSettingsPreferences.scanWidth(pagePrefs, "book-a") == 1f);
        PageSettingsPreferences.saveScanWidth(pagePrefs, "book-a", .8f);
        yes(PageSettingsPreferences.scanWidth(pagePrefs, "book-a") == .8f);
        yes(PageSettingsPreferences.scanWidth(pagePrefs, "book-b") == 1f);
        PageSettingsPreferences.clearScanWidth(pagePrefs.edit(), "book-a").apply();
        yes(PageSettingsPreferences.scanWidth(pagePrefs, "book-a") == 1f);
        PageSettingsPreferences.saveScanWidth(pagePrefs, "book-a", .5f);
        yes(PageSettingsPreferences.scanWidth(pagePrefs, "book-a") == .5f);
        PageSettingsPreferences.saveScanWidth(pagePrefs, "book-a", 1.5f);
        yes(PageSettingsPreferences.scanWidth(pagePrefs, "book-a") == 1.5f);
        boolean invalidScan = false;
        try { PageSettingsPreferences.saveScanWidth(pagePrefs, "book-a", Float.NaN); } catch (IllegalArgumentException expected) { invalidScan = true; }
        yes(invalidScan && PageSettingsPreferences.scanWidth(pagePrefs, "book-a") == 1.5f);
        String globalPage = PageSettingsPreferences.globalProfile("portrait");
        String bookPage = "page.1:a.portrait.";
        PageLayout.Settings globalLayout = new PageLayout.Settings(2, .7f, .1f, .2f, .1f, .2f, true);
        PageSettingsPreferences.save(pagePrefs, globalPage, globalLayout);
        yes(PageSettingsPreferences.loadBook(pagePrefs, bookPage).cropMode == 1);
        yes(PageSettingsPreferences.load(pagePrefs, bookPage, globalPage).cropMode == 2);
        pagePrefs.edit().putFloat("page.1:c.portrait.left", .1f).apply();
        yes(PageSettingsPreferences.load(pagePrefs, "page.1:c.portrait.", globalPage).cropMode == 1);
        yes(PageSettingsPreferences.load(pagePrefs, "page.1:b.landscape.", PageSettingsPreferences.globalProfile("landscape")).cropMode == 1);
        PageLayout.Settings bookLayout = new PageLayout.Settings(0, 0, 0, 0, 0, 0, false);
        PageSettingsPreferences.save(pagePrefs, bookPage, bookLayout);
        yes(PageSettingsPreferences.load(pagePrefs, bookPage, globalPage).cropMode == 0);
        yes(PageSettingsPreferences.load(pagePrefs, bookPage, PageSettingsPreferences.globalProfile("landscape")).cropMode == 0);
        PageSettingsPreferences.clear(pagePrefs, bookPage);
        yes(PageSettingsPreferences.load(pagePrefs, bookPage, globalPage).cropMode == 2);
        // Editing or resetting crop settings must never erase the separate scan adjustment.
        PageSettingsPreferences.saveScanWidth(pagePrefs, "book-a", .8f);
        PageSettingsPreferences.save(pagePrefs, bookPage, bookLayout);
        PageSettingsPreferences.clear(pagePrefs, bookPage);
        yes(PageSettingsPreferences.scanWidth(pagePrefs, "book-a") == .8f);
        PdfPageSections.Settings globalSections = new PdfPageSections.Settings(true, .2f, .1f, .3f, .4f);
        PdfSectionsPreferences.save(pagePrefs, globalPage, globalSections);
        yes(!PdfSectionsPreferences.load(pagePrefs, bookPage).enabled);
        yes(PdfSectionsPreferences.load(pagePrefs, bookPage, globalPage).enabled);
        pagePrefs.edit().putFloat("page.1:c.portrait.pdf.sections.header", .2f).apply();
        yes(!PdfSectionsPreferences.load(pagePrefs, "page.1:c.portrait.", globalPage).enabled);
        yes(!PdfSectionsPreferences.load(pagePrefs, "page.1:b.landscape.", PageSettingsPreferences.globalProfile("landscape")).enabled);
        PdfSectionsPreferences.save(pagePrefs, bookPage, PdfPageSections.defaults());
        yes(!PdfSectionsPreferences.load(pagePrefs, bookPage, globalPage).enabled);
        PdfSectionsPreferences.clear(pagePrefs, bookPage);
        yes(PdfSectionsPreferences.load(pagePrefs, bookPage, globalPage).enabled);
        FakePrefs filters = new FakePrefs();
        FakePrefs textPrefs = new FakePrefs(); textPrefs.edit().putInt("textSizeSp", 23).apply();
        TextReadingStyle textDefault = TextStylePreferences.load(textPrefs);
        yes(textDefault.size == 23 && textDefault.font == 0 && textDefault.spacing == 135 && textDefault.paper == 0 && textDefault.ink == 0);
        TextReadingStyle chosenStyle = textDefault.withFont(2).withSpacing(175).withCustomPaper(0xfff0e5d0).withCustomInk(0xff332211);
        TextStylePreferences.save(textPrefs, chosenStyle); TextReadingStyle savedStyle = TextStylePreferences.load(textPrefs);
        yes(savedStyle.size == 23 && savedStyle.font == 2 && savedStyle.spacing == 175 && savedStyle.paper == 4 && savedStyle.ink == 4);
        yes(savedStyle.customPaper == 0xfff0e5d0 && savedStyle.customInk == 0xff332211 && textPrefs.getInt("textSizeSp", 0) == 23);
        PdfImageFilter.Settings colorPreset = new PdfImageFilter.Settings(1, 65, -10, 70, 45);
        PdfImageFilter.Settings grayPreset = new PdfImageFilter.Settings(2, 300, 120, 0, 300);
        PdfFilterPreferences.savePresets(filters, colorPreset, grayPreset);
        yes(!PdfFilterPreferences.load(filters, "content://a").enabled());
        yes(PdfFilterPreferences.bookPreset(filters, "content://a", 1).contrast == 65);
        yes(PdfFilterPreferences.bookPreset(filters, "content://a", 2).contrast == 300);
        PdfImageFilter.Settings localColor = new PdfImageFilter.Settings(1, 80, -20, 60, 40);
        PdfFilterPreferences.saveBook(filters, "content://a", 1, localColor, grayPreset, true, false);
        yes(PdfFilterPreferences.load(filters, "content://a").mode == 1 && PdfFilterPreferences.load(filters, "content://a").contrast == 80);
        PdfFilterPreferences.saveBook(filters, "content://a", 2, localColor, grayPreset, false, false);
        yes(PdfFilterPreferences.load(filters, "content://a").mode == 2 && PdfFilterPreferences.load(filters, "content://a").contrast == 300);
        yes(PdfFilterPreferences.bookPreset(filters, "content://a", 1).contrast == 80);
        PdfFilterPreferences.saveBook(filters, "content://a", 0, localColor, grayPreset, false, false);
        yes(!PdfFilterPreferences.load(filters, "content://a").enabled() && PdfFilterPreferences.bookPreset(filters, "content://a", 1).contrast == 80);
        PdfFilterPreferences.clear(filters, "content://a");
        yes(!PdfFilterPreferences.load(filters, "content://a").enabled() && PdfFilterPreferences.bookPreset(filters, "content://a", 1).contrast == 65);
        yes(!PdfFilterPreferences.load(filters, "content://b").enabled());
        FakePrefs oldFilter = new FakePrefs();
        oldFilter.edit().putInt("pdf.filter.global.mode", 2).putInt("pdf.filter.global.contrast", 99)
                .putInt("pdf.filter.global.brightness", 7).putInt("book.10:old-custom.pdf.filter.mode", 1)
                .putInt("book.10:old-custom.pdf.filter.contrast", 33).apply();
        PdfFilterPreferences.migrate(oldFilter, Arrays.asList("already-read", "old-custom"));
        yes(PdfFilterPreferences.load(oldFilter, "already-read").mode == 2 && PdfFilterPreferences.load(oldFilter, "already-read").contrast == 99);
        yes(PdfFilterPreferences.load(oldFilter, "old-custom").mode == 1 && PdfFilterPreferences.load(oldFilter, "old-custom").contrast == 33);
        yes(!PdfFilterPreferences.load(oldFilter, "newly-opened").enabled());
        yes(PdfFilterPreferences.globalPreset(oldFilter, 1).contrast == 99 && PdfFilterPreferences.globalPreset(oldFilter, 2).contrast == 99);
        PdfFilterPreferences.migrate(oldFilter, Arrays.asList("newly-opened"));
        yes(!PdfFilterPreferences.load(oldFilter, "newly-opened").enabled());
        FakePrefs sections = new FakePrefs(); String portrait = "book-a.portrait.", landscape = "book-a.landscape.";
        sections.edit().putBoolean(portrait + "pdf.sections.enabled", true).putFloat(portrait + "pdf.sections.header", .2f)
                .putFloat(portrait + "pdf.sections.footer", .15f).putBoolean(portrait + "pdf.sections.strong", true).apply();
        PdfPageSections.Settings oldSections = PdfSectionsPreferences.load(sections, portrait);
        yes(oldSections.enabled && oldSections.header == .2f && oldSections.footer == .15f && oldSections.headerTrim == 0 && oldSections.footerTrim == 0);
        PdfSectionsPreferences.save(sections, portrait, new PdfPageSections.Settings(true, .2f, .15f, .3f, .4f));
        PdfPageSections.Settings savedSections = PdfSectionsPreferences.load(sections, portrait);
        yes(savedSections.headerTrim == .3f && savedSections.footerTrim == .4f && !sections.contains(portrait + "pdf.sections.strong"));
        yes(!PdfSectionsPreferences.load(sections, landscape).enabled);
        sections.edit().putFloat(portrait + "pdf.sections.headerTrim", Float.NaN).apply();
        yes(!PdfSectionsPreferences.load(sections, portrait).enabled);
        FakePrefs prefs = new FakePrefs(); LibraryStore store = new LibraryStore(prefs);
        store.migrateLegacy("content://old/book", 17); LibraryStore.Book old = store.find("content://old/book");
        yes(old != null && old.page == 17 && old.lastOpened > 0);
        store.remove(old.uri); store.migrateLegacy("content://old/book", 17); yes(store.find(old.uri) == null);
        Runnable brokenObserver = () -> { throw new IllegalStateException("detached observer"); };
        LibraryStore.listen(brokenObserver);
        try { store.addAll(Collections.singletonList(new LibraryStore.Import("observer-test", "Observer", null, "", ""))); }
        finally { LibraryStore.unlisten(brokenObserver); }
        yes(store.find("observer-test") != null); store.remove("observer-test");
        store.addAll(Arrays.asList(new LibraryStore.Import("content://a", "Beta.pdf", null, "root:1", "文学"),
                new LibraryStore.Import("content://b", "alpha.pdf", null, "root:2", "技术")));
        store.opened("content://a", "Beta.pdf", 4, 100, 1000);
        store.saveProgress("content://a", 37, 100); store.favorite("content://a", true);
        store.status("content://a", LibraryCatalog.Status.ON_HOLD);
        store.opened("content://b", "alpha.pdf", 8, 20, 2000); store.saveProgress("content://b", 11, 20);
        store.addAll(Collections.singletonList(new LibraryStore.Import("content://a", "Beta renamed.pdf", null, "root:1", "文学")));
        LibraryStore.Book a = store.find("content://a"), b = store.find("content://b");
        yes(a.page == 37 && a.pages == 100 && a.favorite && a.status == LibraryCatalog.Status.ON_HOLD);
        yes(a.title.equals("Beta renamed.pdf") && b.page == 11 && b.pages == 20);
        List<LibraryStore.Book> recent = LibraryCatalog.select(store.all(), LibraryCatalog.Filter.RECENT, "", false, null);
        yes(recent.size() == 2 && recent.get(0).uri.equals("content://b"));
        List<LibraryStore.Book> byName = LibraryCatalog.select(store.all(), LibraryCatalog.Filter.ALL, "", true, null);
        yes(byName.get(0).uri.equals("content://b"));
        yes(LibraryCatalog.select(store.all(), LibraryCatalog.Filter.FAVORITE, "beta", false, null).size() == 1);
        yes(LibraryCatalog.select(store.all(), LibraryCatalog.Filter.ALL, "", false, "root:2").get(0).uri.equals("content://b"));
        yes(LibraryCatalog.select(store.all(), LibraryCatalog.Filter.COMPLETED, "", false, null).isEmpty());
        store.saveProgress("content://missing", 5, 10); yes(store.find("content://missing") == null);
        store.remove("content://a"); yes(store.find("content://a") == null && store.find("content://b") != null);
        store.addAll(Collections.singletonList(new LibraryStore.Import("content://copy", "copy.pdf", "owned.pdf", "", "单独添加")));
        store.addAll(Collections.singletonList(new LibraryStore.Import("content://copy", "copy.pdf", null, "", "单独添加")));
        yes("owned.pdf".equals(store.find("content://copy").copyName));
        List<String> replaced = store.addAll(Collections.singletonList(new LibraryStore.Import("content://copy", "copy.pdf", "new.pdf", "", "单独添加")));
        yes(replaced.size() == 1 && replaced.get(0).equals("owned.pdf") && store.find("content://copy").copyName.equals("new.pdf"));
        replaced = store.addAll(Collections.singletonList(new LibraryStore.Import("content://copy", "copy.pdf", null, "", "单独添加", true)));
        yes(replaced.size() == 1 && replaced.get(0).equals("new.pdf") && store.find("content://copy").copyName == null);
        java.io.File root = java.nio.file.Files.createTempDirectory("fold-library-test").toFile();
        try {
            java.io.File external = new java.io.File(root, "original.pdf"); java.nio.file.Files.write(external.toPath(), new byte[] {4, 5, 6});
            LibraryFiles files = new LibraryFiles(root);
            java.io.File copy = files.copy(new java.io.ByteArrayInputStream(new byte[] {4, 5, 6}), () -> true);
            yes(copy.exists() && files.resolve(copy.getName()).equals(copy.getCanonicalFile()));
            yes(files.resolve("../original.pdf") == null && files.resolve(external.getAbsolutePath()) == null);
            yes(!files.remove("../original.pdf") && external.exists());
            yes(files.remove(copy.getName()) && !copy.exists() && external.exists());
            external.delete(); new java.io.File(root, "library-files").delete();
        } finally { root.delete(); }
        ExecutorService pool = Executors.newFixedThreadPool(4); List<Future<?>> jobs = new ArrayList<>();
        for (int i = 0; i < 40; i++) { final int n = i; jobs.add(pool.submit(() -> store.addAll(Collections.singletonList(
                new LibraryStore.Import("content://p/" + n, "p" + n, null, "", "单独添加"))))); }
        for (Future<?> job : jobs) job.get(); pool.shutdown(); yes(store.all().size() == 42);
        Map<String,List<LibraryScan.Node>> tree = new HashMap<>();
        tree.put("root", Arrays.asList(new LibraryScan.Node("sub", null, "文学", true, ""),
                new LibraryScan.Node("a", "content://tree/a", "One.PDF", false, "application/octet-stream"),
                new LibraryScan.Node("x", "content://tree/x", "notes.txt", false, "text/plain"),
                new LibraryScan.Node("m", "content://tree/m", "notes.MD", false, "application/octet-stream"),
                new LibraryScan.Node("e", "content://tree/e", "novel", false, "application/epub+zip"),
                new LibraryScan.Node("u", "content://tree/u", "image.png", false, "image/png"),
                new LibraryScan.Node("broken", null, "不可读取", true, "")));
        tree.put("sub", Arrays.asList(new LibraryScan.Node("root", null, "cycle", true, ""),
                new LibraryScan.Node("b", "content://tree/b", "Two", false, "application/pdf"),
                new LibraryScan.Node("b", "content://tree/b", "Two", false, "application/pdf")));
        LibraryScan.Result scan = LibraryScan.walk("content://tree", "root", "我的书", id -> {
            if (!tree.containsKey(id)) throw new java.io.IOException("not available"); return tree.get(id);
        });
        yes(scan.books.size() == 5 && scan.failures == 1);
        yes(scan.books.get(0).folderTitle.equals("我的书") && scan.books.get(4).folderTitle.equals("我的书 / 文学"));
        yes(!scan.books.get(0).folderKey.equals(scan.books.get(4).folderKey));
        store.addAll(scan.books); yes(store.format("content://tree/e") == DocumentFormat.EPUB && store.format("content://tree/m") == DocumentFormat.MARKDOWN);
        java.io.File importRoot = java.nio.file.Files.createTempDirectory("fold-import-test").toFile();
        try {
            LibraryFiles owned = new LibraryFiles(importRoot); LibraryStore imported = new LibraryStore(new FakePrefs());
            LibraryImport.Source input = new LibraryImport.Source() {
                public String title(String uri) { return uri + ".pdf"; }
                public java.io.InputStream open(String uri) throws java.io.IOException {
                    if (uri.equals("bad")) throw new java.io.IOException("unavailable");
                    return new java.io.ByteArrayInputStream(new byte[] {7, 8, 9});
                }
            };
            LibraryImport.Result importedResult = LibraryImport.files(Arrays.asList(new LibraryImport.Selection("permanent", true),
                    new LibraryImport.Selection("temporary", false), new LibraryImport.Selection("bad", false)), input, owned, imported);
            yes(importedResult.added == 2 && importedResult.failed == 1 && importedResult.copied == 1);
            yes(importedResult.uris.equals(Arrays.asList("permanent", "temporary")));
            yes(imported.find("permanent").copyName == null);
            String copyName = imported.find("temporary").copyName; java.io.File copy = owned.resolve(copyName);
            yes(copy != null && copyName.endsWith(".bin") && Arrays.equals(java.nio.file.Files.readAllBytes(copy.toPath()), new byte[] {7, 8, 9}));
            LibraryImport.files(Collections.singletonList(new LibraryImport.Selection("temporary", true)), input, owned, imported);
            yes(imported.find("temporary").copyName == null && !copy.exists());
            LibraryImport.Source markdown = new LibraryImport.Source() {
                public String title(String uri) { return "无扩展名"; }
                public String mime(String uri) { return "text/markdown"; }
                public java.io.InputStream open(String uri) { return new java.io.ByteArrayInputStream(new byte[] {7}); }
            };
            LibraryImport.files(Collections.singletonList(new LibraryImport.Selection("markdown", false)), markdown, owned, imported);
            yes(imported.format("markdown") == DocumentFormat.MARKDOWN);
            String markdownCopy = imported.find("markdown").copyName; yes(owned.remove(markdownCopy));
            java.io.ByteArrayOutputStream zipped = new java.io.ByteArrayOutputStream();
            try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(zipped)) {
                zip.putNextEntry(new java.util.zip.ZipEntry("META-INF/container.xml")); zip.write("<container/>".getBytes(java.nio.charset.StandardCharsets.UTF_8)); zip.closeEntry();
            }
            final int[] sniffCloseCount = {0};
            LibraryImport.Source unknownEpub = new LibraryImport.Source() {
                public String title(String uri) { return "没有扩展名"; }
                public String mime(String uri) { return "application/zip"; }
                public java.io.InputStream open(String uri) { return new java.io.ByteArrayInputStream(zipped.toByteArray()) {
                    @Override public void close() throws java.io.IOException { if (++sniffCloseCount[0] > 1) throw new java.io.IOException("double close"); super.close(); }
                }; }
            };
            LibraryImport.Result detected = LibraryImport.files(Collections.singletonList(new LibraryImport.Selection("unknown-epub", true)), unknownEpub, owned, imported);
            yes(detected.added == 1 && imported.format("unknown-epub") == DocumentFormat.EPUB && sniffCloseCount[0] == 1);
            yes(detected.uris.equals(Collections.singletonList("unknown-epub")));
            new java.io.File(importRoot, "library-files").delete();
        } finally { importRoot.delete(); }
        System.out.println("PASS " + checks + " library persistence, migration, filtering and concurrent import checks");
    }
    private static final class FakePrefs implements SharedPreferences {
        private final Map<String,Object> values = new HashMap<>();
        public synchronized boolean contains(String key) { return values.containsKey(key); }
        public synchronized String getString(String key, String def) { Object v = values.get(key); return v instanceof String ? (String)v : def; }
        @SuppressWarnings("unchecked") public synchronized Set<String> getStringSet(String key, Set<String> def) { Object v = values.get(key); return v instanceof Set ? new HashSet<>((Set<String>)v) : def; }
        public synchronized int getInt(String key, int def) { Object v = values.get(key); return v instanceof Integer ? (Integer)v : def; }
        public synchronized float getFloat(String key, float def) { Object v = values.get(key); return v instanceof Float ? (Float)v : def; }
        public synchronized long getLong(String key, long def) { Object v = values.get(key); return v instanceof Long ? (Long)v : def; }
        public synchronized boolean getBoolean(String key, boolean def) { Object v = values.get(key); return v instanceof Boolean ? (Boolean)v : def; }
        public Editor edit() { return new FakeEditor(); }
        private final class FakeEditor implements Editor {
            final Map<String,Object> changes = new HashMap<>(); final Set<String> removed = new HashSet<>();
            public Editor putString(String key, String v) { changes.put(key, v); return this; }
            public Editor putStringSet(String key, Set<String> v) { changes.put(key, new HashSet<>(v)); return this; }
            public Editor putInt(String key, int v) { changes.put(key, v); return this; }
            public Editor putFloat(String key, float v) { changes.put(key, v); return this; }
            public Editor putLong(String key, long v) { changes.put(key, v); return this; }
            public Editor putBoolean(String key, boolean v) { changes.put(key, v); return this; }
            public Editor remove(String key) { removed.add(key); return this; }
            public void apply() { synchronized (FakePrefs.this) { for (String key : removed) values.remove(key); values.putAll(changes); } }
        }
    }
}
