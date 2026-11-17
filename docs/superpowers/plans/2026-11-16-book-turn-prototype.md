# Find N5 PDF Book Turn Prototype Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Deliver an installable native Android prototype that opens real PDFs and turns a two-sided sheet around the center spine, ready for the user's Find N5 evaluation.

**Architecture:** Keep the complete MJ PDF Git history and pin V3.1.0 (4c43fe2ca68abc74a03143e46b999a3558c1cf62). Build the interaction experiment in `book-prototype/`, with a platform PdfRenderer adapter so PDFium compilation does not gate the interaction experiment. Pure Java page-state and curved-sheet geometry are independent of Android; Android Canvas draws the mesh and the Activity owns PDF loading. This is a prototype, not completed integration into MJ PDF.

**Tech Stack:** Java 17 build tools; Java 8 source; native Android Views/Canvas/PdfRenderer; installed Android SDK 35; no new app runtime dependency.

**Spec:** `docs/research/2026-11-16-find-n5-pdf-reader-proposal.md` in this repository, copied from the parent workspace. User approved continuation and explicitly selected paper turning, and GitHub hosting.

## Global Constraints

- Keep the upstream license and provenance; use a distinct application ID `io.github.tachyonagnes.foldreader.prototype`.
- 2–3 turns into 4–5: front 3, back 4, underlying right page 5. Never mirror page 3 to simulate its back.
- Drag follows the finger; completion commits once; cancellation leaves the same spread; reverse returns to the prior spread.
- Honor both cover-alone and paired-first-page modes, end blanks, single-page narrow-window fallback and manual mode.
- Prototype does not edit source PDFs or include production annotations/search. It is the interaction acceptance milestone before full integration.
- Preserve Android system Back, 48 dp controls, insets, and reduced-animation preference.

## Review Focus

1. One-page and odd-page PDFs must not repeat/omit pages (Task 1 boundary tests).
2. Cancellation, resize and interrupted settling must not commit a turn (Task 1 state tests; Task 3 UI checks).
3. Back-face text must remain readable, with the actual following page (Task 2 geometry orientation tests and native captures).
4. Slow/stale PDF renders must not replace a newer document or expose a blank moving page (Task 3 generation checks and loading gate).
5. Large PDFs and narrow/font-scaled windows must remain bounded and usable (Task 3 bounded raster sizing, source errors and native checks).

### Task 1: Page sequence and turn state

**Files:** `book-prototype/src/io/github/tachyonagnes/foldreader/SpreadState.java`, `book-prototype/tests/CoreTests.java`, `book-prototype/test.ps1`.

**Interfaces:** `SpreadState(int count, boolean coverAlone)`, `leftPage()`, `rightPage()`, `begin(int direction)`, `setProgress(float)`, `settle(boolean complete)`, `cancel()`, `jumpTo(int page)`, `setSinglePage(boolean)`, `frontPage()`, `backPage()`, `underLeftPage()`, `underRightPage()`; all page indexes zero-based, -1 denotes blank. Read-only `pageCount`, `progress`, `direction`, `turning`.

- [x] Write/run tests for 8-page cover sequence, actual front/back pages, reverse, cancellation, final blank, one-page, alternative pairing, jump and single/dual switches. Expected RED: missing behavior.
- [x] Implement page-state logic and run `book-prototype/test.ps1`. Expected: all assertions pass.

### Task 2: Curved sheet geometry

**Files:** `book-prototype/src/io/github/tachyonagnes/foldreader/TurnGeometry.java`, extend `CoreTests.java`.

**Interfaces:** `TurnGeometry.mesh(float progress, int direction, float width, float height, int columns, int rows)` returns Canvas-compatible vertex array. `backVisible(float)` chooses the real back texture; back texture columns reverse so its final text orientation is correct.

- [x] Add failing tests: spine remains fixed; beginning is on the departure side; end is on destination side; forward/reverse mirror spatially; all coordinates finite at 0, .25, .5, .75, 1; mid-turn page has perspective/curvature.
- [x] Implement bounded curved mesh and run full core tests.

### Task 3: Native PDF reader prototype and delivery

**Files:** `BookView.java` (Canvas and touch/settle), `PdfSession.java` (document and bounded page rasterization), `MainActivity.java` (picker, async generations, lifecycle, controls), `DemoPdf.java` (original generated sample PDF), manifest/resources, `build.ps1`, `README.md`, `FORK.md`, build/test evidence.

**Interfaces:** `BookView` consumes SpreadState/TurnGeometry and immutable page bitmaps; requests page changes through one listener. `PdfSession.render(index,width,height)` yields a white letterboxed bitmap. Document rendering is serialized on one executor; UI publishes only matching generation results.

- [x] Implement native reader, sample PDF, document picker, safe insets, loading/errors, forward/reverse/drag/cancel, mode and cover controls, position persistence. Freeze content interactions during the turn.
- [x] Build using aapt2 → javac → d8 → zipalign → apksigner with existing SDK and a local debug key excluded from Git. Run all core tests and verify APK signature/package.
- [x] Attempt native runtime verification with a locally available emulator; record explicit limits if hardware/virtualization prevents it. No browser screenshot stands in for Android proof.
- [x] Review the changed files in a fresh context, fix material findings, record evidence. Create a private GitHub repository via the already authenticated account, push complete upstream history plus feature branch, and keep GitLab as `upstream`. GitHub's file-size limit required an LFS conversion of one historical ZIP; original history is backed up and commit mapping is recorded in `FORK.md`.
- [x] Deliver APK, source repository, build/test instructions and the exact remaining integration/truthful device-testing limits. Published private prerelease `v0.1.0-prototype` with the APK, original-history bundle and SHA256SUMS; GitHub-reported attachment sizes and SHA-256 digests match local artifacts. Device testing and full reader integration remain explicitly pending.
