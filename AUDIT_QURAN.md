# Quran page audit (Kotlin port vs qibla_master_prototype3.html)

## Checked by running code (real)
- assets/quran.json == HTML QURAN_DATA: 114 surahs, 6236 ayahs, 0 text differences
- assets/tafsir/1..114.bin == HTML TAFSIR_GZ: 114 files, 0 differences
- QuranIndex.kt (EN, AR, BN, AYAHS, JUZ_START, MADANI) == HTML globals / sbn(): all equal
- Static scan of all Kotlin files: every R.string / project import resolves; no missing imports found by the scan

## Fixed
1. Search box had no 120 ms pause (HTML qSearchT): the whole fuzzy search ran on the main thread for every key.
   QuranViewModel now keeps `query` (box text) and `applied` (search text). Typing waits 120 ms; empty box, pill tap,
   tapped word / suggestion, restore after the reader and Home search apply at once (like the HTML).
2. Possible lost letters while typing: the box was reset from the (late) search state. The box now follows
   `QuranViewModel.input` (the raw text), never the delayed state.
3. QuranText.bnN / normLat / QuranList used Java `\s`; the HTML uses JS `\s` (also no-break space, BOM, ...). Now SxText.SPACE.

## NOT fixed / needs you
- res/font is EMPTY: Type.kt uses R.font.noto_serif_bengali / noto_sans_bengali / noto_naskh_arabic -> build fails until the 3 TTF files are added.
- The zip has only app/ (no settings.gradle.kts, root build.gradle.kts, gradle.properties).
- Routes still TODO: bookmarks, profile (bottom bar), qibla, mosque, dua, ...
- Kotlin was NOT compiled or run here (no Kotlin compiler / Android SDK in this session).

## Files merged (no more part files)
- ui/screens/QuranScreen.kt = the WHOLE Quran page in one file: Part 1 UI (list page + reader page), Part 2 logic (search + smart search + index + fuzzy + words + topics + reader state + QuranViewModel). Was QuranScreen.kt + logic/QuranPage.kt
- ui/screens/AudioScreen.kt = the WHOLE Audio page in one file: Part 1 UI, Part 2 logic (QuranAudio engine + QuranAudioService + AudioViewModel + AudioDurations + AudioReciters). Was AudioScreen.kt + logic/AudioPage.kt
- Kept separate on purpose: generated data (SxData, SxSyn, QuranIndex), QuranData / TafsirData loaders, Bookmark / LastRead stores (shared with other pages)
- "Part 1 / 2A / 2B" and "Step 10x" wording removed from comments; dead interim branch in QuranList removed
