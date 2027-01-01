# Quran and Memorizer

An offline Android app for reading the Quran every day and understanding its words. New words stick by coming back often.

## Version 1.3 (this version)

- **Read**: all 604 pages; Arabic, both, or English only. English by Rowwad (with footnotes) or Itani. Tap a word for
  its meaning, base word and root, to save it, or to practise its verse. Bookmarks, text size, continue where you stopped.
- **Reading goals**: minutes a day with gentle steps up, pages a day, or finish the Quran in a set number of days.
- **Core 333**: the base words that make up 75% of the Quran, most frequent first. New words come from here or from the
  chapter goal. There is no outside word list.
- **Find a word**: type or paste Arabic (a word or a whole verse) or English. Text can also be sent from other apps by
  selecting it and choosing "Find Quran word", or by sharing it.
- **Practice**: recall without options, in both directions; missed words return until known, then come back after 1, 3,
  7, 14, 30, 60, 120 and 240 days. A quick quiz of 10 in both directions.
- **Verse practice**: 1 to 3 verses of the chapter goal, word by word with multiple choice, in the app or a notification.
- **Reminders**: word questions every 5 minutes or more, which wait until answered (up to 12), and verses on their own
  timer. A notification that stays in the panel pauses everything and turns it back on.
- **Progress**: share of the Quran's words you know, reading week, streak, pages read, hardest words.

## Version 1.4 (agreed on 1 January 2027, not started)

**The problem it solves.** Knowing the core words alone doesn't make recitation understandable. Core words appear in their
plain form, or with only "al-" added, in about half of their 58,103 places. Otherwise something is joined on or the word
changes shape: about 13 spellings each on average (وَجَدَ has 32, قالَ has 58). In Ad-Duha 25 of 40 words are core and 14 base
words are not. Guessing in multiple choice teaches nothing: every word must be introduced before it is tested.

**The goal of the whole app:** hear the Quran recited and understand the meaning as it is being recited.

1. **Sort a passage.** Open the surah (choose the verses first in a long one) and mark each word Know, Not sure or New.
   New words come often, known ones rarely. Whole-verse practice still includes all of them.
2. **Meet each new word before any test.** Show its parts, its meaning, its verse, and other verses with the same root.
   Example: وَوَجَدَكَ is وَ (and) + وَجَدَ (he found) + كَ (you).
3. **Recall first.** No options at first. Multiple choice, in the app and in notifications, gets "I don't know", which counts
   as missed. Unmet words must not be tested, in notifications either.
4. **Join.** Short phrases, then the whole verse, mixing known and new words.
5. **Joined letters lesson.** "and", "so", "by", "for", "you", "him", "them" and so on, with real examples from the Quran.
6. **Quick check of the core 333.** Clear the words already known in a few minutes, so practice goes to the rest.
7. **My surahs on Today.** Al-Kahf, Al-Mulk and the last verses of Al-Baqarah (285 to 286; the user said "2 or 3") to begin
   with, and any other passage. Each opens with one tap to read or study. Listening is added in 1.5.
8. **Reading reminders.** Al-Kahf on Friday, Al-Mulk at night, and any passage with its own days and time. They follow the
   pause switch.
9. **The chapter card on Today opens the surah**, with words coloured by how well they are known, where they can be changed.

Notes for building it:
- The word parts are in the morphology file the build script already downloads, one row per part (`word_index`, `segment_index`,
  `form`, `seg_type`, `features`). `quran.db` doesn't hold them yet. Some base-word meanings outside the core 333 are taken from
  one verse and read badly alone ("they are given", "and the orphans"); improve those shown in the lesson.
- A root links words by letters, not always by meaning: نَهَار (daytime) and تَنْهَرْ (repel) share ن ه ر. Show real verses and don't
  claim the meanings are related.
- Keep the 1.3 design: large Arabic, clear buttons, green theme, light and dark.

## Version 1.5: listening

- Mahmoud Khalil Al-Husary is the chosen reciter; his slow teaching recording (Muallim) may suit learners best.
- Each meaning lights up as its word is recited. Meanings of known words then fade, until the verse is followed by ear alone.
- Listening tests: hear a word or phrase and give its meaning. Listen added to My surahs.
- Word timing: Hugging Face `quranlab/quran-audio`, configs `husary`, `husary-muallim`, `husary-mujawwad` (timing CC BY 4.0; it links
  to the recordings at everyayah.com and hosts none). `zaibihassan/Quranic-Recitation-Data` also lists all three. Before building,
  check the timing, that the phone can download the sound, and the rights to the recordings. everyayah.com may need to be
  allowed in the cloud environment's network settings.

## Ideas offered, not agreed yet

- Same word, new verse: test a word in a verse not studied yet.
- An understanding score for each surah, for reading and for listening.
- Prayer set: the short surahs heard in prayer every day.

## Version 2: memorizing

- Memorization: choose verses; listen, read while looking, then read from memory, each a chosen number of times (5, 30,
  50 and so on). Then the next verse, then all verses so far together. Long verses can be split into parts.
- More reciters, downloaded by chapter.
- Record yourself and compare.

## Later: version 3, speaking and more words

- Say a word and have the app recognise it (about 19 MB, works offline). No tajweed marking.
- Grammar beyond the joined letters.
- Word families by root. Import words from a file; online word packs.

## Working on the app

- `./gradlew testDebugUnitTest lintDebug assembleDebug`. Add `-Pscreenshots` to save pictures in `app/build/screenshots`.
- On a new cloud machine: `tools/cloud/setup.sh` (about 25 seconds), then `tools/cloud/test.sh` and `tools/cloud/package.sh`, which
  can run at the same time. They were tested from an empty folder. The APK is `~/.quran-build/copy/app/build/outputs/apk/debug/app-debug.apk`.
  `tools/cloud/sheet.py` puts screenshots side by side. `tools/cloud/build_db.sh` downloads the sources and rebuilds `quran.db`.
  There is no emulator: tests draw the real screens with Robolectric.
- Never `return` early out of a Column, Row or Box in Compose; it crashes. Use `if` or a separate composable.
- Walk-through tests must move the clock on while waiting (`until` and `waitFor` in `AppTest.kt`).
- Raise `versionCode` for each APK, so it installs over the last one and keeps progress.
- User data is in `word_database`. Add a migration for every change; never use destructive migration.
- Quran content is in `quran.db`. See `docs/DATA_SOURCES.md`.
- `keystore/debug.keystore` is a public key for test builds only, so updates install without losing progress. A Play
  Store release needs its own private key, which must never be committed.
