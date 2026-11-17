# Prototype reading surface

Mode: Read. Native Android controls; system typography, sizes in sp, interactive targets at least 48 dp. No branding redesign of upstream MJ PDF.

The focal interaction is a curved, two-sided sheet turning around the center spine. Static pages remain readable under it. Finger drag controls progress; completion decelerates, cancellation returns without changing page. Reduced animations uses an immediate committed change for button actions.

Light surface #E9E5DD, text #282B27, primary #385C50; dark surface #202520, text #E3E8DF, primary #AECDBA. PDF paper remains white. Controls respect status/navigation insets and scale with system text. Errors appear in a status region with an open-file recovery action.

First viewport: the PDF fills the immersive reading viewport with all app chrome and system bars hidden. Preserve page aspect ratio, but remove fixed decorative margins and animation-reserve scaling. Keep only display-cutout safety insets around the book. System bars can be temporarily revealed by an edge swipe without resizing the pages.

A center tap reveals a scrollable native controls overlay; side taps and horizontal drags continue to turn pages. The overlay includes file selection, pairing, page navigation and orientation. Closing it does not change book dimensions. Default orientation follows the system, respecting its rotation setting; landscape and portrait locks are explicit, persisted options. First use shows a brief native hint. Loading has an overlay progress indicator; errors reveal the controls for recovery. Back closes an open controls overlay before leaving the Activity.

No marketing header, decorative cards, fake book covers or extra visual effects beyond page curvature, perspective and a restrained paper shadow.

Horizontal drag direction chooses navigation on either half of the book. A leftward drag always advances the right sheet; a rightward drag always brings the left sheet back. Keep the original full-spread travel for drags starting on that physical sheet. Opposite-side convenience drags use a one-leaf travel distance so they can complete before the nearby screen edge. Lock direction after the initial horizontal touch slop; reversing towards the start unwinds the same sheet rather than switching turns. Center taps still toggle chrome, side taps still choose previous/next by position, and vertical/multitouch cancellation remains.

Page geometry now follows the measured reading View: half its width and all its height for each leaf in dual-page mode, the full width in single-page mode. Recompute on resize/fold/rotation. Content is conservatively cropped and uniformly fit inside each leaf; never distort text to force a fill. A custom width:height ratio still fits wholly inside the viewport.

The crop editor is a scrollable native dialog with a draft and explicit Apply/Cancel. It previews the actual uncropped page with a retained-area outline and a second fitted result. Choose original/auto/manual crop, four manual edge percentages, and screen/custom ratio. Scope saved settings to the full document identity plus actual landscape/portrait window shape. Rotation/resize dismisses an unapplied draft. Automatic crop is the default; preserve isolated marks, provide an original-page option and retain safety margins.
