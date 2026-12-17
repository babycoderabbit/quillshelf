# Privacy Policy — Quillshelf

**Effective Date:** December 18, 2026  
**Developer:** Quillshelf (`babycoderabbit/quillshelf`)

Quillshelf is built to be **offline-first** and **private by default**. Your reading library, notes, and habits belong exclusively to you.

## 1. Data We Do NOT Collect
Quillshelf does **not** collect, transmit, sell, or share:
- Personal identifiers (name, email, phone number, device ID)
- Analytics, crash telemetry, usage tracking, or behavioral profiling
- Advertising IDs or third-party tracking SDKs
- Contents of your books, documents, notes, highlights, or dictionary

## 2. Storage & Device Permissions
- **All Files Access (`MANAGE_EXTERNAL_STORAGE`):** Used solely to scan and index supported e-books and documents (`.pdf`, `.epub`, `.mobi`, `.md`, `.txt`, `.docx`) directly in place on your device and SD card without copying them. You can exclude folders or toggle hidden-file scanning at any time in **Settings → File Scan**.
- **Install Packages (`REQUEST_INSTALL_PACKAGES`):** Used only when you explicitly tap to install an update downloaded from official GitHub Releases.

## 3. Local Storage & Backups
- Reading progress, per-book reader settings, highlights, bookmarks, Collections, Trash records, and your app-wide Dictionary are stored locally on your device in an app-private Room database and DataStore.
- **Auto-Backup:** Stored in an app-private folder (`files/backups/`) and contains metadata only (progress, notes, bookmarks, Collections, and dictionary) — never book files. Manual export/import uses Android's Storage Access Framework (`CreateDocument` / `OpenDocument`) only when you trigger it.

## 4. Optional Network Access
Quillshelf operates completely offline, except when you use optional online actions:
- **GitHub Update Checks:** Checks the public GitHub Releases API (`api.github.com/repos/babycoderabbit/quillshelf/releases`) to notify you when a newer version is available.
- **Translator / Web Search / External Dictionary:** Only opens your device's browser or chosen dictionary app when you explicitly tap **Translate**, **Web Search**, or **Dictionary** on selected text.

## 5. Contact
For privacy questions or issues, open an issue at: https://github.com/babycoderabbit/quillshelf/issues
