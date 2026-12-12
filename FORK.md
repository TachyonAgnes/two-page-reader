# Two Page Reader source history

Two Page Reader started from the complete Git history of Mudlej’s MJ PDF. The `book-prototype/` app is built and released independently. [MJ PDF source](https://gitlab.com/mudlej_android/mj_pdf_reader) · [Original README and contributor acknowledgments](https://github.com/TachyonAgnes/two-page-reader/blob/V3.1.0/README.md)

- Upstream release baseline: `V3.1.0`
- Original upstream baseline commit: `4c43fe2ca68abc74a03143e46b999a3558c1cf62`
- Corresponding GitHub baseline after LFS conversion: `c6a686b87d5117c176fdd3ae72077d28e7247b91`
- Source upstream: `https://gitlab.com/mudlej_android/mj_pdf_reader.git`
- Development branch: `feature/find-n5-book-turn`
- [GitHub repository](https://github.com/TachyonAgnes/two-page-reader)
- License: retained [GNU GPL v3](LICENSE), with original notices and third-party licenses preserved. New prototype code is GPL-3.0-or-later.

## App source and dependencies

The APK distributed here is built from [book-prototype/](book-prototype/) and uses Android’s platform PDF renderer. The APK has its own app ID and includes an original demonstration PDF.

- The paper-turn effect adapts eschao’s android-PageFlip Java engine and shaders. [Source and modifications](book-prototype/third-party/pageflip/UPSTREAM.md) · [Apache-2.0 license](book-prototype/third-party/pageflip/LICENSE)
- Markdown uses commonmark-java 0.24.0 and its extensions. [Dependency versions and checksums](book-prototype/third-party/commonmark/UPSTREAM.md) · [BSD-2-Clause license](book-prototype/third-party/commonmark/LICENSE.txt)
- The Quiet Notes theme inspired the optional reading typography preset. [Quiet Notes](https://github.com/andrewchen0623/obsidian-quiet-notes)

The upstream modules and their license files remain available in the repository. The release tag identifies the corresponding source for each APK. [App guide and build instructions](book-prototype/README.md)

## GitHub import and original history

GitHub rejected the initial push because the old history includes `PdfiumAndroid/mj_pdf_reader.zip` (119,913,896 bytes). This path was converted to Git LFS throughout history. No commits were squashed or removed; authors, messages and source content were retained. Commit IDs changed, and historical tags here point to the converted commits.

The conversion used Git LFS 3.7.1, `git lfs migrate import --everything --skip-fetch --include=PdfiumAndroid/mj_pdf_reader.zip`. The [commit map](docs/import/lfs-commit-map.csv) records original SHA → converted SHA. The baseline tree differs only by `.gitattributes`; the prototype source tree is identical before and after conversion.

The [v0.1.0 prototype release](https://github.com/TachyonAgnes/two-page-reader/releases/tag/v0.1.0-prototype) includes `original-history.bundle`, captured and verified before conversion. It contains the full original history, upstream refs and original tags, plus the first prototype commits. This is an archival backup; use the regular GitHub repository for ongoing development.

Branches named `upstream-*` preserve converted snapshots of the official branches; `main` and `feature/find-n5-book-turn` contain prototype development. The local `upstream` remote continues to refer to GitLab's original history.

## Upstream updates

```sh
git remote add upstream https://gitlab.com/mudlej_android/mj_pdf_reader.git
git fetch upstream --no-tags
```

GitLab's commits and tags use original IDs; do not merge its unconverted history directly into the converted GitHub branches or overwrite the converted tags. Cherry-pick reviewed upstream fixes, or repeat the same LFS conversion in a separate checkout before a larger update. Review and test all updates; the current upstream main branch is not the pinned release.
