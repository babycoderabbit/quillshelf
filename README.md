# Quillshelf

**Quillshelf** is an offline-first Android e-reader built with Kotlin, Jetpack Compose, and an Apple iOS 26/27-inspired **Liquid Glass** interface. Read reflowable documents across your phone or tablet with zero tracking, zero ads, and full control over your local library.

## Supported Formats
- **PDF** (MuPDF reflow engine + outline & heuristic chapter detection)
- **EPUB & MOBI** (Readium Kotlin Toolkit + native TOC/NCX)
- **DOCX** (lightweight custom ZIP/XML parser)
- **Markdown (`.md`) & Plain Text (`.txt`)**

## Key Features
- **Liquid Glass UI:** Translucent frosted glass panels (`Modifier.blur()` on Android 12+, clean semi-transparent fallback on Android 11), Light & Dark themes, and custom accent presets.
- **Full-Device Library & Organization:** Scans internal storage and SD cards in place (no duplicate copies), deduplicates by content hash, and organizes books across **Reading Now**, **Books & Documents** (grouped or 6-way sort), **Favorites**, **To Read**, **Have Read**, **Collections**, **Formats**, **Folders**, **Downloads**, and a **7-day Trash** bin.
- **5-Icon Action Row & Multi-Select:** Long-press any book to toggle Favorite, To Read, Have Read, manage Collections, Share, Edit metadata (title override, author, series), or Move to Trash — or multi-select for bulk Copy, Share, Collections, and Trash.
- **Per-Book Reader Settings:** Independently saves page color mode (**White**, **Black**, **Sepia**, **Gray**, **High Contrast**, **Follow System**), horizontal/vertical page flipping, volume-button page turns, font scaling, typeface, text direction (LTR/RTL/System), margins, and progress indicator mode per book.
- **Study & Power-User Tools:** Inline highlights, notes, bookmarks, in-app **Notes & Highlights** manager, app-wide Dictionary, external **Translate / Web Search / Dictionary**, **Full-Screen Mode**, **Multi-Document Switcher**, **Screen-On Timer**, metadata-only **Backup & Restore**, and 7 interface languages (**English, Arabic, Greek, Latin, German, French, Spanish**).

## Privacy & Updates
- **100% Offline-First:** No analytics, no telemetry, no accounts. See [PRIVACY.md](PRIVACY.md) and [TERMS.md](TERMS.md).
- **In-App Updates:** Signed releases on [GitHub Releases](https://github.com/babycoderabbit/quillshelf/releases) are detected automatically inside the app for seamless in-place updates.

## License
Quillshelf is licensed under the [MIT License](LICENSE). See **Settings → Other → About & Licenses** inside the app for third-party component licenses (including MuPDF AGPLv3 and Readium BSD 3-Clause).
