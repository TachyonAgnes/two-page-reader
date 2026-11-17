# Prototype execution ledger

Plan: ../docs/superpowers/plans/2026-11-16-book-turn-prototype.md

- Source: complete filtered clone; V3.1.0 = 4c43fe2ca68abc74a03143e46b999a3558c1cf62; working branch feature/find-n5-book-turn; GitLab upstream preserved.
- User hosting correction: GitHub, account discovered through Git Credential Manager as TachyonAgnes. Created private repository TachyonAgnes/find-n5-reader; preserve the full official GitLab source history because its GitHub mirror contains only README and LICENSE.
- Ruling: implement the first accepted milestone as a separate native prototype using platform PdfRenderer — avoids coupling gesture validation to the missing PDFium build environment; full upstream integration remains unverified and subsequent.
- Ruling: existing dedicated clone provides isolation; no second worktree is needed.
- Environment: JDK 17 and SDK/build-tools 35 available; no adb-connected phone; WSL distribution unavailable. Upstream baseline Gradle failed with `java.io.IOException: Unable to establish loopback connection`, including a retry with IPv4 preference and no persistent daemon.
- Pre-flight: State produces page identities for View and loader; Geometry only produces vertices for View. Both share zero-based indexes and -1 blank sentinel.
- Task 1: complete — RED observed for cover/page state; GREEN with 47 state assertions before geometry.
- Task 2: complete — RED observed for missing spatial coordinates; GREEN with 1,982 combined state/geometry assertions.
- Task 3: implemented — native PDF picker, original generated eight-page PDF, mesh-based front/back turn, completion/cancel, reverse, navigation, layout controls, state restore, APK packaging and signing.
- Review: fresh code reviewer found a shared-cache race across Activity recreation. Fixed with per-open temporary files owned by PdfSession. RED reproduced overlapping copies, then GREEN including cancellation and I/O failure cleanup (1,988 combined assertions).
- Runtime limitation: official Android emulator 37.2.13 and API 35 image installed in ignored local tools directory. QEMU startup reaches suspended threads and never registers with adb; no native screenshots or device gesture claims can be made. Do not bypass host controls to force it to run.
- Final integration remains subsequent: platform-rendered interaction prototype is delivered before MJ PDF reader integration; user should evaluate its motion on Find N5.
- GitHub import (2026-11-17): first push rejected because upstream history contains a 119,913,896-byte ZIP. Verified a complete original-history.bundle backup, then converted only that path to Git LFS. All 560 reachable commits were mapped; feature ancestry remains 463 commits at conversion time. Source tree comparison shows only .gitattributes changed. Original/converted IDs are recorded in docs/import/lfs-commit-map.csv; the original GitLab remote remains intact.
- GitHub source delivery: main, feature/find-n5-book-turn, four upstream snapshot branches and all 11 upstream tags successfully pushed. The historical ZIP uploaded to LFS and local object/pointer integrity checks passed. Original-history bundle SHA256: 504E2ACA816FFDE3E97B623330DC6B367DE2953A36961B47B8FC1842F636378E.
- Release delivery (2026-11-17): private prerelease https://github.com/TachyonAgnes/find-n5-reader/releases/tag/v0.1.0-prototype targets 0d90ab2f07edcf9617c41e86d9508b4be9bd9f68. Uploaded fold-reader-prototype.apk, original-history.bundle and SHA256SUMS.txt; all remote asset sizes and SHA-256 digests match local files. APK SHA256: 5D77E8D1F5AE09ACE30F107A2694BB4B5DBB2A7C56A446FF81FA7C445CF30902. This completes prototype packaging/delivery, not Android runtime acceptance or full MJ PDF integration.
