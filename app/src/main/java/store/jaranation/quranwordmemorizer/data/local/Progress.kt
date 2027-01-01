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
    /** "lemma:<id>" for Quran base words, "bank:<id>" for word bank entries. */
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
    @ColumnInfo(name = "last_reviewed_at") val lastReviewedAt: Long = 0
)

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

    @Query("SELECT lemma_id FROM review_card WHERE lemma_id IS NOT NULL")
    suspend fun lemmaIdsWithCards(): List<Int>

    /** Cards worth a quick extra look, weakest first. */
    @Query("SELECT * FROM review_card WHERE reps > 0 ORDER BY stage, lapses DESC, last_reviewed_at LIMIT :limit")
    suspend fun weakest(limit: Int): List<ReviewCard>

    @Upsert suspend fun save(card: ReviewCard)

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
