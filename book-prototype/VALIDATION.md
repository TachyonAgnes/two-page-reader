# Validation record

## v0.1.80 opening books from Android (2026-12-12)

On the Android 15 emulator, v0.1.79 had no handler for opening PDFs from other apps. The bundled sample kept its reading position across the in-place update. From Files in a 780 × 1460 window, the updated reader reopened a PDF at pages 2 and 3 after process restarts. The shelf contained one entry and the source file’s SHA-256 matched before and after. Files also opened an EPUB in a 1240 × 1320 window, and the shelf reopened it after a process restart. [Emulator checks](https://github.com/TachyonAgnes/two-page-reader/actions/runs/48939713132) · [Demonstration](demo/external-open.gif)

A test app sent PDF, EPUB, TXT and Markdown with temporary read grants. All four opened. PDF and EPUB still opened from the shelf after the test app was disabled.

Host checks exercised page navigation, document copying, library persistence, concurrent imports, language switching and text pagination. The APK keeps the existing package ID and signing certificate.

## v0.1.79 returning to an excerpt with the magnifier open (2026-12-12)

On Android 15 at 1240 × 1320, saved an excerpt from the right-hand page 3 of the sample PDF. In v0.1.78, tapping that excerpt left the docked magnifier on page 2. In the new build, the source marker moved to page 3 and the magnified display showed the saved underline. A jump from pages 4–5 to the same excerpt matched the same marked area. Both runs used the same note after an in-place upgrade. [Emulator comparison](https://github.com/TachyonAgnes/two-page-reader/actions/runs/48932437198) · [Demonstration](demo/excerpt-return.gif)

After switching to 780 × 1460, page 3 and its underline remained visible. The comparison counted 458 colored underline pixels inside the corrected marker and 2,296 in the magnified display. Host checks covered navigation, PDF and text excerpt geometry, gestures and magnifier rendering.

## v0.1.78 matching added PDF padding to the paper (2026-12-12)

On an Android 15 emulator, compared v0.1.77 with an in-place upgrade on the same raster scan fixture. In the 780 × 1460 window, the older build filled the added space with RGB (255, 255, 255). The new build measured RGB (197, 198, 196) in the added area of the reading view, the crop preview and the floating magnifier, matching the sampled gray paper. Selecting Original page and Automatic crop both kept the padding matched to the page. [Emulator comparison](https://github.com/TachyonAgnes/find-n5-reader/actions/runs/48929508273) · [Demonstration](demo/tinted-crop.gif)

In the 1240 × 1320 spread, the two pages used their own gray and warm colors. Enabling grayscale enhancement matched the added strip to the filtered gray paper. Host rendering checks verified padding and the original ink pixels in the page and a separately rendered magnifier tile. The crop, PDF filter, section painter and preview layout suites passed.

## v0.1.77 automatic crop on gray and tinted paper (2026-12-12)

On an Android 15 emulator, imported a synthetic three-page raster PDF with even gray paper, even warm paper, uneven shading and a numbered mark near the edge of each page. Upgraded in place from v0.1.76. In a 780 × 1460 window the blue body stripe on the gray page grew from 472 to 614 pixels. In a 1240 × 1320 spread, the warm page's stripe grew from 376 to 489 pixels and the uneven page's stripe measured 376 pixels in both builds. The edge page numbers remained visible. [Emulator comparison](https://github.com/TachyonAgnes/find-n5-reader/actions/runs/48927324560)

Compared the editor's retained area with the reading view. Selecting Original page restored the gray page stripe to 472 pixels. Selecting Automatic crop again restored its 614-pixel width. Host checks covered blank pages, uniform tinted paper, lighter and darker isolated marks, a faint mark on a white corner, uneven corners, the section painter, PDF filters and the preview layout.

## v0.1.76 resuming at the source text after a bookmark or excerpt (2026-12-12)

On an Android 15 emulator, imported a plain-text fixture with numbered lines, saved a bookmark and an excerpt from page 4 in a 780 × 1460 window, and followed each target in a 1240 × 1320 window. Both targets mapped to page 4 in the expanded spread. Returning to the compact window on v0.1.75 resumed page 3 at line 061 for both targets. The in-place upgrade resumed page 4 at line 091. [Emulator comparison](https://github.com/TachyonAgnes/find-n5-reader/actions/runs/48925382224) · [Demonstration](demo/reflow-bookmark.gif)

Opened the sample PDF from the library and then reopened the text book. It resumed on page 4. Host checks passed for page navigation and jump history, text pagination, Markdown and EPUB parsing, reflow sessions, preview layout and library persistence.

## v0.1.75 opening the fixed magnifier on the current page (2026-12-12)

On an Android 15 emulator at 1240 × 1320, opened the sample PDF on pages 2–3 and switched from the untouched floating magnifier to the bottom dock. In v0.1.74 the marker spanned x=310–930 across the spine at x=620. After upgrading in place, it opened on page 2 at x=0–620 from both the saved mode and the floating magnifier. Resizing kept the source on page 2. [Emulator comparison](https://github.com/TachyonAgnes/find-n5-reader/actions/runs/48923334742) · [Demonstration](demo/fixed-lens.gif)

Used the reading controller to move to page 3, reopened the magnifier, and switched to the top dock. Each action kept the source on the appropriate page. A held drag moved the marker across the spine. Reopening the magnifier on the 1540 × 820 window put the display on the left and kept the source on page 3. The compact-window regression also passed, including direct drag, controller movement and changing the dock. Host checks covered centered floating glass, a blank facing page, gestures, rendering, PDF filters and reflow.

## v0.1.74 keeping the fixed magnifier on the page (2026-12-12)

On the Android 15 emulator, opened the sample PDF at page 2, expanded the window to 1240 × 1320, aimed the fixed magnifier at page 3, and narrowed it to 780 × 1460. In the previous version's compact capture, the green illustration occupied 381 of the display's 780 pixels on its widest row. With the fix, it occupied 762, and the marker stayed within the visible paper. [Previous version](https://github.com/TachyonAgnes/find-n5-reader/actions/runs/48919654300) · [Emulator check](https://github.com/TachyonAgnes/find-n5-reader/actions/runs/48922066337) · [Demonstration](demo/fold-resume.gif)

Dragging the fixed display moved the marker down, and pushing the reading controller moved it back up. The marker held its left and right boundaries through both actions and when switching from bottom to top. All four screenshots showed page 3. Host checks covered the minimum zoom for the visible paper, a retained raster during resize, separately positioned headers and footers, magnifier rendering, gestures, PDF filters and reflow.

## v0.1.73 resuming the magnified page across viewport changes (2026-12-12)

An Android 15 emulator switched between 780 × 1460 and 1240 × 1320 windows. On the sample PDF, opened page 2, expanded to pages 2–3 and used the reading control to aim the fixed magnifier at page 3. After narrowing the window, v0.1.72 displayed page 2. After an in-place upgrade, repeating the sequence displayed page 3.

Reopened the sample and verified page 3 was restored. Expanded again, turned to pages 4–5 and back, and verified that the magnifier's automatic right-side target resumed on page 3. Selecting the left side before narrowing resumed on page 2. The recorded compact view also shows a separate issue where the fixed magnifier samples side padding after the viewport changes. [Emulator comparison](https://github.com/TachyonAgnes/find-n5-reader/actions/runs/48919654300)

Host checks covered focus changes within the visible spread, blank-page rejection, the turn in progress, subsequent single-page selection, and the reader gesture, magnifier and reflow suites.

## v0.1.72 word spacing in PDF excerpts (2026-12-12)

On the same Android 15 emulator and two-column fixture, the saved excerpt changed from `RIGHTRIGHTR` to `RIGHT RIGHT R` for the same stroke. The left column could still be selected independently. The book screenshots had the same 674 new underline pixels at the same positions in both builds. [Emulator check](https://github.com/TachyonAgnes/find-n5-reader/actions/runs/48917583676) · [Updated demonstration](demo/column-scope.gif)

The host test reproduced the missing space with the previous implementation. It now checks positioned Latin words, existing spaces, tightly spaced letters, continuous Chinese glyphs, and the selected column boundary. [Host test](tests/PdfTextSelectionTests.java)

## v0.1.71 selection inside a fixed magnifier target (2026-12-12)

On an Android 15 emulator at 1240 × 1124, set a two-column PDF to single-page layout with paired magnifier controls. The fixed view showed the right column. On v0.1.70, dragging from inside the source marker into the left column included text from both columns in the save dialog. The comparison screenshot was captured when the harness could not read that dialog's text from the UI hierarchy. [Baseline screenshot artifact](https://github.com/TachyonAgnes/find-n5-reader/actions/runs/48914234894)

On v0.1.71, the same cross-column drag saved only right-column text. Comparing the book screenshots before and after saving found 674 new amber underline pixels on the right and zero on the left. A separate drag started outside the marker saved the left-column text. The fixture also showed that gaps between some separately positioned words can be omitted from the stored quote. [Emulator check](https://github.com/TachyonAgnes/find-n5-reader/actions/runs/48916212400) · [Demonstration](demo/column-scope.gif)

Host page, gesture, magnifier pixel, PDF filter and rendering lifecycle checks passed.

## v0.1.70 opening imported books (2026-12-12)

On Android 15, v0.1.69 successfully imported an EPUB while the library was filtering for PDF and a different title. The current results were empty. After an in-place upgrade, imported the same EPUB with both filters enabled and opened it using the import result. Verified that selecting an unsupported file afterward removed the action for the preceding result. The harness stopped later while trying to relaunch the sample reader from that library screen. [Import comparison](https://github.com/TachyonAgnes/find-n5-reader/actions/runs/48911182251)

In a standalone 780 × 1460 emulator run, imported a folder with an EPUB, Markdown, TXT and an unsupported file while a title search was active. The result listed the three accepted documents. Selected the Markdown file and reached its reading view. [Compact folder check](https://github.com/TachyonAgnes/find-n5-reader/actions/runs/48912275767)

Host checks passed for library import, language switching, reflow and the reader's page and gesture behavior.

## v0.1.69 reuse of page curl textures (2026-12-12)

A host check of the actual texture upload code counted six document page uploads when populating the window for the first time, two on each adjacent spread, and zero when the same rasters were offered again. Changing the rasters or resetting the graphics context reuploaded all six pages. The previous implementation uploaded all six again on an adjacent spread.

On an Android 15 emulator, upgraded from v0.1.68, turned forward and back, applied grayscale, resumed the reader from the background, changed between compact and expanded window sizes, reopened a saved bookmark and opened the magnifier. No curl fallback was logged. In the visible PDF region, the same spread before and after returning differed by 0.019 on average on an 8-bit channel scale. The grayscale image after resuming matched its pre-background capture in that region. [Emulator run](https://github.com/TachyonAgnes/find-n5-reader/actions/runs/48909674017)

## v0.1.68 reuse of prepared PDF pages (2026-12-12)

The host test uses a six-page render window. Opening the first window renders six pages. Moving the window forward or backward by one spread renders two additional pages and reuses the four unchanged rasters. The test exercises reference ownership, canceled work and invalidation when render options or dimensions change.

Upgraded an existing installation on an Android 15 emulator. Verified that a bookmark saved before the upgrade remained available, then turned forward and backward, applied a grayscale filter, resized from the compact portrait window to the expanded window, used the bookmark and opened the magnifier. The APK retains the existing package ID and signing certificate. [Emulator run](https://github.com/TachyonAgnes/find-n5-reader/actions/runs/48907633066)

## v0.1.67 bilingual interface and feature recordings (2026-12-12)

Checked Chinese and English on Android 15 and recorded the reader and library controls with sample documents. The host language and reflow tests cover app strings and preservation of reading positions when language changes. The emulator recordings cover interface behavior. Sound and haptic intensity require a device to judge. [Feature index](../README.md#功能与演示--features-and-demos)

## v0.1.66 bookmarks, excerpts and grip modes (2026-11-24)

Android 15 emulator, existing app data, update installed over the previous APK.

- On the sample PDF, saved page 2 in the bookmark dialog, turned to page 3 with the volume key, tapped **书签 → 回到第 2 页**, and checked the page number on the reading surface. With two pages visible, saved the right-hand page 3, turned to pages 4–5 and returned to pages 2–3 using its bookmark. [Bookmark dialog](evidence/v0.1.66-bookmarks.png)
- Selected the sentence ending in “共享一道中缝” on the PDF, added the comment `return-proof`, and saved it. Opened **摘录** on the floating lens and searched for the comment. The result contained the selected sentence. Opened the same saved item list from the bottom and top fixed toolbars and from the reading panel. The excerpt and close hit targets had matching vertical bounds in each magnifier placement. Dragging the bottom grip by 90 px moved the magnified area’s top by 90 px. [Floating lens](evidence/v0.1.66-floating-controls.png) · [Fixed toolbar](evidence/v0.1.66-fixed-toolbar.png) · [Search result](evidence/v0.1.66-excerpts.png)
- Changed only the single-screen landscape cell to free movement. Its value persisted across activity restarts while the other three stayed on automatic. Checked the active profile against four window sizes. In expanded landscape at 130% font size, all four category tabs fit on one row. [Phone matrix](evidence/v0.1.66-grip-matrix.png) · [Expanded matrix](evidence/v0.1.66-expanded-matrix.png) · [Reading tools](evidence/v0.1.66-reading-tools.png)
- The host suites passed 413 gesture checks, 163 library checks, 15 reflow-session checks and 88,044 curl-pose checks. Device testing used an emulator. Physical Find N5 ergonomics have not been measured.

## v0.1.61 floating lens at the edges (2026-11-22)

On a 1240 × 1124 Android 15 emulator, a 420 × 270 floating lens could be dragged to all four screen edges. Its visible portion reached half of the lens width or height, putting the optical center at the corresponding edge. The mode menu and close button remained usable at each edge. At the left edge, the corner handle resized the lens and the saved size was restored after reopening.

Host checks cover screen insets and source rendering where the magnified area extends beyond the book. Physical Find N5 touch response remains unmeasured.

## v0.1.60 floating magnification (2026-11-22)

On an Android 15 emulator at 1240 × 1124, injected two-finger gestures changed the floating lens between 1× and 4× while keeping its frame fixed. The selected magnification was retained after closing and reopening. At 3×, dragging the lower-right handle resized the frame while keeping its upper-left corner fixed and preserving the magnification.

An individually patterned PDF showed source-to-output alignment within 0.67 px at 1×, 2×, 3× and 4×. The PDF renderer and zoom gesture checks passed. Physical Find N5 touch response remains unmeasured.

## v0.1.59 floating lens and moving viewport (2026-11-22)

On an Android 15 emulator at 1240 × 1124 and 240 dpi, the same injected two-finger gesture left the v0.1.58 floating lens at 515 px wide. The updated lens resized to 75% of its starting width and height and returned to its original dimensions. A second pinch used an off-center focal point and verified that the glass followed that point without jumping.

A PDF with individually numbered, differently shaded cells was used to compare the rendered document with the magnifier at several points. Floating-lens opening, corner resizing and screen-edge placement matched within 0.5 px. The fixed display and its source marker matched within 1 px both at rest and while a divider drag remained held. This revealed and exercised two transient cases: a retained book raster with different dimensions from its viewport, and the first EGL buffer after a surface resize still having its previous size.

The same pinch and pixel-mapping checks passed at 720 × 1280, with a maximum measured mapping difference of 1.5 px. At 2160 × 1080, the mode selector, corner resize, side divider and paired trackball were exercised on the demo spread. At both landscape widths, the three magnifier modes retained 48 dp touch targets.

The comparison uses rendered document pixels at both source and output. Physical Find N5 touch response and rendering performance remain unmeasured.

## v0.1.58 magnifier controls and direct targeting (2026-11-22)

On an Android 15 emulator at 1240 × 1124 and 240 dpi, the green grip in each placement opened the three choices. Dismissing the chooser preserved the current size. Dragging either fixed divider changed the height by the finger’s displacement. The compact controls had 72 × 72 px touch targets (48 × 48 dp). After moving the floating glass and enlarging it by 38 × 26 px from the lower right, its upper-left corner remained at (12, 462). The mean absolute grayscale difference in the overlapping text was 0.71 on a 0–255 scale. Closing and reopening the lens restored the resized dimensions.

With paired trackball control on the same spread, direct marker drags landed at x = 543, 697, 620 and 543 px. The spine was at x = 620 px. On a 720 × 1280 portrait single page, direct drags landed at x = 315, 405, 360 and 315 px without a page turn. In both layouts the next inward trackball movements selected the right body start and left body end. Host tests also exercise fitted PDF margins, separated headers and footers, missing leaves, targets wider than the paper and different page heights across a spread. The physical Find N5 was not connected.

On a 2160 × 1080 landscape viewport, switching from floating to fixed initially exposed a one-pixel-wide output until the next drag. The book and the lens now use the same requested frame for their first layout. Both fixed placements opened with the full side panel and resized horizontally by 32 px in either direction. On the right-hand spread, direct drags crossed the spine at x = 1447 px. A quick swipe on the same marker turned a page. The lower-right floating grip kept its upper-left corner at (12, 83) during a resize, with a mean grayscale difference of 0.28 over the overlapping text.

## v0.1.57 document-rendered magnifier (2026-11-22)

Installed both v0.1.56 and v0.1.57 on the same Android 15 emulator at 1240 × 1124. A two-page PDF contained vector microprint on the first page and an embedded 1200 × 2400 scan on the second. With single-page reading and a bottom magnifier, the same half-page target filled a 1240 px output at about 6.7×. In the scanned line pattern, with the same grayscale filter and reading position, the fifth and ninety-fifth percentile luminance levels measured 144 and 234 in the previous APK and 25 and 247 in this APK. The neighboring text also showed separated letter strokes. This comparison measures this fixture at this setting.

Changing the book filter while the magnifier was open changed its scanned paper from RGB (235,217,189) to (247,247,247). On the two-page spread a floating lens centered on the spine drew both document pages. An imported Markdown file showed matching lines with different weights and italics in the floating lens, including after a turn. The PDF tile tests compare original-source detail, sharpening across tile boundaries, page-level filter calibration, mirrored crops, corrected scan width and the three section placements. Text tests cover clipped glyph-layout transforms. Cache tests exercise cancellation, replacement sources, retries and closing during a render. Physical Find N5 performance remains unmeasured.

## v0.1.56 single-page spread magnifier (2026-11-22)

Host tests cover the actual PDF raster content bounds with crop, scan-width correction and split header/footer geometry, both half-page positions, forward/back reading anchors, outward turn sides, and pixel-level magnifier rendering without simulated side padding. Existing dual-page geometry and gesture tests passed. No Android device or emulator was connected; real PDF appearance, grip interactions, resize/rotation transitions and touch routing still require device verification.

## v0.1.55 settings controls (2026-11-22)

Host preference tests cover the four profiles, legacy inherited modes and restoring manual trackball mode after switching to automatic. Page-state and Markdown host tests and APK compilation passed. No Android device or emulator was connected; actual button widths, settings separation, back/close behavior, switch interaction and accessibility need device verification.

## v0.1.54 quick grid and Markdown parsing (2026-11-22)

Host tests cover CommonMark headings, nested emphasis and lists, links, task lists, tables, fenced and indented code whitespace, HTML escaping, pagination, and existing text/EPUB behavior. The APK builds with the vendored CommonMark dependencies. No Android device or emulator was connected: Android's HTML-to-span rendering, actual Markdown book pagination, grid sizing and touch layout require device verification. Images are placeholders and links are not interactive.

## v0.1.53 quick control distinctions (2026-11-21)

The quick menu uses Android switches for the three two-state choices and a separate PDF settings button, hidden for other document formats. It gives the progress bar extra separation and stacks quick controls for larger system text. Host preference tests and APK compilation passed. No Android device or emulator was connected; real screen layout, accessibility scaling, touch routing and visual separation remain to be verified on device.

## v0.1.52 quick controls and stacked scan preview (2026-11-21)

Host layout tests cover a single preview remaining above its controls even at wide widths, while other preview editors retain their adaptive layout. Preference tests cover per-book pairing, global defaults and PDF settings. APK compilation passed. No Android device or emulator was connected; quick-menu button layout, touch handling, settings navigation and the scan editor's appearance still need device verification.

## v0.1.51 extended PDF filter range (2026-11-21)

Host pixel tests cover the extended contrast, brightness, neutralization and sharpening limits, legacy settings, per-book and global persistence, filtered paper-colored gaps and PDF render order. Sharpening at 0–100 retains the earlier cap. No Android device or emulator was connected; actual scanned-page appearance, preview interaction and high-strength performance remain to be verified on a device.

## v0.1.50 direction-only trackball (2026-11-21)

Host tests cover radial dead-zone and angular boundaries, both horizontal directions, vertical movement and taps. The direction calculation accepts no time or velocity input; actual Android touch dispatch, behavior while moving in free mode and the subjective feel have not been verified on a device or emulator.

## v0.1.49 trackball sensitivity recalibration (2026-11-21)

Host gesture tests cover the new midpoint's velocity boundary matching the v0.1.48 maximum, the more sensitive maximum, both directions, dead-zone and tap rejection, and reversed movement. No Android device or emulator was connected; actual touch feel and Android velocity sampling still need device verification. Minimum displacement and directional checks still apply even at maximum sensitivity.

## v0.1.48 trackball direction and quick modes (2026-11-21)

Host gesture tests exercise left and right diagonal flicks, angular boundaries, the recent-motion fallback, predominantly vertical movement, taps and reversed motion. The quick menu selects the existing layout and per-screen controller preferences; Android compilation checks the integration. No Android device or emulator was connected, so the quick menu layout, setting synchronization, real touch feel and Android velocity sampling still require device verification.

## v0.1.47 scan proportion editor (2026-11-21)

The PDF scan correction has a separate editor with one adjusted-page preview. It reuses the active crop, filter and section settings, and saves only the book's scan width. Host tests cover scan-width persistence when crop settings are saved or reset, corrected PDF raster composition and section painting. The APK build passed. No Android device or emulator was connected, so the editor's visual layout, preview, touch interaction and behavior with real PDF pages still need device verification.

## v0.1.46 PDF scan aspect correction (2026-11-21)

Host tests cover unmodified settings at 100%, corrected page geometry at 50–150%, cropped and filtered rendering, section splitting, the section preview painter, and per-book preference isolation. The renderer tests use synthetic raster fixtures and do not simulate Android's PDF decoder or GPU filtering. No Android device or emulator was available; the interactive dialog, real scanned PDFs, Find N5 rendering and magnifier behavior still need device validation.

## v0.1.45 trackball dead zone (2026-11-21)

Host tests cover radial dead-zone boundaries, diagonal drift, continuous speed at the boundary, directional symmetry, saved dead-zone settings, and the flick threshold. APK build and signing verification passed. No Android device or emulator was connected; actual touch accuracy, the 160 ms hold-to-scroll delay, and the subjective feel of the movement and page flicks still require testing on Find N5.

## v0.1.44 screen profiles and fixed display resizing (2026-11-21)

Host tests exercise all four width/height classifications, independently saved controller modes, grip positions and fixed display heights, migration from old shared preferences, the aspect-based initial height, and allowing a larger display while the sample remains within the book. No Android device or emulator was connected for this revision. The aspect-ratio classifier is a heuristic, not a fold sensor; actual Find N5 state transitions, screen orientation, aspect ratios, control layout, resize rendering and touch behavior require device verification.

## v0.1.43 trackball release velocity (2026-11-21)

The horizontal flick velocity threshold is half of v0.1.42 at the same sensitivity. Host gesture tests cover both directions, the threshold, recent-motion fallback, stale samples, taps, diagonals and reversed motion; preference tests passed unchanged. The app has not been tested on a Find N5 or another Android device for this revision. The host tests do not validate Android VelocityTracker's measured values or real touch feel.

## v0.1.42 landscape menu and free magnifier (2026-11-21)

The host gesture tests cover window-centered menu tap geometry, tap cancellation during movement and multi-touch, crossing the spread's spine in free mode, and constrained placement in two-page mode. `test-gestures.ps1` and `test.ps1` passed. No Android device or emulator was connected; the actual touch routing, cross-page drag and appearance need verification on a physical phone.

## v0.1.41 trackball flick calibration (2026-11-21)

At the midpoint, the horizontal flick velocity threshold follows the previous 0–100 curve extrapolated to 120; movements of at most 3 dp are still rejected. Existing saved slider values remain unchanged and use the more sensitive curve. `test-gestures.ps1` covered both directions, the new threshold, taps, diagonal rejection and opposing velocity; `test-library.ps1` covered existing preference handling. The prototype APK compiled and passed v2/v3 signature verification. No Android device or emulator was connected for this revision, so actual Find N5 touch feel remains to be verified.

## v0.1.40 fixed magnifier controls (2026-11-21)

The divider grip is drawn as a 28 × 16 dp rounded rectangle; the close control has a 16 dp visible background while retaining its 48 dp touch target. The prototype APK compiled and passed v2/v3 signature verification, and `test-gestures.ps1` passed. No Android device or emulator was connected for this revision; the appearance and touch behavior still need device verification.

## v0.1.39 Markdown reading (2026-11-21)

The Markdown host tests exercise paragraphs, headings, lists, quotes, inline emphasis and fenced code while checking that HTML input stays escaped. `test-reflow.ps1` and `test-reflow-session.ps1` passed; `test.ps1` passed its page and geometry checks. The prototype APK compiled and passed v2/v3 signature verification. No Android device or emulator was available for this revision, so the rendered typography, gestures and Find N5 performance still require device verification. Markdown images, tables and interactive links remain unsupported; EPUB remains text-only.

Date: 2026-11-16 (Asia/Shanghai)

## Verified

- `book-prototype/test.ps1`: PASS, 1,988 assertions across page state, geometry and document-copy checks. The geometry portion samples many vertices; this count is not 1,988 independent scenarios.
- Page rules include cover-only, regular pairing, 2–3 to 4–5, real back-face index, reverse, cancelled drag, repeated settlement, clamped jump, single/dual conversion, single-page documents and trailing blanks.
- Geometry checks fixed spine, valid finite coordinates at five progress positions, forward/reverse symmetry and correct start/end side.
- Cache regression: two concurrent document lifetimes get distinct files; cancellation and read failures remove incomplete files without touching existing copies.
- `book-prototype/build.ps1`: APK compiled with SDK 35 and JDK 17. APK signing verification passed v2 and v3. Compiler reports deprecated framework API usage; no compilation failure.
- Independent source review found one cache-file lifetime issue, now covered by the regression above. It did not claim visual or hardware validation.

## Not yet verified

- Installation and actual UI rendering on Android, animation smoothness, bitmap texture appearance, PDF compatibility and touch behavior.
- Find N5 window/fold transitions, current ColorOS behavior, battery use and memory during prolonged reading.
- Full MJ PDF build and integration. The separate prototype uses Android PdfRenderer and must not be described as a working modified MJ PDF reader.

## Runtime attempts and blockers

No physical Android device was connected through adb. A local official emulator/API 35 image was prepared, but the QEMU process remained with suspended threads and did not appear in adb. No emulator screenshots were produced. The reason for host suspension was not established; it was not bypassed.

The upstream MJ PDF baseline Gradle build failed with `java.io.IOException: Unable to establish loopback connection`. The prototype build succeeds independently using the installed SDK tools.

## Find N5 acceptance steps

1. Install the prototype; choose 双页翻书 if 自动显示 chooses single-page for the current display scaling.
2. Confirm sample pages 2 and 3 are visible, then drag page 3 left. Its back should show 4 and reveal 5 on the right; no mirrored text.
3. Drag a small distance and release: verify return to the same pages. Complete a longer drag and verify one spread only.
4. Reverse the turn, rapidly repeat button presses, and interrupt a drag with rotation or folding. No half-page should remain.
5. Open a local multi-page PDF. Test odd/even page counts, first/last page and both cover modes. Try a scanned PDF and mixed page sizes.
6. Change system theme/font size during rendering, reopen the app and confirm the saved page; report any blank/error or clipped controls.

Do not interpret successful compilation and core tests as completion of these device checks.

## v0.1.1 fullscreen revision (2026-11-17)

User feedback on v0.1.0: the effect looks good, but persistent controls waste the small screen. The user clarified that landscape must be optional and the default must follow screen/system direction. This feedback does not independently verify every earlier acceptance item.

Changes: a full-size book beneath an initially hidden, scrollable controls overlay; immersive system-bar handling with transient edge-swipe reveal; center-tap menu access distinct from edge-tap/drag turns; explicit system/landscape/portrait direction setting; removed 12 dp book padding and 0.84 height scaling; cutout safety insets; loading and error recovery remain accessible.

Verification: 1,988 existing core assertions pass; APK compiles and passes v2/v3 signature validation. The new APK's signer SHA-256 matches the downloaded, published v0.1.0 APK; package ID remains unchanged and versionCode increases to 2. These core assertions cover page state, geometry and document copies, not Android window/gesture routing. No adb-connected device is available; the new fullscreen, menu and rotation behavior still needs device confirmation.

Device checks for this update:

1. Install over v0.1.0. Confirm saved document/page and pairing settings remain, then verify toolbars and system bars are hidden by default.
2. Tap the center: controls appear without reducing page size or turning a page. Tap an edge to turn; drag through/from the center to turn normally. Test first/last pages and single-page PDFs, where menu access must remain available.
3. Choose 跟随系统 and rotate with the phone's auto-rotation enabled. Choose 锁定横屏, restart, and confirm it remains selected; switch back to 跟随系统 to remove the lock.
4. Reveal system bars by edge swipe, open/cancel the file picker, and open/close the page-number dialog. Return to immersive reading without changing pages unintentionally.
5. Back closes visible controls first; another Back leaves the reader. Test both Android gesture navigation and button navigation.
6. Test unfolded/folded windows, both orientations, large fonts, camera cutouts and the controls' scrollability. Verify page corners remain readable at rest and no stale half-turn remains after rotation.

## v0.1.2 crop and viewport ratio (2026-11-17)

- Implemented original/automatic/manual crop with original-page outline and fitted-result preview. Automatic detection uses each page's rendered pixels, includes isolated page numbers/edge marks and keeps safety margins. Manual percentages are relative to the original page, not compounded with automatic bounds. Source PDFs are not modified.
- Removed the fixed A-series aspect ratio. Dual-page leaves use the measured safe reading View width / 2 and height; single-page uses its full width. Custom ratios fit inside that viewport. Content is uniformly scaled to fit the selected region, never stretched; incompatible aspect ratios still leave space.
- Settings are scoped to full document identity and actual landscape/portrait viewport shape. Resizing dismisses an unapplied editor draft; a generation token prevents old previews/renders from replacing newer results. Detection bounds are cached for up to 128 pages; rasters are bounded to 1200 × 1800, with at most six pages requested around the current spread.
- `test.ps1`: PASS, 2,042 assertions (1,988 previous plus 54 crop/layout assertions). Added checks cover empty pages, content boundaries, faint edge marks, separate page numbers, nonwhite backgrounds, sparse content, manual/original/auto selection, invalid inputs, both orientations, single-page/custom proportions, raster bounds and content-fit geometry. Many earlier assertions are vertex samples; these are not 2,042 independent scenarios.
- APK compile and v2/v3 signature validation passed. Native PdfRenderer cropping, editor visuals, preference persistence, and on-device rotation/performance are **not** covered by those pure-Java tests. No adb device is connected; no new emulator or device screenshots are claimed.

Device acceptance for this update:

1. Open the white inner pages of the example and a local book. Compare 保留原页 and 自动裁白边; check footer page numbers, marginal notes, and a scanned page. Tinted/noisy backgrounds may intentionally retain more margin.
2. Open 裁边与页面比例. Confirm the original/retained frame and fitted preview agree with the page after applying. Try independent left/top/right/bottom values; cancel must leave existing settings unchanged.
3. Confirm default leaf dimensions follow half the measured viewport width and full height in both orientations. Set different custom ratios/crops in portrait and landscape; rotate/restart and verify each profile returns. Open another book and confirm its settings are independent.
4. Resize or rotate with unapplied edits: the draft closes and is not saved to the other orientation. Restore defaults, then Apply, to return to auto crop and screen-derived ratio.
5. Turn forward/back after cropping, test first/last/blank pages and mixed PDF page sizes, then open another file while rendering. Check for stale textures, missing page content and long pauses.

Automatic detection is a conservative pixel heuristic, not a semantic guarantee. At 1600 px sampling it can miss extremely small or near-white content; manual overrides/original mode are available. Annotation preservation depends on what Android's PDF renderer actually paints.

## v0.1.3 drag from either page (2026-11-17)

User feedback: baseline effect is satisfactory; retain the physical sheet behavior while allowing rightward swipes on the right page to go back. Both halves now accept both swipe directions. Physical sheet origin/front/back textures are unchanged; the original side retains its full-spread travel. Opposite-side gestures use a shorter one-leaf travel to fit the available finger space. Direction locks after touch slop; reversal unwinds the same turn. Tap regions and existing cancellation paths are retained.

Verification: 2,094 core assertions pass (52 new drag assertions). The Android View uses the tested TurnDrag resolver. New cases combine each start half and direction with SpreadState, checking front/back page IDs and completed page sequences; they also cover original-vs-shortcut travel, touch slop, reverse-to-cancel, vertical rejection, flick velocity direction and document boundaries. These are algorithm tests, not injected Android MotionEvents. APK build and v2/v3 signatures pass; native touch feel remains to be confirmed on Find N5.

Device checks: from pages 4–5, swipe left on either half to reach 6–7; swipe right on either half to reach 2–3. Confirm the physical sheet always starts on the correct side. Try short rightward swipes on the right page, drag back before release, vertical swipes, center/edge taps, first/last pages and both device orientations. Confirm one spread per completed gesture and no accidental toolbar toggle on a drag.

## v0.1.4 native UI refinement (2026-11-18)

Official Read You, Librum and Mihon images were inspected; exact source links and decisions are in UI-REFERENCES.md. Implemented compact bottom reading panel, expandable settings, native segmented choices, paired conditional crop inputs, consistent light/dark tokens, system Chinese typography, original icons/launcher icon and styled dialogs. Invalid jump input remains open for correction; resized jump dialogs dismiss to avoid stale window sizing.

Verification:

- Existing 2,094 algorithm assertions pass; no new cosmetic tests that merely mirror styling were added.
- Native APK build and v2/v3 signature validation passed. Algorithm tests do not establish that the new UI renders correctly or that framework callbacks work on device.
- Calculated text/control color ratios: light body 13.90:1, secondary 5.67:1, tonal label 6.09:1, filled label 7.40:1; dark equivalents 11.97:1, 8.14:1, 6.39:1, 8.00:1. This is a token calculation, not a screenshot measurement.
- Emulator retry on this date again stalled: QEMU PID 4696 had 20 suspended threads and no adb connection. The task-owned process was stopped. No native screenshots, visual signoff, TalkBack pass, or real-device interaction/performance claims are made.

Device checks: install update; center tap opens compact bottom controls without reducing page size; open-file, close, previous/next and page jump work; settings expands layout, orientation, cover and crop controls. Verify active choices and preferences survive restart. In crop settings, automatic/original mode hides manual fields; custom ratio reveals width/height; apply, cancel and reset preserve their semantics. Check invalid page numbers, file errors, loading, long filenames, both themes, folded/unfolded portrait/landscape, large font scale 1.3+, focus/accessible labels, and disabled animations. Verify native dialog buttons remain reachable with the keyboard open.

## v0.1.5 crop sliders (2026-11-18)

User feedback: entering four crop percentages is cumbersome; use sliders. Replaced manual margin EditTexts with four native SeekBars, 0–40% in 0.1% steps, current percentage labels and 48 dp decrement/increment icons. Buttons disable at bounds. Preview redraws from the existing bitmap on each change, without PDF raster work during dragging. A bounded vertical editor keeps the preview above a separately scrolling control area; preview height adapts to the available dialog height. Apply/Cancel/Reset and document/orientation preference keys are retained. Custom ratio still has width/height text fields. Earlier finer manual values round to the nearest 0.1% in the draft; cancellation does not save that rounding.

Verification: native APK build and v2/v3 signature checks pass, versionCode 6 / 0.1.5-prototype; signer matches published v0.1.0. Existing 2,094 core algorithm assertions pass. No tests were added solely to mirror framework widget construction. `adb devices` still lists no device; the previously suspended emulator was not retried. The assertions do not validate slider event routing, native layout, IME or accessibility, and no screenshots or gesture-performance claims are made.

Device checks: drag each edge independently and confirm both percent and retained/fitted preview change while the preview stays visible; scroll to bottom and repeat; test 0%, 40% and single-step adjustments; verify first/last step buttons disable. Switch crop modes and return to manual to retain the draft; Apply persists, Cancel leaves the book unchanged, Reset clears the draft and selects automatic crop. Reopen after restart/rotation to verify the correct document/orientation values. Test portrait/landscape, both themes, outer/inner screen, font scale 1.3+, native accessibility actions and custom-ratio keyboard visibility. Confirm controls scroll vertically without accidental crop changes.

## v0.1.6 GPU paper curl (2026-11-18)

The dual-page prototype uses the pinned Apache-2.0 android-PageFlip geometry/shaders with separate PDF front/back textures, finger-height-dependent curl and restrained local shadows. The former Canvas effect remains selectable. Rasterization and texture uploads happen when a page batch changes, not for each drag frame. Immutable frames use a single-slot mailbox and reference-counted bitmap batches. An owned EGL worker catches graphics setup/draw failures and reverts to Canvas; the UI waits for the current batch to be presented. Fitted page dimensions are unchanged while the projection uses the full window for curled corners.

Verification: `test.ps1` passes 3,834 assertions, including page identities, immutable poses, resource retirement, a simulated unsupported graphics configuration or failed swap, and the generation/ready gate. `test-engine.ps1` runs 84,084 sampled poses through the actual engine's CPU mesh builder, checks finite geometry/UV/shadow buffers, portrait dual-page and borrowed texture lifetime, and checks corner overhang and independent engine projections. `test-render.ps1` runs the actual render worker against a host EGL stub, checking unsupported-configuration fallback, partial cleanup, stale failure suppression, delayed surface release, and replacement/pause races. These counts are sampled checks, not independent end-to-end scenarios. The host platform/GL stubs do not execute real shaders, EGL, Android touch events or framework lifecycle callbacks. An independent source review identified graphics startup fallback, readiness, viewport clipping and global projection concerns; the implementation was revised and host regressions added. The local SDK build and signature checks pass.

Native installation, rendered shadows/back-face appearance, EGL failure recovery, background/foreground and rotation behavior, memory use, frame time and power draw remain **unverified**: no Android device is connected and the previously attempted emulator did not start. No claim of smoother performance or visual fidelity on Find N5 is made. The new effect is a prototype and can be switched back in settings.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 7, versionName `0.1.6-prototype`, 91,294 bytes, SHA-256 `241c92c01a13f53d4003bf8a380a706d46d36888974f72f783228eb448fea847`. Its signer certificate SHA-256 is `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a`, matching the published v0.1.0 prototype. The six shaders and Apache license/notice are present in the APK.

Device acceptance: (1) compare both effects on the same PDF; from 2–3 flip forward to 4–5, checking page 4 on the back and 5 underneath, then reverse. (2) Drag from each half in both directions, vary the starting height, cancel and test first/last blank pages. (3) Compare portrait/landscape, inner/outer display, custom narrow and wide page ratios, automatic/manual crops, rotation or folding mid-turn. (4) Switch effects, background/foreground and reopen the app; wait for loading to finish, then test buttons, swipes and volume keys. (5) Inspect shadows and readability against the old effect; measure frame time and memory with the same PDF/pages, display brightness and warm/cold cache before judging performance.

## v0.1.7 page scrub and stable loading notice (2026-11-19)

The reading panel's progress indicator is now a native 48 dp SeekBar. Dragging changes only the displayed target page; release jumps straight to its spread, without intermediate PDF renders or flip animations. Cancellation and document replacement do not commit. The slider remains usable while a previous target is loading; render generations discard superseded results. Selecting another page in the currently visible spread changes the focus without rerendering that spread. The page-number dialog remains available. Loading and errors appear in a separate top safe-area notice, so their visibility cannot resize the bottom panel.

`test.ps1` passes 3,883 core assertions, including scrub preview without state mutation, one-time release, cancellation, replaced document, first/last pages, single-page and both cover pairing modes. The 84,084-pose engine test and host render-worker failure/lifecycle test also pass; APK compilation and signature verification pass. These are host-side checks: no device is attached, so the actual SeekBar touch routing, accessibility actions, panel stability, PDF latency and appearance have not been validated on Find N5.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 8, versionName `0.1.7-prototype`, 95,390 bytes, SHA-256 `7f02c75dfd6ca12dce244468497fab73092ca6c516e6762f29a8d7c6479bade0`. Its signer certificate SHA-256 is `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a`, matching the earlier prototype.

Device acceptance: in folded and unfolded portrait/landscape, open controls and drag from beginning to end and back; the label tracks the selected page and the book changes only on release. Interrupt a drag by scrolling vertically, rotating or hiding controls and confirm it is cancelled. Drag again while a complex PDF is still loading; only the final selected spread should appear. Check same-spread selection, first/last pages, a one-page PDF, cover modes, single/dual layouts, page-number input, TalkBack/keyboard adjustment, and light/dark or large-text layouts. Watch that the top loading/error notice appears without moving the bottom panel.

## v0.1.8 PDF header/footer separation (2026-11-19)

Added a PDF-specific, disabled-by-default section editor under “PDF 页面”. The header and footer percentages apply after the existing crop and are saved separately per document and actual viewport orientation. The preview shows the current page's cut lines and output. When enabled, the safe reading viewport is used in full; the saved custom ratio is restored when disabled. The PDF is rendered once per page to an intermediate bitmap, then three ordered slices are composed at a common scale with median corner-sampled paper color in the gaps. The original document is not modified. Flat sampling cannot reproduce a gradient, image or textured paper, and a cut line can split a glyph; the editor calls out these limits.

`test.ps1` passes 4,829 assertions, including section boundaries, source coverage, orientation-independent fitting, ratios and robust color samples. `test-sections.ps1` exercises the actual painter through host pixel stubs for source crops, header/body/footer order, edge placement, background color and destination offsets. A synthetic tinted-page before/after was also inspected through that host painter. The host tests do not run Android PdfRenderer or native Canvas. Find N5 visual layout, PDF/scan appearance, touch controls, accessibility, memory and performance remain unverified because no device is connected.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 9, versionName `0.1.8-prototype`, 103,582 bytes, SHA-256 `40b0d50570dc4b6fdb177ce47763b9e8f08b5b1abeb78e1e347afdcee5ffa697`. Its signer certificate SHA-256 is `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a`, matching the previous prototype.

Device acceptance: test a white PDF and a cream/scanned PDF, cover and body pages, single/dual layouts, both orientations and folded/unfolded windows. Set each slider independently including 0% and 40%; inspect cut lines for text crossing and compare preview with the rendered result. Confirm Apply/Cancel/Reset, per-book and per-orientation persistence, crop interaction, same-page and odd/even page turns, and optional custom-ratio restoration. Check that a resize closes an unapplied draft. On gradients/photos, inspect the sampled color and disable or adjust if the flat fill is unsuitable. Confirm EPUB/TXT/Markdown are not presented as supported yet.

## v0.1.9 bookshelf, sensitivity and PDF crop refinements (2026-11-19)

The independent prototype now has a bookshelf adapted to MJ PDF's recent/library/folders organization, with explicit PDF or folder selection, search, sort, favorites, status, covers and per-book progress. It migrates the old prototype's last book and position once. It does not access an installed MJ PDF app's database or implement its complete library. Folder rescan is manual; different URIs for one file may produce duplicates. File grants and app-owned fallback copies are handled independently, with no deletion of source documents.

Turn sensitivity is adjustable with a higher default; the final pointer displacement is included in a quick swipe. The previous Canvas mesh and its selector were removed. On a GPU failure the reader remains usable with static, immediate turns. Manual PDF crops may mirror left/right on even PDF pages, independently for each book and orientation. PDF header/footer separation adds an optional content-bounds trim. The body keeps its original split boundaries; header/footer horizontal positions and uniform scale are preserved, and one raster pixel is retained around detected ink. Detection uses contrast against sampled paper color, so very faint ink or textured backgrounds may not be identified perfectly. Preview scans on the worker and reuses row extents during slider changes.

`test.ps1` passes 2,908 host assertions covering page state, current turn gestures, sensitivity and crop parity. The lower count than previous versions reflects removal of tests for the deleted Canvas mesh, not removal of curl-engine checks. `test-library.ps1` passes 27 checks of catalog persistence, filtering, migration, concurrent imports, fallback copies and safe source handling with a fake platform store. `test-sections.ps1` exercises the actual section painter on synthetic host bitmaps, including trimming, blank sections, offset crops and body preservation. `test-engine.ps1` passes 84,084 sampled poses of the current curl engine; `test-render.ps1` passes worker failure and surface-lifecycle simulations. The APK build and v2/v3 signature verification pass; its dex contains the new library/crop logic and no deleted `TurnGeometry` class. Build output directories are cleaned before compilation to avoid stale classes.

No Android device is attached. Actual Find N5 installation, fold/rotation behavior, file-picker permissions, native Canvas/EGL, UI accessibility, feel, latency and performance remain unverified; the host platform substitutes do not test these. On a phone, test multiple PDFs from both file and folder selection, restart and progress recovery, favorite/status/removal without touching the source, and denied/revoked grants. Check sensitivity and turns from both sides; test mirrored asymmetric crops on actual odd/even pages and both orientations. Compare normal and strong header/footer previews with the page output for clean, faint, colored and scanned PDFs, including covers, blanks and 0/40% cuts. Verify that disabling strong mode restores the untrimmed sections.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 10, versionName `0.1.9-prototype`, 124,060 bytes, SHA-256 `69481f37612111878c2508726d2a80d71d423b0720f13adae0332844fc629fe1`. Its signer certificate SHA-256 is `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a`, matching the earlier prototype.

## v0.1.10 compact loading notice (2026-11-19)

The centered 48 dp spinner and separate loading message are replaced by a compact, non-interactive notice with a 14 dp spinner and short text. It sits in the bottom-right safe area while reading, and moves to the top-right safe area when the bottom controls are open. It is overlaid rather than inserted into the reading controls; errors remain separate and the notice exposes a polite accessibility live region. The existing loading/busy and jump-retry decisions use the notice's actual visibility.

`test.ps1` passes 2,908 existing page-state and navigation assertions, and `test-render.ps1` passes the graphics worker failure/lifecycle simulations. The APK builds and passes v2/v3 signing verification. No Android device is connected, so the new notice's native position, appearance, touch passthrough, TalkBack behavior and appearance in short or large-font windows remain unverified. Check loading and jump in portrait/landscape, folded/unfolded and with controls both open and closed; verify errors and retries remain visible and that the panel does not move.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 11, versionName `0.1.10-prototype`, 124,060 bytes, SHA-256 `53afa8988b0db2f41c1e594ed6cc79a0a9ab7ffb38e08c9bb079d3ef262de071`. Its signing certificate is unchanged from previous prototype builds.

## v0.1.11 per-book page pairing and crop parity (2026-11-19)

The former global cover checkbox is replaced with an explicit per-book pairing choice. “首页在右” yields blank–1, 2–3 and so on; “首页在左” yields 1–2, 3–4 and so on. The current focused PDF page is preserved when changing the choice. Pairing is shared by the book's portrait and landscape layouts; a book without an explicit setting inherits the old global preference. The crop preview reports the actual PDF page number, odd/even parity and, only when manual even-page mirroring is active, “（镜像）”. The page selected with the reading progress control determines which page is previewed.

`test.ps1` passes 5,298 host assertions, including both pairing arrangements across one- to twelve-page documents, first/last spreads, forward and reverse page identities, focused-page preservation, single/dual transitions and mirror applicability. `test-library.ps1` passes 32 host checks including per-book preference isolation and the previous global setting fallback. `test-engine.ps1` passes 84,084 sampled current-engine poses; `test-render.ps1` and `test-sections.ps1` also pass. The APK builds and passes signature verification.

No Android device is connected: native controls, parity labels, actual PDF page textures, folded/rotated layouts and gesture feel remain unverified. On Find N5, test a PDF with intentional cross-page artwork, switch both choices at the beginning, middle and end, reopen each of two books with different choices, and rotate. For odd and even PDF pages, open crop preview, toggle manual mirroring, change crop mode and verify that the marker and retained area agree; check preview selection via the page progress control. Check light/dark themes, large text and TalkBack.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 12, versionName `0.1.11-prototype`, 124,060 bytes, SHA-256 `691a58c98c02df82d1b36b85053a23b8d1deb494ee45cea16761e26b3fabb94e`. Its signing certificate is unchanged from previous prototype builds.

## v0.1.12 PDF scan filters and matched paper color (2026-11-19)

An optional per-book PDF filter offers original, enhanced color and enhanced grayscale with adjustable contrast, brightness, color-cast correction and sharpening. Original mode remains the default. The before/after preview uses a downsampled selected page, updates on a worker and cancels superseded processing; the original PDF is never modified. Page cropping is determined from the original. The filter is applied to the cropped render before sampling its paper color and composing header/footer sections, so both section gaps and filtered-page letterboxing use the post-filter paper color. Section previews use the same order; crop previews explicitly show the unfiltered page. Paper color is a flat sample and cannot reproduce textures or gradients.

`test-filter.ps1` passes 31 synthetic pixel checks and 11 checks of the actual `PdfSession` control flow with a fake PDF renderer, including original-mode preservation, contrast, color neutrality, grayscale, sharpening, cancellation before bitmap writeback, strong and normal section composition, and filtered gap/letterbox colors. `test-library.ps1` passes 36 checks including per-book filter persistence; `test.ps1` passes 5,298 checks; `test-engine.ps1` passes 84,084 sampled curl poses; `test-render.ps1` and `test-sections.ps1` pass. A synthetic tinted-page before/after generated by the actual filter was visually inspected on the host; it is not a real PDF or Android screenshot. The APK builds and passes v2/v3 signature verification.

No Android device is connected, so Find N5 filter appearance, real PDF decoding, accessibility, preview interaction, memory use, page preparation time and animation smoothness remain unverified. Test a low-contrast color scan, a grayscale scan, a clean text PDF and a page with photos in both orientations. Compare original/color/grayscale, move all sliders, check Apply/Cancel/Reset and persistence across books, and inspect fine text at high contrast or sharpness. Enable header/footer separation and strong trim, check that gaps and fitted margins match the filtered paper, and exercise rapid slider changes and page jumps. A filter cannot reconstruct missing scan detail; neutralization may misjudge highly colored or textured pages.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 13, versionName `0.1.12-prototype`, 132,252 bytes, SHA-256 `1e924516c59bb08e3afba92962774a84cd8e7904b1a7f16a7bb6247c67023139`. Its signer certificate SHA-256 is `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a`, matching earlier prototype builds.

## v0.1.13 manual section margins and magnification (2026-11-19)

The automatic content-bound trim and its image scan are removed. Two independent sliders control the amount cropped from the outer edge of the selected header and footer, from 0–100% of each section; the body is unchanged and the preview shows the manual boundaries. The previous automatic-trim preference is ignored, with new manual values defaulting to zero while the existing section heights are preserved. The section settings remain scoped to book and orientation.

The PDF filter dialog now starts with a synchronized, center-cropped 200% before/after detail preview. Both panels fill their preview rectangles and share pinch, drag and plus/minus/reset controls; the preview source is bounded to 1,200 pixels on its longest side, and obsolete filter work is cancelled. The reader has a top-right magnifier that retains the displayed spread, supports 1–6× pinch, drag and buttons, and returns to the same position on close/back. It immediately shows existing page images, then attempts a cancellable higher-resolution render with an eight-million-pixel total cap; failure leaves the existing images available.

`test.ps1` passes 5,416 host assertions including manual cut geometry, magnifier and comparison viewport bounds, focal-point stability, retained bitmap ownership and high-resolution size limits. `test-library.ps1` passes 40 checks including migration from the old automatic setting and orientation isolation. `test-gestures.ps1` passes six pointer bookkeeping checks with fake platform events. `test-filter.ps1` passes 31 pixel checks and 11 actual `PdfSession` control-flow checks with a fake renderer; section, render worker and 84,084-pose curl-engine tests also pass. The APK builds and passes v2/v3 signature verification.

No Android device is connected. Actual Find N5 touch routing, pinch feel, visual legibility, high-resolution PDF rendering, memory, fold/rotation handling and accessibility remain unverified; fake platform tests do not exercise Android's actual gesture detector, Canvas or PdfRenderer. On device, verify both manual cut sliders at 0%, intermediate and 100% for tinted/filtered pages and compare the section preview; confirm upgrade from the previous automatic setting. Inspect the filter comparison at different zoom levels and positions, including rapid slider changes. Open and close the magnifier on single/dual pages, cover and final spreads, with and without filters, rotate/fold, background/foreground, use back and buttons, and confirm reading position and page turns remain intact.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 14, versionName `0.1.13-prototype`, 140,444 bytes, SHA-256 `72da47768d38f6ea399a40d4b959cb91fcc52a6c94a7d71de6917618dc4339e7`. Its signer certificate SHA-256 is `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a`, matching earlier prototype builds.

## v0.1.14 persistent floating magnifier (2026-11-19)

The corner icon supports dragging a circular lens onto the current page. It remains at the target after release, can be dragged again, and is dismissed by its own close button or system back. A tap on the icon opens the lens at the focused page's center; a pinch on the lens adjusts magnification. Touches outside the lens and close button are passed to the reader. The lens retains its source image until a newly rendered spread is ready, then refreshes; resizing remaps its aim within the viewport. High-resolution upgrades remain bounded and cancel obsolete work. Close and document changes release retained images.

`test.ps1` passes 5,427 host assertions, including lens placement at viewport edges and safe insets, narrow windows, resize, retained-page ownership and resolution limits. `test-gestures.ps1` passes 12 fake-platform gesture checks, including dragging from the icon, release, a tap, movement delivered only on release and cancellation. `test-filter.ps1`, `test-sections.ps1`, `test-library.ps1`, `test-engine.ps1` (84,084 poses) and `test-render.ps1` also pass. The APK builds and verifies using v2/v3 signatures.

No Android device is connected, so actual Android touch dispatch and pass-through, dragging during display cutout/edge conditions, the lens appearance, real PDF detail, memory use, fold/rotation behavior and accessibility remain unverified. On Find N5, drag the icon to text, release and drag the lens again, test its close button and back, pinch, turn pages outside it, and rotate or fold in both single- and dual-page modes. Check page corners, clipped/filtered pages and high-resolution updates, and confirm the reading panel stays usable.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 15, versionName `0.1.14-prototype`, 144,541 bytes, SHA-256 `ee6f672a27a24a84d49bb4a051db5bafc5df980fd5c82a6204d9d8b7af1c0796`. Its signer certificate SHA-256 is `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a`, matching earlier prototype builds.

## v0.1.15 rounded-square lens and pinch handling (2026-11-20)

The floating lens uses a square with modestly rounded corners; hit testing follows that shape. Its magnification range is now 1–5×, starting at 2.5×. The lens tracks both pointer IDs and updates its scale incrementally in either direction, with reduced sensitivity near overlapping fingers and immediate reversal after reaching a zoom limit. While the lens is open, its parent view groups keep a gesture's pointers together; this avoids sending a second finger to the close button or the page. After a finger lifts, the remaining pointer is rebased before dragging resumes. The lens and filtered-page rendering still use the existing retained image and bounded high-resolution upgrade.

`test.ps1` passes 5,434 host assertions including rounded-corner hit testing and existing lens placement/ownership checks. `test-gestures.ps1` passes 40 fake-platform checks, including zoom in and out, movement near overlapping fingers, immediate reversal at both limits, a final change on pointer-up, three-pointer handoff and cancellation. `test-filter.ps1`, `test-sections.ps1`, `test-library.ps1`, `test-engine.ps1` (84,084 poses) and `test-render.ps1` pass. The APK builds and verifies using v2/v3 signatures.

No Android device is connected. Host tests do not exercise Android's actual view dispatch, touch sampling or Canvas. On Find N5, check the square shape and close button, pinch both directions slowly and quickly, reverse after the 1× and 5× limits, put the second finger on/outside the lens or its close-button area, lift either finger, then drag again. Verify touch pass-through and page turning outside the lens, including after rotation/folding and close.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 16, versionName `0.1.15-prototype`, 144,541 bytes, SHA-256 `5a2c56e9b2e86a72c2e8a63c5a9086c3810480cec8f0bd821e031e6133cb04ae`. Its signer certificate SHA-256 is `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a`, matching earlier prototype builds.

## v0.1.16 transient lens, mirrored crop default and initial text formats (2026-11-20)

The magnifier remains transient within the current reader session, is closed on pause/document change, and does not save view state. Unset PDF crop profiles default to even-page mirroring on; previously saved values are retained. The manual mirror switch appears before the margin sliders and Reset restores the new default.

The bookshelf accepts PDF, TXT, Markdown and EPUB. TXT and a basic Markdown subset use the existing page-turn surface with a worker-owned text layout, 14–30 sp global font setting, per-book character offsets and pagination based on the current viewport. PDF-only controls are hidden for reflowable documents. The initial EPUB implementation follows its package spine for text-only trial reading and marks unsupported images. Fixed-layout EPUB and any EPUB containing encrypted resources are rejected. CSS, links, complex Markdown and EPUB formatting are incomplete, and no full EPUB compatibility is claimed. The EPUB XML parser rejects DTDs and tolerates Android's DOM factory lacking Xerces-specific feature flags.

`test-reflow.ps1` passes 14,042 host checks covering format selection, UTF-8/UTF-16/GB18030 decoding, bounded input, Markdown subset, EPUB package order and path validation, DTD rejection, Android-like XML factory feature behavior, line pagination and anchor lookup. `test-reflow-session.ps1` passes eight checks of the real session control flow with a fake Android layout/canvas, including page clipping, resizing, cancellation and bitmap/file ownership. `test-library.ps1` passes 43 checks including mixed-format scanning and metadata, `test.ps1` passes 5,435 checks including the new crop default, and the filter, sections, gestures, render worker and 84,084-pose curl-engine suites pass. The APK builds and verifies with v2/v3 signatures.

No Android device is connected. The host tests do not prove Android's real EPUB XML/HTML processing, text shaping, font sizes, touch routing, page-turn graphics, fold/rotation, memory usage or accessibility. On Find N5, import and reopen multiple PDF/TXT/Markdown/EPUB books, check individual reading positions and live zoom, change orientation/size/layout, verify page boundaries contain no missing or duplicated lines, and test large/GB18030/UTF-16 text. Check EPUB warnings, spine order and unsupported files; compare the new crop default with an explicitly saved off setting and ensure the lens closes on leaving a book.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 17, versionName `0.1.16-prototype`, 156,828 bytes, SHA-256 `48df2471f73ff940d53cbddf9f986f69e492d0a08f7c008894fb33b90f43fab6`. Its signer certificate SHA-256 is `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a`, matching earlier prototype builds.

## v0.1.17 unrestricted picker and text appearance (2026-11-20)

The system document picker now requests all openable file types without MIME filters. An alternate chooser uses other installed file managers; when a provider cannot grant persistent access, the existing import path keeps an app-private copy. Import recognizes supported extensions/MIME and can inspect a bounded prefix/ZIP stream for extensionless PDF or EPUB, while rejecting other unknown formats. Folder scanning still recognizes supported extensions and MIME types.

The reflow-only controls now provide a live sample, 14–30 sp size and 1.00–2.00 line spacing sliders, system serif/sans/monospace, system/warm/white/dark paper, automatic or preset ink, and optional custom hex paper/ink colors. Low-contrast combinations show a notice. Choices are shared by text books and preserve the old size setting; Android may use the same CJK fallback for multiple system families. Slider changes do not re-render the document until release. Font/spacing changes repaginate at the retained text anchor; changing only colors reuses the existing layout. The selected paper color is also supplied as the intentionally blank leaf texture for text spreads and the magnifier.

`test-reflow.ps1` passes 14,055 checks including MIME/extensionless EPUB detection, bounded ZIP inspection, preference-independent color/contrast behavior, format parsing and pagination. `test-reflow-session.ps1` passes 12 checks of the actual session using fake Android layout/canvas, including font/spacing propagation, color-only layout reuse, page clipping and ownership. `test-library.ps1` passes 47 checks including legacy size migration, style persistence, extensionless EPUB import and single-close behavior; `test.ps1` passes 5,435 checks, including retained themed blank resources. The PDF filter, sections, gestures, render worker and 84,084-pose curl-engine suites pass. The APK builds and verifies with v2/v3 signatures.

No Android device is connected. Native picker/provider visibility, alternate chooser grants, actual font availability, color presentation, keyboard/short-window layout, rendering of themed blank leaves and real reflow performance remain unverified. On Find N5, select an EPUB from Downloads and another provider with both picker routes, check app-copy fallback, then exercise text appearance presets/custom colors and confirm settings persistence, readable contrast, text position, page turns and magnifier in folded/unfolded and portrait/landscape modes. EPUB still offers text-only trial reading with the limitations listed above.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 18, versionName `0.1.17-prototype`, 165,021 bytes, SHA-256 `76ba4f6fa7b7017caa20be8583e3932eb8afd845d427f825419a0f17df95f610`. Its signer certificate SHA-256 is `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a`, matching earlier prototype builds.

## v0.1.18 jump return and target-page preview (2026-11-20)

A slider or exact-page jump records the first origin of a consecutive sequence. A floating button returns there without creating another history entry; it expires after 15 seconds of idle time once the page is ready, and its timer pauses during dragging, page loading or page-number entry. For reflowable books the saved origin includes the text offset, so the button can resolve a new page after a layout change. The temporary history is cleared when leaving or changing books. The button is an overlay and does not reflow the reading panel.

The progress slider displays a non-interactive target-page thumbnail while dragging. Preview requests are coalesced, use a bounded raster and reject stale results. PDF previews show the uncropped, unfiltered page using a separate non-owning renderer on a dedicated worker; it closes when previewing ends and never deletes the staged document. Text previews use the current reflow layout on the document worker. No intermediate page turns are animated or committed during scrubbing.

`test.ps1` passes 5,457 assertions, including the earliest origin across successive jumps, idle expiry/pause/clear, return ownership and stale/coalesced preview requests. `test-filter.ps1` passes 31 image-filter checks and 16 actual PDF-session/thumbnail control-flow checks with a synthetic renderer, including preview cancellation, bitmap cleanup and non-owning file lifetime. The 14,055-check reflow suite, reflow session, library, sections, gestures, render worker and 84,084-pose curl-engine suites pass. The APK builds and verifies with v2/v3 signatures.

No Android device is connected. The actual overlay position and touch pass-through, thumbnail legibility, Android PDF preview renderer concurrency and speed, large-file memory use, countdown timing, and fold/rotation or accessibility behavior remain unverified. On Find N5, drag across distant pages, pause to inspect thumbnails, release and jump repeatedly, then return to the first location; verify the button remains while loading or dragging and disappears after 15 seconds idle. Repeat for filtered/cropped PDF, reflowable text after changing orientation/font, same-spread targets, failed loads and leaving/reopening a book.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 19, versionName `0.1.18-prototype`, 169,116 bytes, SHA-256 `f9b93f890397944ed4b813fae55b8aa6db9c9dcc9597824d6409244be8e91b65`. Its signer certificate SHA-256 is `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a`, matching earlier prototype builds.

## v0.1.19 shorter return, adjustable lens and adaptive previews (2026-11-20)

The jump-return button expires after five seconds idle, with the existing pause during dragging, loading and page-number entry. The floating lens starts as a 280 × 180 dp rounded rectangle. Its 48 dp lower-right handle resizes width and height independently; a tap opens accessible width/height sliders with Apply, Cancel and Reset. Preferred dimensions are saved globally, while the aim point is never saved. The displayed lens and controls are clamped to the current safe area, and a pending slider edit is cancelled when the window geometry changes.

The crop/ratio and PDF section dialogs use a shared adaptive layout: at sufficient width, their original/result previews stack vertically in a fixed left column and settings scroll on the right. Narrow windows and large system text use a more conservative threshold and keep the preview above the controls. Labels and accessibility descriptions follow the actual before/after arrangement.

`test.ps1` passes 5,490 checks covering the five-second history timeout, independent rectangular lens bounds, safe insets and before/after preview geometry. `test-preview-layout.ps1` passes 13 checks of the actual responsive layout with host view substitutes, including width thresholds, large text, scrolling column parameters and short-window measurement. `test-gestures.ps1` passes 53 checks including independent resize, release, cancellation and pointer handoff; `test-library.ps1` passes 52 checks including lens-size persistence and absence of saved position keys. The PDF section painter tests pass. The APK builds and verifies using v2/v3 signatures.

No Android device is connected, and both attempts to start the local headless emulator failed to reach ADB. Host substitutes cannot verify native Android layout, Canvas, touch dispatch, font rendering or actual Find N5 fold/rotation behavior. On device, test both dialogs on unfolded and folded displays, portrait/landscape and large font sizes; confirm the preview stays visible while scrolling, labels match arrangement, and custom-ratio keyboard entry remains usable. Drag the lens handle horizontally, vertically and diagonally near all edges; use the sliders, Reset, Apply and Cancel; reopen another book and rotate/fold while checking that dimensions persist and the target does not. Verify the return button disappears five seconds after loading, pauses while dragging or entering a page, and returns to the earliest jump origin.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 20, versionName `0.1.19-prototype`, 177,308 bytes, SHA-256 `a5a5c01e9527dc22c1880e9ea0a3ac91dec6becaabc66d5a74f47f464893077e`. Its signer certificate SHA-256 is `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a`, matching earlier prototype builds.

## v0.1.20 fixed magnifier and page-width default (2026-11-20)

The lens settings now offer floating, fixed top and fixed bottom modes. Fixed windows remain anchored while a draggable, dashed four-corner marker shows the sampled source rectangle; dragging either the marker or window changes the target, and pinching updates both zoom and marker bounds. The marker has a minimum 48 dp touch target and directional accessibility actions. Its visible source rectangle is the displayed window size divided by magnification. Touches outside the lens and marker remain available to the reader.

By default the lens width follows the currently rendered page width, including single/dual mode and custom page ratios. Upgrades start with page-width following enabled while retaining the previous height; users may turn that off or resize horizontally, starting from the current visible width. The selected mode, width behavior and dimensions are saved globally; target coordinates remain transient. The settings dialog supports Apply/Cancel/Reset, and rotation or window changes dismiss an unapplied draft.

`test.ps1` passes 5,515 host assertions including top/bottom placement with safe insets, fixed-window stability while moving the target, actual source/hit geometry, page ratios and window sizes. `test-gestures.ps1` passes 60 checks including dragging the fixed target, zooming its source area and unchanged fixed-window position. `test-library.ps1` passes 59 checks including mode, page-width preference, invalid values, existing settings and no saved target coordinates. The APK builds and verifies using v2/v3 signatures with the previous signing certificate.

No Android device is connected. These host tests do not exercise actual Android touch dispatch, graphics rendering, screen-reader actions, real-time performance or Find N5 folding and rotation. On a Find N5, switch each mode, drag and pinch the marked region, drag the fixed window when it covers the mark, and test target and buttons at all screen edges. Verify default page width in single/dual modes with different ratios, custom sizing, Apply/Cancel/Reset, reopening across books, turning pages, PDF and reflow text, folding, rotation and TalkBack.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 21, versionName `0.1.20-prototype`, 177,310 bytes, SHA-256 `1573e62502da8c3a9c2d51ad9f9607fff430179cf189e8e6b86c336507734fcf`. Its signer certificate SHA-256 is `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a`, matching earlier prototype builds.

## v0.1.21 true magnifier split and PDF gap compression (2026-11-20)

Fixed top/bottom magnifier modes reserve a full-width band and resize the book into the remaining area. Closing the lens or selecting floating mode restores the original viewport; resizing is committed on release or Apply to avoid rendering repeatedly during a drag. A bottom-anchored window uses a top-edge resize handle. The available window height is bounded so the book retains space, and the controls, loading notice and jump overlays use the remaining reading area. The source marker follows the actual book bounds even when top/bottom placement changes without changing the book's size.

The default window width is half the available book viewport in dual-page mode and the full viewport in single-page mode, independent of the fitted PDF content ratio. Existing installations return to this corrected default while keeping manual width adjustment available. The per-book PDF orientation profile is derived from the full screen rather than the temporarily shortened viewport.

For PDF header/footer separation, the retained header, body and footer are uniformly fitted as a group: inserted paper-colored gaps shrink first, and only after those gaps are exhausted is the retained content scaled down. Explicit user-selected header/footer trims participate in the fit; no additional source whitespace or content is inferred or removed. Temporary source rasters are bounded to four million pixels and 8,192 pixels per side. Source PDFs are not modified.

`test.ps1` passes 6,233 host checks including 72 split placement scenarios, no overlap, safe insets, screen-width sizing, resize direction, orientation isolation and PDF section fit. `test-filter.ps1` passes 31 filter checks and 96 real `PdfSession` control-flow checks with host pixel primitives, including full-width preservation after manual header/footer trims. PDF section painter, 60 gesture checks, 60 preference checks, the render-worker race suite, 14,055 reflow checks, 12 reflow-session checks and 84,084 curl-engine poses pass. The APK builds and verifies using v2/v3 signatures.

No Android device is connected; the local emulator did not reach ADB in the previous validation attempt. Host checks cannot prove actual Android measurement/layout passes, GL surface behavior, PDF renderer performance, fold/rotation handling or real touch and appearance. On Find N5, open and close both fixed positions on a PDF with visible section gaps, confirm the book never overlaps the band, drag the splitter and verify the gaps shrink before content, then test floating mode, custom page ratio, filters, single/dual pages, reflow books, orientation, folding and back navigation.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 22, versionName `0.1.21-prototype`, 181,407 bytes, SHA-256 `47994742579db5748855e0eeb014afc3e13b74d29f9be4ef95897361f805f0e5`. Its signer certificate SHA-256 is `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a`, matching earlier prototype builds.

## v0.1.22 full-width magnifier and turn positioning (2026-11-20)

Fixed top and bottom modes display a half-book-width source across the full available window width, with a separately reserved control strip. Panel height is adjustable, and the whole source rectangle is constrained to the book bounds. Floating mode uses a fixed 2× scale; neither magnifier mode accepts pinch zoom. A committed forward turn aims at the new left page's top, a backward turn at the new right page's bottom, with a nonblank-page fallback. Canceled turns retain the target. The chosen position is not persisted.

`test.ps1` passes 6,324 checks including panel and toolbar geometry across screen dimensions, all four source bounds, forward/backward targets, narrow fitted pages, cover/end fallbacks and single-page targets. `test-gestures.ps1` passes 50 checks using platform substitutes for single/multiple pointer handling, resize and target confinement. The library, PDF filter and gap rendering, sections, reflow, preview layout, rendering worker, and 84,084-pose page-curl checks also pass. The APK builds and verifies with v2/v3 signatures.

No Android device is connected; the local emulator previously did not reach ADB. These host tests do not verify actual Android layout, touch routing, visual output or Find N5 performance. On-device confirmation is still needed for both fixed positions and floating mode, portrait and landscape, turning in each direction, incomplete spreads, resizing, and PDF section-gap behavior.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 23, versionName `0.1.22-prototype`, 181,404 bytes, SHA-256 `c9ad5d23e939f19e3c7faff26cbac3013fbf19a79bc984fcdcf9dcb0ed1bd0b7`. Signer certificate SHA-256 `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a` matches previous prototype builds.

## v0.1.23 screen-wide magnifier and body-aware turn positioning (2026-11-20)

Fixed modes now extend both the display band and book across the entire reader width; a source rectangle exactly half that width is rendered at 2×. Toolbar buttons still respect safety insets. The source rectangle is clamped to the book on all sides, including whole-pixel height rounding at the maximum panel size. PDF rendering records each page's actual body top and bottom from the section composition. A successful forward turn aligns the sample to the left edge and body top; a backward turn aligns it to the right edge and body bottom. Without configured PDF sections, the full page supplies the vertical bounds.

`test-magnifier-render.ps1` uses the actual Android-targeted painter with software canvas substitutes and checks 24,000 output pixels for 2× scaling across the full display, including the left, right and spine. `test.ps1` passes 6,928 checks including 600 consecutive viewport heights, source confinement and body-aware target coordinates. `test-filter.ps1` passes 31 filter checks and 101 PDF session checks, including body coordinates from real section planning and their use in forward/backward positioning. The gesture, library, section painter, reflow, preview layout, rendering worker and 84,084-pose curl-engine suites also pass. The APK builds and verifies with v2/v3 signatures.

No Android device was attached. A fresh headless emulator could not complete startup, so host tests cannot confirm real Android view layout, display-cutout behavior, touch routing or Find N5 performance. Verify both fixed positions and orientations on the device with PDF sections enabled, including split sizes, manual dragging, completed and canceled page turns, and first/last pages. The full-width content can extend beneath a physical display cutout.

Built APK: package `io.github.tachyonagnes.foldreader.prototype`, versionCode 24, versionName `0.1.23-prototype`, 181,405 bytes, SHA-256 `be5e9cf7dda1d05b4d1ee980524956e60b83d51754c8bce7303de84b5929767a`. Signer certificate SHA-256 `adb1e2486c1065ceaf13554a0fdf935409cca7a86b062ec2d46617e1435c7d7a` matches earlier prototype builds.

## v0.1.24 fixed display and corner alignment (2026-11-20)

On an Android 15 emulator at 1240 × 1124 px, closing and reopening the saved bottom mode in the v0.1.23 APK produced a 420 px wide output surface. In v0.1.24 both the top and bottom modes reopened at the full 1240 px width. The marker and the display now use the same source rectangle. The separate control strip is outside the displayed image.

The installed v0.1.24 APK was tested with the bundled PDF, two-page layout, 10% header and footer sections, and a 270 px display height. Forward turned pages 2–3 to 4–5. Backward returned to pages 2–3. All bounds below are reader coordinates in pixels.

| Placement and turn | Marked rectangle | Display rectangle |
| --- | --- | --- |
| Bottom, forward | (0, 78) to (620, 213) | (0, 854) to (1240, 1124) |
| Bottom, backward | (620, 569) to (1240, 704) | (0, 854) to (1240, 1124) |
| Top, forward | (0, 420) to (620, 555) | (0, 0) to (1240, 270) |
| Top, backward | (620, 911) to (1240, 1046) | (0, 0) to (1240, 270) |

`tests/fixed_display_device.py` reopens a saved mode, turns both ways, reads Android view bounds, and compares pixels from an actual screenshot. After reducing the display to the marked rectangle's size and excluding the marker and binding shadow, the mean grayscale difference was 0.94 on forward turns and 0.36 on backward turns on a 0–255 scale. Touch swipes produced the same bounds. A short canceled swipe retained the target. Resizing to 370 px produced a 185 px tall source. Rotating to 1124 × 1240 px produced a 562 px wide source and a 1124 px wide display. Find N5 hardware remains untested.

The host suites passed, including 6,926 core assertions, 72,000 painter pixel comparisons, PDF section composition, gesture handling, reflow, library and curl rendering. Android verified the upgrade over v0.1.23. The package is `io.github.tachyonagnes.foldreader.prototype`, versionCode 25, versionName `0.1.24-prototype`. The 181,405-byte APK has SHA-256 `0f3e7c7046e72dd34c6ac7d5be74da5936156c8c32ba4420b8e916470040f03d`. Its v2 and v3 signatures use the same certificate as v0.1.23.

## v0.1.25 split divider and reading grip (2026-11-20)

Tested on Android 15 at 1240 × 1124 px and 240 dpi with the bundled PDF. The fixed display measured 1240 × 270 px and the sample measured 620 × 135 px. The book and display shared a 2 px (1 dp) divider in both positions. The center square and right-hand ring each had an independent 72 × 72 px touch target. The same screen previously devoted 72 px of book height to the toolbar.

Dragging the ring horizontally moved the sample between the two leaves while keeping its vertical position and the current spread. Moving the ring by 180 px vertically moved the sample by 90 px. A left drag on the right-only cover stayed on the cover. After a rotation to 1124 × 1240 px, a selected right leaf remained flush with the new right edge and the sample was 562 px wide. Native touch checks also exercised square tap to swap edges, drag to resize, hold to dismiss, reopening with the saved height, and the long-press mode menu on the launcher button.

`tests/fixed_display_device.py` exercises both grips in addition to comparing the sampled text with the display pixels. It accepts `--rotate` for the emulator rotation check. With 10% PDF header and footer sections, a forward turn placed the marked region 85 px below the book's top, and a backward turn ended 85 px above its bottom. The core, gesture, painter, PDF, library, reflow and curl suites passed. Find N5 hardware remains untested.

APK versionCode 26, versionName `0.1.25-prototype`, size 189,599 bytes and SHA-256 `91ae55c017ae2c0ccfaead27bc9e9f4acf42bd95d3c43ff58ba429bda98b61a6`. Its v2 and v3 signatures match the certificate used for v0.1.24.

## v0.1.26 movable reading trackball (2026-11-20)

On Android 15 at 1240 × 1124 px and 240 dpi, the new trackball initially appeared at (1040, 943). Double-tapping and dragging it to (282, 755) left the sampled rectangle unchanged. Its center stayed at those coordinates when the display moved between the top and bottom, and after a force-stop and cold start. A separate touch test resized the display, closed and reopened it, rotated to 1124 × 1240 px and back, and checked that the custom position returned. Library preference tests cover setting a different position for each orientation.

With 10% PDF header and footer sections, a rightward command on the top split put the sample at (620, 359)–(1240, 494). A leftward command put it at (0, 904)–(620, 1039). On the bottom split the corresponding y ranges were 85–220 and 630–765. Touch tests exercised both deflection and tapping the rim. The display measured 1240 × 270 px, the sample measured 620 × 135 px, and the divider measured 4 px (2.5 dp). Downsampling the display and comparing it with the marked book area gave mean grayscale differences of 1.50 and 1.20 for forward and backward turns on a 0–255 scale.

One 12 dp downward move followed by a stationary hold moved the dashed corner from y = 87 to 100 and then 119 in successive bottom-split screenshots. An upward deflection on the same press reversed the motion. Returning to the center and lifting the finger each stopped motion in both placements. The device regression uses raw press/move/release events and measures the marker between events.

The host suites passed, including the 72,000 magnifier-painter pixel checks and 64 library and preference assertions. Android accepted the signed update over v0.1.25. The APK is versionCode 27, versionName `0.1.26-prototype`, 193,693 bytes, with SHA-256 `1834441642c60d2fe4027e498bcf45cc06d9f6020d61540352b5f35b361de784`. APK v2 and v3 signatures use the existing certificate. Physical Find N5 testing is pending.

## v0.1.27 reading controls (2026-11-21)

The Android package was rebuilt with versionCode 28 and the existing signing key. Host checks passed for page geometry, gesture thresholds, reader preferences, PDF sections and filtering, reflow layout, and actual magnifier painter pixels at 1×, 2× and 4×. The device regression script was updated for the faster horizontal flick.

The Android emulator stalled during graphics initialization and no device was attached. The updated menu, trackball feel, pinch gesture, upgrade installation, and Find N5 layout therefore still need on-device verification.

## v0.1.28 trackball sensitivity (2026-11-21)

Host tests cover the saved settings, their limits, default flick thresholds, diagonal rejection, reversed velocity and the movement speed range. At the default setting, a horizontal flick requires 12 dp and 175 dp/s, half of the previous release's thresholds. A slider adjusts both thresholds while retaining the directional checks. A second slider independently adjusts held movement speed from 0.5× to 1.5×, with the former speed at its midpoint.

The package builds with versionCode 29 and the existing signing key. No Android device was attached for this release, so the slider UI and physical trackball feel remain unverified on Find N5.

## v0.1.29 trackball adjustment (2026-11-21)

Host tests verify that the previous horizontal setting 88 and movement speed 100 both map to 50, and that previous lower settings preserve their effective thresholds and speeds within integer rounding. The default trackball diameter is 42 dp, 50% larger than the previous 28 dp. The persisted size is bounded from 28 to 70 dp. Gesture, preference, geometry and magnifier painter tests passed.

The floating lens uses the available screen width when following screen width, including while a two-page spread is open. Tests cover retaining custom widths above the previous 1,200 dp limit and the full-width selection.

The package builds with versionCode 30 and the existing signing key. No Android device was attached, so the resized control, position editor, floating window width, upgrade installation and Find N5 touch feel remain unverified on device.

## v0.1.30 categorized settings (2026-11-21)

Host tests cover global and per-book pairing, PDF crop, filter and section defaults, book-specific overrides, resetting to the global default, separate orientation profiles and legacy partial records. The library, gesture, page geometry, PDF section and filter, reflow, preview layout and magnifier painter suites passed.

The package builds with versionCode 31 and the existing signing key. No Android device was attached. The categorized settings layout, dialog interaction, upgrade installation and Find N5 display remain unverified on device.

## v0.1.32 sound and touch feedback (2026-11-21)

An Android 15 emulator accepted the signed update and displayed separate switches under global reading settings. Turning both switches off, restarting and reopening the settings preserved their state. With sound disabled, a page turn produced no new application SoundPool start. With sound enabled, a page turn produced an application SoundPool start. A short cancelled swipe produced no new start. With haptics disabled, moving the magnifier produced no new application haptic record. With haptics enabled, moving it produced system touch-feedback records.

The bundled CC0 WAV is 0.3 seconds long. Host tests cover the independent preferences and the 250 ms haptic interval, along with the existing gesture, magnifier painter, PDF and page geometry checks. The emulator ran without audio output and has no physical vibration motor, so actual loudness and motor feel on Find N5 remain unverified.

## v0.1.33 reading settings and target gesture (2026-11-21)

On an Android 15 emulator at 1240 × 1124, the compact toolbar showed a rotation control with system, landscape and portrait choices. The expanded settings panel showed global and book scopes on one row, hid the page navigation controls and kept its close button visible. The PDF category exposed the global filter and the book category exposed crop, filter and header/footer controls.

With the fixed magnifier open, a quick swipe starting inside the marked rectangle changed pages 4–5 to 6–7. A separate press lasting 320 ms followed by a vertical drag moved the marked rectangle from y = 0–135 to y = 190–325 without turning the page. Host gesture tests cover early swipes, held drags and an early swipe held beyond the threshold. Settings tests cover the previous global crop and section values no longer affecting book settings. The signed update installed on the emulator. Physical Find N5 verification is pending.

## v0.1.31 long landscape layout (2026-11-21)

On an Android 15 emulator with a 2160 × 1080 viewport, the demo PDF displayed the fixed magnifier at (0, 0)–(698, 1080), with the spread at (702, 0)–(2160, 1080). Forward turns selected the left leaf's top edge, and backward turns selected the right leaf's bottom edge. The displayed pixels and marked rectangle matched after downsampling, with mean grayscale differences of 0.41–0.85 on a 0–255 scale. A narrow 1:2 PDF used a 1080 px wide spread against the right edge and a 1076 px wide magnifier; both leaves filled the available height. Moving the reading trackball to the current side again preserved its vertical position.

A mixed-ratio PDF exposed a stale display width when turning from a 1:2 cover to 7:10 pages. After the layout fix, the display changed from 1076 px to 644 px wide and returned to 1076 px on the reverse turn, maintaining the 4 px divider. Both saved top and bottom modes were exercised in the landscape layout.

On a 1240 × 1124 viewport the existing top split reopened with a full-width 270 px display and a 4 px divider. The fixed-display regression also exercised both page-turn directions, continuous trackball scrolling, position, resizing and reopening. Host geometry, PDF rendering and magnifier painter tests passed. The Find N5's physical outer screen and cutout have not been tested.

## v0.1.34 settings scope icons (2026-11-21)

On an Android 15 emulator, the signed update installed successfully. At 1240 × 1124 and 720 × 1280, the global and book scope controls showed their globe and book icons with distinct selected states. Switching to book settings exposed the corresponding controls, and accessibility labels and checked states remained available. The native build, signature verification and gesture regression passed. Find N5 hardware remains untested.
## v0.1.35 magnifier refresh after crop (2026-11-21)

On an Android 15 emulator at 2160 × 1080 with a left fixed magnifier open, applying a 21.4% top crop changed the book's left edge from 702 to 217 px and the display width from 698 to 213 px without closing the magnifier. The 4 px divider remained aligned. Comparing the marked source with the scaled output gave a mean grayscale difference of 0.48 on a 0–255 scale. The completed frame and sampled page updated after the crop. The signed APK build, gesture and section checks, geometry suite and magnifier painter checks passed. The actual Find N5 remains untested.
The same version adds the paper-curl renderer to single-page reading. On a 720 × 1280 Android 15 emulator, screenshots captured during forward and reverse drags showed an actual curved sheet, and the pages settled from 2 to 3 and back to 2. With the top magnifier open in automatic single-page free mode, a held target drag moved its bounds to (240, 555)–(600, 690); after turning from page 2 to 3 the bounds remained unchanged. Host tests cover the 99 ms and 100 ms gesture boundary and 3,960 single-page geometry poses. No physical Find N5 validation was performed.
An additional dual-page check selected explicit free mode and turned from pages 2–3 to 4–5: the marked bounds remained (240, 555)–(600, 690). This also exercised switching from single-page to double-page curl rendering without restarting the activity.
## v0.1.36 compact reading settings (2026-11-21)

The signed update installed on an Android 15 emulator. The same reduced settings typography and icon sizes were inspected at 540 × 1200, 720 × 1280 and 1240 × 1124, while retaining 48 dp controls. At 1.3× system font scale on the narrow viewport, option groups changed to vertical layout and global/book switching remained functional. Settings text continues to respect system font scaling; the book-text preview keeps the reader's selected text size. The responsive editor-layout host tests passed. Find N5 hardware remains untested.
## v0.1.37 tactile control and fixed magnifier (2026-11-21)

On an Android 15 emulator at 1240 × 1124, the top fixed display stopped at 430 px when the remaining PDF page reached its full-width aspect ratio; dragging further did not expand it. Captured resize frames retained the original page proportions and width, with the old page clipped temporarily until the resized render arrived. A 10% header/footer split was enabled: the marker's bottom stopped at y = 1054 while the book ended at y = 1124. Tapping the trackball did not change pages; a right flick moved from pages 6–7 to 8, placing the marker at the new body's top; a left flick returned to 6–7 at the previous body bottom. A separate free-mode boundary flick was also exercised.

The feedback-frequency slider changed from 50 to 55 and the haptic toggle remained separate. The emulator's supported LOW_TICK primitive recorded scales around 0.19–0.20 during slow movement and 0.40 during fast movement. With system touch feedback disabled the service reported those effects ignored for settings. Host tests cover frequency persistence, distance/velocity gating, body-edge decisions including missing pages and split header/footer, retained page geometry, viewport bounds, PDF sections, gesture handling and curl geometry. Physical intensity, fit, performance and motor feel still require Find N5 verification.
## v0.1.38 outward flicks (2026-11-21)

On an Android 15 emulator with a 10% header/footer split, a leftward flick while the source was in the middle of the left page returned from page 8 to pages 6–7. A rightward flick from the middle of the right page advanced to page 8. A tap left the page unchanged. The fixed-display device regression also verified inward leaf switching, both outward page turns, diagonal rejection, held scrolling, split resizing and source-pixel alignment. Host gesture tests cover arbitrary vertical positions, partial and single-page views, first/last blank leaves, and movement direction. Find N5 touch feel remains untested.
The same build reserves a narrow top-edge strip above a fixed magnifier for system gestures. On the emulator, two successive downward swipes revealed the system bars and opened NotificationShade; the magnifier target did not move, while a drag farther inside the display did move it. The divider now has a visible close button: top and bottom placement, close/reopen, and side-by-side landscape closure were exercised. Holding the square no longer closed the display, and placing the reading grip beside the divider moved the close button clear of it. The updated fixed-display device regression passed. Android's immersive system-bar behavior can require a second swipe.
