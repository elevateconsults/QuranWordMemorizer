# Quran and Memorizer

An offline Android app for reading the Quran every day and understanding its words. New words stick by coming back often.

## Version 1.2 (this version)

- **Read**: all 604 pages; Arabic, Arabic with translation, or translation only. English by
  Rowwad (with footnotes) or Itani. Tap a word for its meaning, base word
  and root. Bookmarks, text size, continue where you stopped.
- **Reading goals**: minutes a day with gentle steps up, pages a day, or finish the Quran in a set number of days.
- **Learn**: recall practice with no options; missed words return until known, then come back after 1, 3, 7, 14, 30, 60,
  120 and 240 days. A chapter or verse range as a goal, with a daily limit on new words.
- **Reminders**: quiz notifications during chosen hours, from practice words, starter words, your own words or chosen words.
- **Progress**: share of the Quran's words you know, reading week, streak, pages read, hardest words.

## Next: version 2, listening and memorizing

- Memorization: choose verses; listen, read while looking, then read from memory, each a chosen number of times (5, 30,
  50 and so on). Then the next verse, then all verses so far together. Long verses can be split into parts.
- Recitation by several reciters with the verse highlighted, downloaded by chapter.
- Verse mode: each word highlighted in turn with multiple choice, hiding more as you improve.
- Word audio; hear a word and give its meaning; record yourself and compare.

## Later: version 3, speaking and more words

- Say a word and have the app recognise it (about 19 MB, works offline). No tajweed marking.
- Word families by root. Import words from a file; online word packs.

## Working on the app

- `./gradlew testDebugUnitTest lintDebug assembleDebug`. Add `-Pscreenshots` to save pictures in `app/build/screenshots`.
- User data is in `word_database`. Add a migration for every change; never use destructive migration.
- Quran content is in `quran.db`. See `docs/DATA_SOURCES.md`.
- `keystore/debug.keystore` is a public key for test builds only, so updates install without losing progress. A Play
  Store release needs its own private key, which must never be committed.
