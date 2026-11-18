# UI refinement references — 2026-11-18

This pass refines the reading prototype's controls while retaining full-screen paper turns, cropping and saved orientation settings. No library/cloud features are added.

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

Reference screenshots were viewed. The new native UI has compiled but has **not** been visually verified on Android: the emulator remained suspended and no adb device was connected. Reference screenshots must not be presented as this app's output, and no browser mockup substitutes for a native capture. See VALIDATION.md.

## Follow-up from user feedback — v0.1.5

Manual crop now uses full-width native sliders with live percentage readouts and 0.1% step controls, replacing the paired edge text inputs described in the original refinement. The actual page preview remains fixed above scrolling settings. This follows the user's explicit slider request; no additional external design source is claimed. Custom page ratio keeps its width/height fields. Native visual verification remains pending.
