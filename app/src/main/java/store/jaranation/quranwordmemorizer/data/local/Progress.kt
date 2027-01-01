package store.jaranation.quranwordmemorizer.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** One thing being learned. Days are epoch days in the phone's time zone. */
@Entity(tableName = "review_card")
data class ReviewCard(
    /**
     * "lemma:<id>" for a base word, "form:<word id>" for a word as it is written in a verse, with letters joined or its
     * shape changed, "part:<key>" for joined letters, and "bank:<id>" for entries from old versions.
     */
    @PrimaryKey @ColumnInfo(name = "card_key") val key: String,
    @ColumnInfo(name = "lemma_id") val lemmaId: Int?,
    val arabic: String,
    val meaning: String,
    val transliteration: String,
    val root: String,
    val reference: String,
    val stage: Int = 0,
    @ColumnInfo(name = "due_day") val dueDay: Long = 0,
    val reps: Int = 0,
    val lapses: Int = 0,
    @ColumnInfo(name = "introduced_day") val introducedDay: Long = 0,
    @ColumnInfo(name = "last_reviewed_at") val lastReviewedAt: Long = 0,
    /** Where the word was met, for "form:" cards. */
    @ColumnInfo(name = "word_id") val wordId: Int? = null
) {
    /** Shown with its meaning at least once. Only met words may be tested. */
    val met get() = reps > 0
}

/** A surah or some verses kept on Today, with an optional reminder to read them. */
@Entity(tableName = "passage")
data class Passage(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val surah: Int,
    @ColumnInfo(name = "from_verse") val from: Int,
    @ColumnInfo(name = "to_verse") val to: Int,
    val remind: Boolean,
    /** One bit for each day, Monday first. */
    val days: Int,
    /** Minutes after midnight. */
    val minute: Int
) {
    companion object {
        const val EVERY_DAY = 127
        const val FRIDAY = 1 shl 4

        /** What a new install starts with. */
        val STARTERS = listOf(
            Passage(1, 18, 1, 110, true, FRIDAY, 10 * 60),
            Passage(2, 67, 1, 30, true, EVERY_DAY, 21 * 60),
            Passage(3, 2, 285, 286, false, EVERY_DAY, 21 * 60)
        )
    }
}

/** Where studying a surah goes on: the first word of the next part. */
@Entity(tableName = "study_place")
data class StudyPlace(@PrimaryKey val surah: Int, @ColumnInfo(name = "word_id") val wordId: Int)

@Entity(tableName = "reading_day")
data class ReadingDay(
    @PrimaryKey val day: Long,
    val seconds: Int = 0,
    val pages: Int = 0,
    @ColumnInfo(name = "goal_met") val goalMet: Boolean = false
)

@Entity(tableName = "read_page", primaryKeys = ["day", "page"])
data class ReadPage(val day: Long, val page: Int)

@Entity(tableName = "bookmark")
data class Bookmark(@PrimaryKey val page: Int, @ColumnInfo(name = "created_at") val createdAt: Long)

@Dao
interface ProgressDao {
    @Query("SELECT * FROM review_card")
    fun cards(): Flow<List<ReviewCard>>

    @Query("SELECT * FROM review_card WHERE reps > 0 AND due_day <= :today ORDER BY stage, due_day, lapses DESC")
    suspend fun dueCards(today: Long): List<ReviewCard>

    @Query("SELECT * FROM review_card WHERE reps = 0 ORDER BY introduced_day, rowid")
    suspend fun waitingCards(): List<ReviewCard>

    @Query("SELECT COUNT(*) FROM review_card WHERE reps > 0 AND introduced_day = :today")
    suspend fun introducedOn(today: Long): Int

    @Query("SELECT * FROM review_card WHERE card_key = :key")
    suspend fun card(key: String): ReviewCard?

    @Query("SELECT * FROM review_card")
    suspend fun allCards(): List<ReviewCard>

    @Query("SELECT * FROM passage ORDER BY id")
    fun passages(): Flow<List<Passage>>

    @Query("SELECT * FROM passage WHERE id = :id")
    suspend fun passage(id: Int): Passage?

    @Upsert suspend fun save(passage: Passage)

    @Query("DELETE FROM passage WHERE id = :id")
    suspend fun deletePassage(id: Int)

    @Query("SELECT word_id FROM study_place WHERE surah = :surah")
    suspend fun studyPlace(surah: Int): Int?

    @Upsert suspend fun save(place: StudyPlace)

    /** Every word already met, the one seen longest ago first. */
    @Query("SELECT * FROM review_card WHERE reps > 0 ORDER BY last_reviewed_at, rowid")
    suspend fun metCards(): List<ReviewCard>

    @Upsert suspend fun save(card: ReviewCard)

    @Upsert suspend fun saveAll(cards: List<ReviewCard>)

    @Query("DELETE FROM review_card WHERE card_key = :key")
    suspend fun deleteCard(key: String)

    @Query(
        "UPDATE review_card SET arabic = :arabic, meaning = :meaning, transliteration = :transliteration, " +
            "root = :root WHERE card_key = :key"
    )
    suspend fun updateContent(key: String, arabic: String, meaning: String, transliteration: String, root: String)

    @Query("SELECT * FROM reading_day WHERE day = :day")
    suspend fun readingDay(day: Long): ReadingDay?

    @Query("SELECT * FROM reading_day ORDER BY day DESC")
    fun readingDays(): Flow<List<ReadingDay>>

    @Upsert suspend fun save(day: ReadingDay)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addPage(page: ReadPage): Long

    @Query("SELECT COUNT(*) FROM read_page WHERE day = :day")
    suspend fun pagesOn(day: Long): Int

    @Query("SELECT COUNT(DISTINCT page) FROM read_page WHERE day >= :from AND day < :before")
    suspend fun distinctPages(from: Long, before: Long): Int

    /** Pages read today that had not already been read in this khatmah. */
    @Query(
        "SELECT COUNT(*) FROM read_page WHERE day = :today AND page NOT IN " +
            "(SELECT page FROM read_page WHERE day >= :from AND day < :today)"
    )
    suspend fun newPagesToday(from: Long, today: Long): Int

    @Query("SELECT * FROM bookmark ORDER BY created_at DESC")
    fun bookmarks(): Flow<List<Bookmark>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addBookmark(bookmark: Bookmark)

    @Query("DELETE FROM bookmark WHERE page = :page")
    suspend fun removeBookmark(page: Int)
}
