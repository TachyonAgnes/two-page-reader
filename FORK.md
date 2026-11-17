# Find N5 Reader

This repository imports the complete Git history of [MJ PDF](https://gitlab.com/mudlej_android/mj_pdf_reader). It is an independent derivative, not an official MJ PDF release and not a native GitHub fork relationship.

- Upstream release baseline: `V3.1.0`
- Original upstream baseline commit: `4c43fe2ca68abc74a03143e46b999a3558c1cf62`
- Corresponding GitHub baseline after LFS conversion: `c6a686b87d5117c176fdd3ae72077d28e7247b91`
- Source upstream: `https://gitlab.com/mudlej_android/mj_pdf_reader.git`
- Development branch: `feature/find-n5-book-turn`
- GitHub home: `https://github.com/TachyonAgnes/find-n5-reader`
- License: retained [GNU GPL v3](LICENSE), with original notices and third-party licenses preserved. New prototype code is GPL-3.0-or-later.

## Current milestone

[book-prototype/](book-prototype/) is an independently installable Android interaction prototype. It renders real PDFs using Android's platform PdfRenderer, then turns actual front/back pages around a central spine. It does **not** yet replace MJ PDF's existing scroll-based reader.

The prototype deliberately uses a separate application ID and generated original demonstration PDF. No upstream app signing keys, PDF files from the user, or credentials are included.

See [the prototype guide](book-prototype/README.md), [the design](docs/research/2026-11-16-find-n5-pdf-reader-proposal.md), and [the implementation plan](docs/superpowers/plans/2026-11-16-book-turn-prototype.md).

## GitHub import and original history

GitHub rejected the initial push because the old history includes `PdfiumAndroid/mj_pdf_reader.zip` (119,913,896 bytes). This path was converted to Git LFS throughout history. No commits were squashed or removed; authors, messages and source content were retained. Commit IDs changed, and historical tags here point to the converted commits.

The conversion used Git LFS 3.7.1, `git lfs migrate import --everything --skip-fetch --include=PdfiumAndroid/mj_pdf_reader.zip`. The [commit map](docs/import/lfs-commit-map.csv) records original SHA → converted SHA. The baseline tree differs only by `.gitattributes`; the prototype source tree is identical before and after conversion.

The [v0.1.0 prototype release](https://github.com/TachyonAgnes/find-n5-reader/releases/tag/v0.1.0-prototype) includes `original-history.bundle`, captured and verified before conversion. It contains the full original history, upstream refs and original tags, plus the first prototype commits. This is an archival backup; use the regular GitHub repository for ongoing development. Each release APK and its corresponding source are attached to the same release/tag.

Branches named `upstream-*` preserve converted snapshots of the official branches; `main` and `feature/find-n5-book-turn` contain prototype development. The local `upstream` remote continues to refer to GitLab's original history.

## Upstream updates

```sh
git remote add upstream https://gitlab.com/mudlej_android/mj_pdf_reader.git
git fetch upstream --no-tags
```

GitLab's commits and tags use original IDs; do not merge its unconverted history directly into the converted GitHub branches or overwrite the converted tags. Cherry-pick reviewed upstream fixes, or repeat the same LFS conversion in a separate checkout before a larger update. Review and test all updates; the current upstream main branch is not the pinned release.
