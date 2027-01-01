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

## Next: version 2, listening and memorizing

- Memorization: choose verses; listen, read while looking, then read from memory, each a chosen number of times (5, 30,
  50 and so on). Then the next verse, then all verses so far together. Long verses can be split into parts.
- Recitation by several reciters with the verse highlighted, downloaded by chapter.
- Word audio; hear a word and give its meaning; record yourself and compare.

## Later: version 3, speaking and more words

- Say a word and have the app recognise it (about 19 MB, works offline). No tajweed marking.
- Grammar: you, they, we and so on; joined letters such as "and", "so" and "by" taught on their own.
- Word families by root. Import words from a file; online word packs.

## Working on the app

- `./gradlew testDebugUnitTest lintDebug assembleDebug`. Add `-Pscreenshots` to save pictures in `app/build/screenshots`.
- User data is in `word_database`. Add a migration for every change; never use destructive migration.
- Quran content is in `quran.db`. See `docs/DATA_SOURCES.md`.
- `keystore/debug.keystore` is a public key for test builds only, so updates install without losing progress. A Play
  Store release needs its own private key, which must never be committed.
