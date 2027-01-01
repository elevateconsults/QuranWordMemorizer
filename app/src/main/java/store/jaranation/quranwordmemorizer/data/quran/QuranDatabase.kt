package store.jaranation.quranwordmemorizer.data.quran

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(tableName = "surah")
data class Surah(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "name_ar") val nameArabic: String,
    @ColumnInfo(name = "name_en") val name: String,
    val meaning: String,
    val revelation: String,
    @ColumnInfo(name = "ayah_count") val ayahCount: Int,
    @ColumnInfo(name = "start_page") val startPage: Int,
    @ColumnInfo(name = "has_basmalah") val hasBasmalah: Boolean
)

@Entity(tableName = "ayah", indices = [Index("surah", "number"), Index("page")])
data class Ayah(
    @PrimaryKey val id: Int,
    val surah: Int,
    val number: Int,
    val page: Int,
    val juz: Int,
    val rowwad: String,
    /** The publisher's footnotes, one per line, each starting with its number: "[1] ...". Often empty. */
    @ColumnInfo(name = "rowwad_notes") val rowwadNotes: String,
    val itani: String
)

/** A base word. Ids are ordered by how often the word occurs, so 1 is the most frequent. */
@Entity(tableName = "lemma")
data class Lemma(
    @PrimaryKey val id: Int,
    val text: String,
    val root: String,
    val meaning: String,
    val frequency: Int
)

@Entity(tableName = "word", indices = [Index("surah", "ayah"), Index("page"), Index("lemma_id")])
data class QuranWord(
    @PrimaryKey val id: Int,
    val surah: Int,
    val ayah: Int,
    val position: Int,
    val text: String,
    @ColumnInfo(name = "before_mark") val beforeMark: String,
    @ColumnInfo(name = "after_mark") val afterMark: String,
    val meaning: String,
    val transliteration: String,
    @ColumnInfo(name = "lemma_id") val lemmaId: Int,
    val page: Int,
    val line: Int,
    /** Word number used by the word-by-word audio sets. */
    @ColumnInfo(name = "source_position") val sourcePosition: Int
)

data class LemmaCount(@ColumnInfo(name = "lemma_id") val lemmaId: Int, val count: Int)

@Dao
interface QuranDao {
    @Query("SELECT * FROM surah ORDER BY id")
    suspend fun surahs(): List<Surah>

    @Query("SELECT * FROM surah WHERE id = :id")
    suspend fun surah(id: Int): Surah

    @Query("SELECT * FROM word WHERE page = :page ORDER BY id")
    suspend fun wordsOnPage(page: Int): List<QuranWord>

    /** No verse crosses a page in this mushaf. */
    @Query("SELECT * FROM ayah WHERE page = :page ORDER BY id")
    suspend fun ayahsOnPage(page: Int): List<Ayah>

    @Query("SELECT MIN(page) FROM ayah WHERE juz = :juz")
    suspend fun juzStartPage(juz: Int): Int

    @Query("SELECT page FROM ayah WHERE surah = :surah AND number = :ayah")
    suspend fun pageOf(surah: Int, ayah: Int): Int

    @Query("SELECT * FROM lemma WHERE id = :id")
    suspend fun lemma(id: Int): Lemma

    /** The first appearance of every base word in the range, in reading order. */
    @Query(
        "SELECT * FROM word WHERE id IN (SELECT MIN(id) FROM word WHERE surah = :surah " +
            "AND ayah BETWEEN :from AND :to GROUP BY lemma_id) ORDER BY id"
    )
    suspend fun firstWordsInRange(surah: Int, from: Int, to: Int): List<QuranWord>

    @Query(
        "SELECT lemma_id, COUNT(*) AS count FROM word WHERE surah = :surah " +
            "AND ayah BETWEEN :from AND :to GROUP BY lemma_id"
    )
    suspend fun lemmaCounts(surah: Int, from: Int, to: Int): List<LemmaCount>

    @Query("SELECT COALESCE(SUM(frequency), 0) FROM lemma WHERE id IN (:ids)")
    suspend fun occurrences(ids: List<Int>): Int

    /** Plausible wrong answers, drawn from common words. */
    @Query("SELECT * FROM lemma WHERE id <= 800 ORDER BY RANDOM() LIMIT :limit")
    suspend fun randomCommonLemmas(limit: Int): List<Lemma>
}

@Database(entities = [Surah::class, Ayah::class, Lemma::class, QuranWord::class], version = 2, exportSchema = true)
abstract class QuranDatabase : RoomDatabase() {
    abstract fun dao(): QuranDao

    companion object {
        const val PAGES = 604
        const val WORDS = 77432

        @Volatile private var instance: QuranDatabase? = null

        fun get(context: Context): QuranDatabase = instance ?: synchronized(this) {
            instance ?: build(context).also { instance = it }
        }

        internal fun build(context: Context): QuranDatabase =
            Room.databaseBuilder(context.applicationContext, QuranDatabase::class.java, "quran.db")
                .createFromAsset("quran.db")
                // Read-only content with no user data: an updated copy simply replaces the old one.
                .fallbackToDestructiveMigration()
                .build()
    }
}
