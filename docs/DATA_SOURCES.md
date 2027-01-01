# Where the Quran content comes from

`app/src/main/assets/quran.db` is built by `tools/build_quran_db.py`. Never edit it by hand. The script stops if any
verse's words don't line up between sources. The test `quranContentIsComplete` checks every page.

| Content | Source | Terms |
|---|---|---|
| Arabic text, pages and lines, font | King Fahd Glorious Quran Printing Complex, through npm `@quran.ws/text` 1.0.0 | The Complex allows free use in software, including commercial. Quran.ws's own work is CC BY 4.0, with credit waived inside apps. |
| English word meanings, transliteration | npm `@kmaslesa/holy-quran-word-by-word-full-data` 1.0.6 | The package says ISC. It doesn't say where the meanings first came from. |
| Base words and roots | Quranic Arabic Corpus 0.4 (Kais Dukes, corpus.quran.com), through Hugging Face `quranlab/quran`, config `morphology-ar` | GPL. Credit and a link are required. |
| English translation | Marmaduke Pickthall, 1930, through `quranlab/quran`, config `en-pickthall` | Listed there as public domain. |

## Before selling the app or any premium feature

- Ask the Quranic Arabic Corpus about commercial terms, or replace the roots and base words.
- Find out where the word meanings came from, or replace them.
- A modern translation (such as Saheeh International) needs its publisher's permission.

## Counts

114 surahs, 6,236 verses, 604 pages, 77,432 words, 4,862 base words. The 300 most frequent base words make up 73.4% of
all the words in the Quran; the first 1,000 make up 89.0%.
