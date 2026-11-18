# OpenGL paper curl implementation plan

> **For agentic workers:** Use superpowers:executing-plans to implement this plan task by task, then obtain one fresh whole-change review.

**Goal:** Deliver a signed Android prototype using the reviewed eschao curl renderer with an in-app legacy comparison option.

**Architecture:** Keep SpreadState, TurnDrag, PDF raster/crop and preferences as authorities. BookView hosts a TextureView and owned EGL worker while retaining the existing Canvas renderer. Immutable frame snapshots and reference-counted bitmap batches cross the UI/GL boundary. Vendor only pinned Java engine/shaders under Apache-2.0, with explicit local changes for externally controlled progress, orientation-independent dual pages and shared texture ownership.

**Tech Stack:** Existing Java Android Views, PdfRenderer, GLES 2.0; SDK/build tools 35; no NDK or new binary dependency.

**Spec:** ../../research/2026-11-18-page-curl-options.md and the user's instruction to execute the recommendation.

## Global constraints

- Keep fullscreen, system orientation default, optional locks, safe viewport geometry, crop sliders and custom ratios.
- Preserve independent PDF front/back page identities, cancellation, cover/last-page blanks and either-half swipes.
- New curl is default in dual-page mode; single-page keeps its existing immediate navigation behavior. Settings offer 纸张卷曲 / 旧版翻页.
- No PDF rasterization or texture upload on each drag frame. GL consumes immutable state; current rasters remain alive until all owners release them.
- Native performance/visual acceptance must not be claimed without device evidence; current emulator is unavailable.

## Review focus

1. Pages closing/replacing while GL consumes a frame: no recycled bitmap reads or unbounded pending frames.
2. Cancel, reverse, cover and final blank: correct static/turning texture identity and one navigation commit.
3. Portrait dual-page, narrow ratios and end-of-turn geometry: finite vertices and bounded buffers.
4. Pause/resume, GL context loss and renderer switching: rebuild textures, clear stale state, keep controls usable.
5. Shadow depth/blending and texture coordinates: real back content, non-power-of-two clamp, no full-page tint.

## Task 1 — Frame contract and ownership

Files: new CurlFrameSpec.java, SharedResource.java, LatestFrame.java; tests/CoreTests.java and test.ps1.

- [x] Add failing assertions for forward/back face mapping, snapshot immutability, endpoint and finite gesture mapping, ref-counted retirement, latest-frame replacement and close.
- [x] Implement pure-Java snapshot/ownership helpers. Retain existing page state as the only navigation authority.
- [x] Run test.ps1 to green and record evidence.

## Task 2 — Renderer and app integration

Files: third-party/pageflip/src + licenses; res/raw shaders; new CurlSurface.java; BookView.java; MainActivity.java; build.ps1; AndroidManifest.xml.

- [x] Import engine at 6c361e0932c80c360fdf5f7de06963031e8c26d2, preserving license headers and recording local modifications; include license in APK assets.
- [x] Add controlled double-page geometry and borrowed texture IDs. Handle second-half curl using upstream's boundary/radius adjustment, reject degenerate endpoints, soften local shadows and add subtle spine shading.
- [x] Implement GL-thread texture cache and latest-frame consumption, context rebuild, error fallback and tracing; render only on demand.
- [x] Wire host lifecycle and persisted effect selection. Existing gestures determine progress; vertical grip affects curl shape. Keep single-page legacy behavior.
- [x] Build APK; add meaningful geometry/lifetime regression checks where practical; inspect GL setup and asset packaging.

## Task 3 — Review and delivery

- [x] Run full core tests, build and signer comparison; check APK version/license/shaders.
- [x] Obtain one fresh whole-change review; fix correctness findings with regression checks.
- [x] Update validation/design/readme and prepare v0.1.6-prototype release artifacts for publication with matching source and checksum.

## Execution ledger

- Existing dedicated feature checkout is retained; no additional worktree is needed. User execution approval covers this planned change and established private GitHub delivery workflow.
- No native runtime evidence is currently available; release remains a device-validation prototype.
- Ruling: use an owned TextureView/EGL worker instead of GLSurfaceView — a reviewer found that framework GL-thread creation failures cannot be caught for fallback — cost: a larger lifecycle surface requiring real-device confirmation.
- Ruling: `setPages` takes ownership of fresh bitmaps only, matching all current callers, rather than adding per-image sharing for a future incremental cache — cost: a future cache must change that contract before reusing bitmaps across batches.
- Task 1: pure ownership/frame tests passed; Task 2: the real mesh host regression caught and fixed tiny-viewport allocation and passes 84,084 sampled poses. Core tests pass 3,834 assertions.
- Final review: unsupported EGL setup/swap regression RED→GREEN with SafeRender; ready-gate regression RED→GREEN; corner projection/per-engine matrix regression RED→GREEN. Surface recreation also invalidates readiness and rearms the watchdog. These host checks do not establish Android runtime behavior.
- The actual render worker was additionally exercised with host EGL/TextureView stubs: unsupported-config fallback, cleanup, loss during initialization and delayed texture release pass. A stale cleanup that could stop a newer surface/resumed session was found RED→GREEN with queued race checks. These are not native-device checks.
