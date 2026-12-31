# Quillshelf Reader v1.6.0 — Skill Orchestration Summary

## Selected Skills & Execution Order
1. **`/ui-designer`** — Fixed search bar height and centering, library header truncation/spacing, compact multi-select bars, and unified theme colors across reader overlays and the Read Aloud mini player.
2. **`/ux-researcher`** — Linked streak card 7-day checkmarks to actual daily reading history with dynamic motivational copy, and anchored `"Read from here"` to full sentences.
3. **`/accessibility-tester`** — Maintained readable contrast on theme-matched play buttons, header controls, and compact multi-select surfaces across light and dark modes.
4. **`/diagnosing-bugs`** — Traced the `32.mp4` giant search oval, clipped header title, static streak message, and ~12s TTS startup delay to their root causes.
5. **`/mobile-developer`** — Added dual-mode TTS support (direct system engine selection + buffered WAV neural playback), gapless dual `MediaPlayer` pool, pitch-preserving speed/pitch control, Bluetooth media button forwarding, and transient audio-focus auto-resume.
6. **`/kotlin-specialist`** — Implemented `TtsTextFilter`, `TtsAudioCache`, `TtsAudioPlayerPool`, progressive chunking, chapter-end stop logic, DataStore preferences (zero Room schema changes), and unit tests.

## Summary of Changes

### Phase 1 — `32.mp4` UI & Layout Fixes
- **Search bar (`LiquidGlass.kt`, `LibraryScreen.kt`):** Fixed collapsed and active search bars to a compact `46.dp` height with vertically centered icon, placeholder, and text input.
- **Streak card (`LibraryScreen.kt`):** Computed `Sun`–`Sat` checkmarks strictly from recorded weekly reading activity (removing streak backfill) and added dynamic messages for 0, 1 (with/without streak), 2–3, 4–5, 6, and 7 completed days.
- **Library header (`LibraryScreen.kt`):** Tightened header height (`46.dp`), button sizes (`38.dp`), and spacing; removed redundant book count from the top bar so the title fits without truncating.
- **Reader overlays (`ReaderTtsMiniPlayer.kt`):** Replaced hardcoded navy/cool-gray colors with active theme-derived surface and accent colors.
- **Multi-select bars (`BookActionsHost.kt`, `MultiSelectTopBar.kt`):** Slimmed the top selection header (`44.dp`) and docked the action bar near the bottom (`12.dp`) while keeping selection controls reachable.

### Phase 2 — Dual-Mode TTS & Read-from-here Fix
- **Progressive chunking (`KokoroSherpaEngine.kt`):** Splits first spoken chunk short (40–55 chars) for faster startup, then up to 100 chars per subsequent chunk.
- **Natural 1.0x generation + pitch-preserving speed (`KokoroSherpaEngine.kt`, `TtsAudioPlayerPool.kt`):** Generates offline Piper audio at natural `1.0x` and applies speed (`0.5x–3.0x`) and pitch (`0.7x–1.3x`) via `PlaybackParams`.
- **Gapless dual player & WAV cache (`TtsAudioCache.kt`, `TtsAudioPlayerPool.kt`, `TtsPlaybackController.kt`):** Preloads the next synthesized WAV file on the idle `MediaPlayer` while the active player speaks.
- **System engine discovery (`KokoroSherpaEngine.kt`):** Discovers installed Android TTS engines for direct mode playback.
- **Read-from-here fix (`ReaderViewModel.kt`):** Anchors to the full sentence containing the selected character offset so leading words are never clipped, and assigns `chapterIndex` to every sentence.

### Phase 3 — Smart Read Aloud Extras
- **Text filter (`TtsTextFilter.kt`, `TtsTextFilterTest.kt`):** Strips decorative brackets, footnote markers, bare URLs, repeated divider symbols, and optional user literal/regex skip rules.
- **Stop at chapter end (`ReaderTtsMiniPlayer.kt`, `TtsPlaybackController.kt`, `ReaderViewModel.kt`, `ReaderScreen.kt`):** Added `"End of chapter"` option in the Sleep Timer menu.
- **Background controls (`TtsPlaybackService.kt`, `TtsPlaybackController.kt`):** Forwarded `ACTION_MEDIA_BUTTON` to `MediaButtonReceiver.handleIntent(...)` for Bluetooth buttons and added auto-resume after transient audio focus loss (e.g., phone calls).
- **Preferences (`ReaderSettings.kt`, `ReaderPreferencesDataStore.kt`):** Added DataStore keys for pitch, system engine package, symbol filtering, custom rules, highlight color, and language voice map (zero Room schema changes).

## Verification
- Version bumped to `1.6.0` (`versionCode = 35`).
- Brace balance and model property checks run prior to push.
- Push to GitHub Actions `Android CI` on tag `v1.6.0` pending final verification.
