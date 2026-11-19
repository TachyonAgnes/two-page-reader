# Bookshelf references

The independent prototype's bookshelf follows the recent/library/folders organization, search, favorites, reading statuses, and progress concepts of MJ PDF V3.1.0 (GPL-3.0-or-later). Relevant upstream source in this repository includes:

- `app/src/main/java/com/gitlab/mudlej/MjPdfReader/ui/home/HomeModels.kt`
- `app/src/main/java/com/gitlab/mudlej/MjPdfReader/ui/home/HomeLibraryController.kt`
- `app/src/main/java/com/gitlab/mudlej/MjPdfReader/ui/home/RecentTabController.kt`
- `app/src/main/java/com/gitlab/mudlej/MjPdfReader/ui/home/LibraryTabController.kt`
- `app/src/main/res/layout/activity_home.xml`

The prototype uses its own native Android interface and SharedPreferences catalog; it does not link MJ PDF's Room database, full file manager or document identity code. It does not read an existing MJ PDF installation's private data. Folders are scanned only after selection via Android's document picker and must be selected again to rescan; identity is based on the returned URI. The full MJ PDF source, attribution and license are retained in the repository.
