package store.jaranation.quranwordmemorizer.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Everything that belongs to the user. Never add a destructive fallback here: it would erase their words. */
@Database(
    entities = [Word::class, ReviewCard::class, ReadingDay::class, ReadPage::class, Bookmark::class, Passage::class, StudyPlace::class],
    version = 4,
    exportSchema = true
)
abstract class WordDatabase : RoomDatabase() {
    abstract fun progressDao(): ProgressDao

    companion object {
        private val CREATE_PROGRESS = listOf(
            "CREATE TABLE IF NOT EXISTS `review_card` (`card_key` TEXT NOT NULL, `lemma_id` INTEGER, " +
                "`arabic` TEXT NOT NULL, `meaning` TEXT NOT NULL, `transliteration` TEXT NOT NULL, " +
                "`root` TEXT NOT NULL, `reference` TEXT NOT NULL, `stage` INTEGER NOT NULL, " +
                "`due_day` INTEGER NOT NULL, `reps` INTEGER NOT NULL, `lapses` INTEGER NOT NULL, " +
                "`introduced_day` INTEGER NOT NULL, `last_reviewed_at` INTEGER NOT NULL, PRIMARY KEY(`card_key`))",
            "CREATE TABLE IF NOT EXISTS `reading_day` (`day` INTEGER NOT NULL, `seconds` INTEGER NOT NULL, " +
                "`pages` INTEGER NOT NULL, `goal_met` INTEGER NOT NULL, PRIMARY KEY(`day`))",
            "CREATE TABLE IF NOT EXISTS `read_page` (`day` INTEGER NOT NULL, `page` INTEGER NOT NULL, " +
                "PRIMARY KEY(`day`, `page`))",
            "CREATE TABLE IF NOT EXISTS `bookmark` (`page` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, " +
                "PRIMARY KEY(`page`))"
        )

        // Versions 1 and 2 have the same tables.
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) = Unit
        }
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) = CREATE_PROGRESS.forEach(db::execSQL)
        }

        /** 1.4: words as they appear in verses, kept passages, and the place reached in each surah. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `review_card` ADD COLUMN `word_id` INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `passage` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `surah` INTEGER NOT NULL, " +
                        "`from_verse` INTEGER NOT NULL, `to_verse` INTEGER NOT NULL, `remind` INTEGER NOT NULL, " +
                        "`days` INTEGER NOT NULL, `minute` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE TABLE IF NOT EXISTS `study_place` (`surah` INTEGER NOT NULL, `word_id` INTEGER NOT NULL, PRIMARY KEY(`surah`))")
                addStarters(db)
            }
        }

        private fun addStarters(db: SupportSQLiteDatabase) = Passage.STARTERS.forEach {
            db.execSQL(
                "INSERT INTO passage (id, surah, from_verse, to_verse, remind, days, minute) VALUES (?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any>(it.id, it.surah, it.from, it.to, if (it.remind) 1 else 0, it.days, it.minute)
            )
        }

        private val FIRST_INSTALL = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) = addStarters(db)
        }

        @Volatile private var instance: WordDatabase? = null

        fun getDatabase(context: Context): WordDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, WordDatabase::class.java, "word_database")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .addCallback(FIRST_INSTALL)
                .build().also { instance = it }
        }
    }
}
