# Where the Quran content comes from

`app/src/main/assets/quran.db` is built by `tools/build_quran_db.py`. Never edit it by hand. The script stops if any
verse's words don't line up between sources. The test `quranContentIsComplete` checks every page.

| Content | Source | Terms |
|---|---|---|
| Arabic text, pages and lines, font | King Fahd Glorious Quran Printing Complex, through npm `@quran.ws/text` 1.0.0 | The Complex allows free use in software, including commercial. Quran.ws's own work is CC BY 4.0, with credit waived inside apps. |
| English word meanings, transliteration | npm `@kmaslesa/holy-quran-word-by-word-full-data` 1.0.6 | The package says ISC. It doesn't say where the meanings first came from. |
| Base words and roots | Quranic Arabic Corpus 0.4 (Kais Dukes, corpus.quran.com), through Hugging Face `quranlab/quran`, config `morphology-ar` | GPL. Credit and a link are required. |
| Translation: Rowwad (default), with footnotes | Rowwad Translation Center, https://quranenc.com, `english_rwwad` v1.0.22 (csv) | Free to republish. Don't change or remove anything, including footnotes; credit QuranEnc.com; show the version number; report mistakes to them; keep it up to date; no inappropriate ads. |
| Translation: Itani | Talal Itani, https://clearquran.com/download/, Allah edition (txt), updated 9 October 2026 | CC BY-ND 4.0, plus permission to reformat. Commercial use allowed. Don't change any words; credit "Translation by Talal Itani, ClearQuran.com". |
| Short meanings of the 333 core base words | `tools/core_words.tsv`, written for this app with AI help from the word-by-word meanings. Not yet checked by a scholar. | Our own |
| English surah names | `quranlab/quran`, config `en-pickthall` | Only the names are used. |

## Before selling the app or any premium feature

- Ask the Quranic Arabic Corpus about commercial terms, or replace the roots and base words.
- Find out where the word meanings came from, or replace them.

## Translations

- Before each release, check https://quranenc.com/check/english_rwwad/v1.0.22-csv.1 for a newer Rowwad version. When
  updating, change the version here and in `SettingsScreen.kt`, and raise the `quran.db` version (see below).
- Dr. Mustafa Khattab's "The Clear Quran" is a different work from ClearQuran. Its publisher forbids copying any verse
  without written consent: https://theclearquran.org/copyright. Don't add it without that.

## Changing quran.db

Raise `user_version` in the script and `version` in `QuranDatabase.kt` together. Phones then replace their old copy;
the user's own progress is in a different database and isn't touched.

## Counts

114 surahs, 6,236 verses, 604 pages, 77,432 words, 4,862 base words. The 333 most frequent base words make up 75% of
all the words in the Quran; the first 1,000 make up 89.0%.

## Search

`search_form` holds every spelling of every base word, simplified by `search_key` in the script. `SearchKey.kt` must do
exactly the same; the test `everyWordOfTheQuranCanBeFoundByPastingIt` checks all of them.

## Interface font

Inter 4, SIL Open Font License, see `docs/licenses/Inter-OFL.txt`.
