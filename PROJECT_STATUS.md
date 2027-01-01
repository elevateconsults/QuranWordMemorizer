# Quran and Memorizer

An offline Android app for reading the Quran every day and understanding its words. New words stick by coming back often.

**The goal of the whole app:** hear the Quran recited and understand the meaning as it is being recited.

## Version 1.4 (this version)

- **Every word is learned as it is written.** Core words appear plain, or with only "al-" added, in about half of their
  58,103 places; elsewhere something is joined on or the word changes shape (about 13 spellings each). Knowing a base word
  therefore counts for its plain form only. Each joined form has its own card and mark: New, Not sure or Know.
- **Nothing is tested before it has been met**, in the app or in notifications. A new word is shown with its parts (وَوَجَدَكَ is
  and + he found + you), its meaning, its verse, and other verses with the same root letters.
- **Sort words**: mark each word of some verses. The app guesses first; a familiar base word in a new shape is "Not sure".
- **Study**: meet the new words, recall them, then short phrases, then the whole verse. Missed steps return.
- **Familiar words never run out.** Only brand-new words are limited (5 a day by default). Every word already met stays in practice,
  quizzes and reminders, however many there are: words still being learned fill up to half of the questions, and the rest take
  turns (`Rotation.kt`). After the day's words, "Practise my words" and "Keep practising" go on as long as wanted.
- **Recall first.** Multiple choice has "I don't know", which counts as missed.
- **Joined letters**: 24 in three groups, three at a time, with examples from the Quran.
- **Quick check** of the core 333, eight on a page. It can be left and carried on.
- **Today**: the next verses of the chapter in colour (green Know, gold Not sure, coral New); the surah opens from there and
  any word can be changed. **My surahs** opens Al-Kahf, Al-Mulk, Al-Baqarah 285 to 286 or any passage to read or study.
- **Surah reminders** with their own days and time. They use an inexact alarm that works while the phone sleeps, and follow the
  pause switch.

Kept from 1.3:

- **Read**: all 604 pages; Arabic, both, or English only (Rowwad with footnotes, or Itani). Bookmarks, text size.
- **Reading goals**: minutes a day with gentle steps up, pages a day, or the whole Quran in a set number of days.
- **Core 333**: the base words that make up 75% of the Quran. New words come from here or from the chapter goal.
- **Find a word**: type or paste Arabic or English, or send text from another app.
- **Practice**: missed words return until known, then come back after 1, 3, 7, 14, 30, 60, 120 and 240 days. Quick quiz of 10.
- **Verse practice**: 1 to 3 verses of the chapter, word by word, in the app or a notification.
- **Reminders**: word questions every 5 minutes or more, which wait until answered (up to 12), and verses on their own
  timer. A notification that stays in the panel pauses everything and turns it back on.
- **Progress**: share of the Quran's words you know, reading week, streak, pages read, hardest words.

A root links words by letters, not always by meaning: نَهَار (daytime) and تَنْهَرْ (repel) share ن ه ر. Never claim that the meanings are
related.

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
