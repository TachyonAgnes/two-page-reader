# Prototype reading surface

Mode: Read. Native Android controls; system typography, sizes in sp, interactive targets at least 48 dp. No branding redesign of upstream MJ PDF.

The focal interaction is a curved, two-sided sheet turning around the center spine. Static pages remain readable under it. Finger drag controls progress; completion decelerates, cancellation returns without changing page. Reduced animations uses an immediate committed change for button actions.

Light ground #EAE7DF, surface #FAF9F5, tonal #E4EBE2, ink #202B25, secondary #58675D, primary #335E49. Dark ground #171D1A, surface #252D28, tonal #35443B, ink #E7EEE6, secondary #BAC8BD, primary #B2D4BD. PDF paper remains white. Shared ReaderUi owns color roles, focus/disabled/pressed states, fields, dialogs and typography. Controls respect system insets and font scaling. Errors reveal recovery controls.

First viewport: the PDF fills the immersive reading viewport with all app chrome and system bars hidden. Preserve page aspect ratio, but remove fixed decorative margins and animation-reserve scaling. Keep only display-cutout safety insets around the book. System bars can be temporarily revealed by an edge swipe without resizing the pages.

A center tap reveals a compact bottom floating reading panel, up to 560 dp wide and inset from system controls. Header: document title, open-file and close icons. Navigation: previous, tappable page range, next and settings; a thin progress bar reflects the actual page range. Settings expand below with segmented layout/orientation, cover pairing, crop editor and example. Short windows scroll the panel, never resize the book. A 160 ms fade/12 dp entrance honors disabled system animations. Side taps and drags retain their behavior. Default direction follows the system; landscape and portrait locks remain explicit. Loading and errors have visible recovery states. Back closes controls before leaving the Activity.

No marketing header, decorative cards, fake book covers or extra visual effects beyond page curvature, perspective and a restrained paper shadow.

Horizontal drag direction chooses navigation on either half of the book. A leftward drag always advances the right sheet; a rightward drag always brings the left sheet back. Keep the original full-spread travel for drags starting on that physical sheet. Opposite-side convenience drags use a one-leaf travel distance so they can complete before the nearby screen edge. Lock direction after the initial horizontal touch slop; reversing towards the start unwinds the same sheet rather than switching turns. Center taps still toggle chrome, side taps still choose previous/next by position, and vertical/multitouch cancellation remains.

Page geometry now follows the measured reading View: half its width and all its height for each leaf in dual-page mode, the full width in single-page mode. Recompute on resize/fold/rotation. Content is conservatively cropped and uniformly fit inside each leaf; never distort text to force a fill. A custom width:height ratio still fits wholly inside the viewport.

The crop editor remains a scrollable native dialog with draft/Apply/Cancel. A green retained-area outline accompanies the original page and a second fitted result. Crop mode is segmented; only manual mode reveals the four percentage fields, in two columns. Only custom ratio reveals width/height fields. Scope settings to document identity and viewport orientation. Rotation/resize dismisses the unapplied draft. Automatic crop stays conservative with original mode and safety margins. The page-jump dialog shares field styling and leaves invalid input open for correction.

Typography: system CJK fallback and Latin sans; 18 sp medium title, 14–16 sp controls/fields, 13–14 sp explanatory copy. No bundled fonts. Original 24 dp line icons sit in 48 dp touch targets. Control corners 10–12 dp, panel 16 dp, dialogs 20 dp. Large-font option groups become vertical. Reference sources and decisions: UI-REFERENCES.md.
