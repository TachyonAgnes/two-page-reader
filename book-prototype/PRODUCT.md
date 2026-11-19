# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

An OPPO Find N5 owner reading PDFs across the unfolded inner display.

## Product Purpose

Evaluate paper-like two-page reading: turn the right-hand sheet around the middle spine to expose the next spread. The user explicitly rejected scrolling two pages vertically and selected physical sheet turning.

## Capabilities and Constraints

This is a native interaction prototype in a derivative of MJ PDF V3.1.0. It opens local PDFs, uses the actual following page as the back of a sheet, supports drag/cancel/reverse and the cover-pairing choice. An independent bookshelf borrows MJ's core organization and tracks progress per book; it is not the full MJ integration. No document edits, telemetry or network permission.

## Product Principles

- The paper motion is the primary interface; chrome stays quiet.
- Reading defaults to immersive fullscreen. Direction follows the system by default; landscape is a user-selected option, not a launch requirement.
- Preserve the real PDF layout and page order.
- Default to conservative margin removal and viewport-derived leaf proportions. Allow original/manual crop and custom ratios, saved independently per book and orientation. Preserve content aspect ratio rather than stretching it to fill a leaf.
- Commit navigation only after a completed gesture.
- State testing evidence separately from device performance claims.
- EPUB, TXT and Markdown are future formats. Keep format-specific controls explicit: PDF page crop and header/footer separation are PDF-only, not global reader settings.
