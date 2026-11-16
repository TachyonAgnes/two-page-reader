# Validation record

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
