# android-PageFlip source attribution

Source: https://github.com/eschao/android-PageFlip

Pinned commit: `6c361e0932c80c360fdf5f7de06963031e8c26d2` (2024-04-11).

Imported: the 18 Java engine files in `PageFlip/src/main/java/com/eschao/android/widget/pageflip` and six GLSL files from `PageFlip/src/main/res/raw` (packaged under this prototype's `res/raw`). The sample app and its images are not imported. Engine copyright headers are retained. License: Apache-2.0, reproduced here and inside the APK's `assets` directory.

Local modifications (2026-11-18):

- PageFlip: explicit dual-page mode independent of aspect ratio; controlled fold geometry driven by the reader's immutable frame, including single-page turns from either edge, including the upstream animation's second-half radius constraint; safe minimum mesh allocation; full-window projection around fitted pages; subtle depth-tested spine shadow; explicit GL cleanup.
- VertexProgram, Page, FoldBackVertexes and ShadowVertexes: per-engine projection matrix (rather than a mutable process-global matrix); Page also borrows cache-owned texture IDs with ownership-aware teardown.
- ShadowVertexes: remove invalid GLES 1.x texture enable state in the GLES 2.0 drawing path.
- PageFlipUtils and shadow texture setup: quieter black-only self-shading and clamped texture edges.
- Resources keep original names; build generates the library R namespace locally. No JitPack binary or NDK dependency.

Adapter code under `src/io/github/tachyonagnes/foldreader` remains GPL-3.0-or-later. This attribution describes modified upstream files; it does not relicense their original code.
