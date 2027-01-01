package store.jaranation.quranwordmemorizer.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import store.jaranation.quranwordmemorizer.util.JsonParser

/** Everything that belongs to the user. Never add a destructive fallback here: it would erase their words. */
@Database(
    entities = [Word::class, ReviewCard::class, ReadingDay::class, ReadPage::class, Bookmark::class],
    version = 3,
    exportSchema = true
)
abstract class WordDatabase : RoomDatabase() {
    abstract fun wordDao(): WordDao
    abstract fun progressDao(): ProgressDao

    /** Loads the starter words once. Callers wait for it, so the first quiz is never blank. */
    suspend fun ensureStarterWords(context: Context) {
        if (wordDao().getQuranicWordsCount() > 0) return
        val words = JsonParser(context.applicationContext).loadQuranicWords()
            .distinctBy { it.arabicWord.trim() to it.englishMeaning.trim().lowercase() }
        withTransaction {
            if (wordDao().getQuranicWordsCount() == 0) wordDao().insertAll(words)
        }
    }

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

        @Volatile private var instance: WordDatabase? = null

        fun getDatabase(context: Context): WordDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, WordDatabase::class.java, "word_database")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build().also { instance = it }
        }
    }
}
