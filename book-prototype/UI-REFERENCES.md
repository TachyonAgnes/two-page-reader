# UI refinement references — 2026-11-18

This pass refines the reading prototype's controls while retaining full-screen paper turns, cropping and saved orientation settings. No library/cloud features are added.

## Floating magnifier resize — 2026-11-22

- [Android window magnification](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/packages/SystemUI/src/com/android/systemui/accessibility/WindowMagnificationController.java) uses distinct corner drag targets to adjust the corresponding sides of the window.
- [CanHub Android Image Cropper](https://raw.githubusercontent.com/CanHub/Android-Image-Cropper/main/cropper/src/main/kotlin/com/canhub/cropper/CropOverlayView.kt) draws corner strokes on the crop boundary and tracks a larger touch area around them.

The floating reader lens uses an inset, rounded corner stroke with a 48 dp touch target. The stroke remains attached to the visible frame when the lens reaches a screen inset. The existing green placement handle stays centered on the bottom edge.

## Primary references actually inspected

- [Read You](https://github.com/ReadYouApp/ReadYou): official [reading screenshot](https://raw.githubusercontent.com/ReadYouApp/ReadYou/main/fastlane/metadata/android/en-US/images/phoneScreenshots/read.png) and [settings screenshot](https://raw.githubusercontent.com/ReadYouApp/ReadYou/main/fastlane/metadata/android/en-US/images/phoneScreenshots/settings.png). Adopted separated reading actions/settings, heading hierarchy, generous targets and restrained color. This is an RSS reader, not a PDF feature reference.
- [Librum](https://github.com/Librum-Reader/Librum): [reader screenshot from its README](https://github.com/Librum-Reader/Librum/assets/69865187/bf1d0401-62bd-4f4e-b008-523fb2efd275). Adopted compact reading actions and document/page context, adapted to a reachable bottom panel rather than copying its desktop layout.
- [Mihon](https://mihon.app/): [official dark library screenshot](https://mihon.app/home/phone.dark.webp). Secondary reference for dark surfaces and selected-action treatment; not evidence about its reader controls.

Third-party screenshots were used for local inspection only. No third-party code, screenshots, icons or font files were added to the APK. New line icons and launcher artwork were authored here under the prototype license.

## Implemented direction

Warm off-white / forest green with matched dark colors; 48 dp touch targets; compact bottom controls that expand into settings. Selected choices use tonal fill and outline. Crop inputs appear only when active, in labeled pairs beside a real page preview. Shared ReaderUi owns control, field, dialog, focus, icon and type styling. Framework Views/dialogs preserve the existing dependency-free build; this is not a claim that the Material 3 library was integrated.

## Chinese typography

- Document title: system sans-serif-medium, 18 sp; native dialogs use platform title sizing.
- Controls and fields: system sans-serif-medium or sans-serif, 14–16 sp.
- Explanatory text: system sans-serif, 13–14 sp, 1.4× line spacing plus 2 dp.
- Page numbers: same family, tabular figures where supported.
- CJK uses the device's own fallback, which varies by device. No system font file is extracted or redistributed. At fontScale 1.3, option groups switch to vertical layout.

## Evidence boundary

For the original 2026-11-18 pass, reference screenshots were viewed while the emulator was unavailable. Subsequent native emulator checks are recorded in VALIDATION.md.

## Follow-up from user feedback — v0.1.5

Manual crop now uses full-width native sliders with live percentage readouts and 0.1% step controls, replacing the paired edge text inputs described in the original refinement. The actual page preview remains fixed above scrolling settings. This follows the user's explicit slider request; no additional external design source is claimed. Custom page ratio keeps its width/height fields. Native visual verification remains pending.
