# Find N5 Reader

This repository imports the complete Git history of [MJ PDF](https://gitlab.com/mudlej_android/mj_pdf_reader). It is an independent derivative, not an official MJ PDF release and not a native GitHub fork relationship.

- Upstream release baseline: `V3.1.0`
- Baseline commit: `4c43fe2ca68abc74a03143e46b999a3558c1cf62`
- Source upstream: `https://gitlab.com/mudlej_android/mj_pdf_reader.git`
- Development branch: `feature/find-n5-book-turn`
- GitHub home: `https://github.com/TachyonAgnes/find-n5-reader`
- License: retained [GNU GPL v3](LICENSE), with original notices and third-party licenses preserved. New prototype code is GPL-3.0-or-later.

## Current milestone

[book-prototype/](book-prototype/) is an independently installable Android interaction prototype. It renders real PDFs using Android's platform PdfRenderer, then turns actual front/back pages around a central spine. It does **not** yet replace MJ PDF's existing scroll-based reader.

The prototype deliberately uses a separate application ID and generated original demonstration PDF. No upstream app signing keys, PDF files from the user, or credentials are included.

See [the prototype guide](book-prototype/README.md), [the design](docs/research/2026-11-16-find-n5-pdf-reader-proposal.md), and [the implementation plan](docs/superpowers/plans/2026-11-16-book-turn-prototype.md).

## Upstream updates

```sh
git remote add upstream https://gitlab.com/mudlej_android/mj_pdf_reader.git
git fetch upstream --tags
```

Review and test upstream changes before merging them. Do not assume the current upstream main branch is identical to the pinned release.
