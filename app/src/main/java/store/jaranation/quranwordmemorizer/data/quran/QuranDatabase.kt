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
import kotlinx.coroutines.flow.map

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
    val itani: String,
    @ColumnInfo(name = "word_count") val wordCount: Int
)

/** A base word. Ids are ordered by how often the word occurs, so 1 is the most frequent. */
@Entity(tableName = "lemma", indices = [Index("root")])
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
    @ColumnInfo(name = "source_position") val sourcePosition: Int,
    /** The first place this same spelling of the same base word appears. */
    @ColumnInfo(name = "form_id") val formId: Int,
    /** True when the word looks like its base word, with at most "the" joined on. */
    val plain: Boolean,
    /** See [partList]. */
    val parts: String
) {
    /** The joined letters and the word inside, in reading order. Empty when nothing is joined. */
    val partList: List<WordPart>
        get() = if (parts.isEmpty()) emptyList() else parts.split("\n").map { line ->
            val (key, length, text, meaning) = line.split("\t")
            WordPart(key, length.toInt(), text, meaning)
        }

    val reference get() = "$surah:$ayah"
}

/** [key] is a [JoinedLetters] key, or empty for the word inside. [length] counts letters and marks in [QuranWord.text]. */
data class WordPart(val key: String, val length: Int, val text: String, val meaning: String) {
    val joined get() = key.isNotEmpty()
}

/** One kind of letter that joins to other words, for the lesson. */
@Entity(tableName = "joined")
data class JoinedLetters(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "letters_key") val key: String,
    /** "front", "end" or "doer". */
    val place: String,
    val arabic: String,
    val meaning: String,
    val note: String,
    /** Word ids, separated by commas. */
    val examples: String
) {
    val exampleIds get() = examples.split(",").map { it.toInt() }
}

/** Every spelling of a base word, simplified by [searchKey], with one place it appears. */
@Entity(tableName = "search_form", primaryKeys = ["search_key", "lemma_id"])
data class SearchForm(
    @ColumnInfo(name = "search_key") val searchKey: String,
    @ColumnInfo(name = "lemma_id") val lemmaId: Int,
    @ColumnInfo(name = "word_id") val wordId: Int,
    val count: Int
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

    /** The most frequent base words, which make up 75% of the Quran. */
    @Query("SELECT * FROM lemma WHERE id <= ${QuranDatabase.CORE_WORDS} ORDER BY id")
    suspend fun coreLemmas(): List<Lemma>

    @Query("SELECT * FROM word WHERE lemma_id = :lemmaId ORDER BY id LIMIT 1")
    suspend fun firstWord(lemmaId: Int): QuranWord

    @Query("SELECT * FROM word WHERE id = :id")
    suspend fun word(id: Int): QuranWord

    @Query("SELECT * FROM word WHERE surah = :surah AND ayah BETWEEN :from AND :to ORDER BY id")
    suspend fun wordsInRange(surah: Int, from: Int, to: Int): List<QuranWord>

    @Query("SELECT * FROM word WHERE id IN (:ids) ORDER BY id")
    suspend fun words(ids: List<Int>): List<QuranWord>

    @Query("SELECT * FROM ayah WHERE surah = :surah AND number = :number")
    suspend fun ayah(surah: Int, number: Int): Ayah

    /** The base word as plainly as it appears, in a short verse if there is one. */
    @Query(
        "SELECT w.* FROM word w JOIN ayah a ON a.surah = w.surah AND a.number = w.ayah WHERE w.lemma_id = :lemmaId " +
            "ORDER BY w.plain DESC, a.word_count BETWEEN 3 AND 12 DESC, a.word_count, w.id LIMIT 1"
    )
    suspend fun clearestWord(lemmaId: Int): QuranWord

    /** Other words from a root, those in short verses first. */
    @Query(
        "SELECT w.* FROM lemma l JOIN word w ON w.lemma_id = l.id JOIN ayah a ON a.surah = w.surah AND a.number = w.ayah " +
            "WHERE l.root = :root AND w.form_id != :formId ORDER BY a.word_count BETWEEN 3 AND 12 DESC, a.word_count, w.id LIMIT 80"
    )
    suspend fun wordsOfRoot(root: String, formId: Int): List<QuranWord>

    @Query(
        "SELECT w.* FROM word w JOIN ayah a ON a.surah = w.surah AND a.number = w.ayah " +
            "WHERE w.lemma_id = :lemmaId AND w.id != :wordId ORDER BY a.word_count BETWEEN 3 AND 12 DESC, a.word_count, w.id LIMIT 80"
    )
    suspend fun wordsOfLemma(lemmaId: Int, wordId: Int): List<QuranWord>

    @Query("SELECT * FROM joined ORDER BY id")
    suspend fun joinedLetters(): List<JoinedLetters>

    @Query("SELECT * FROM search_form WHERE search_key = :key ORDER BY count DESC LIMIT :limit")
    suspend fun formsFor(key: String, limit: Int): List<SearchForm>

    @Query(
        "SELECT '' AS search_key, lemma_id, MIN(id) AS word_id, COUNT(*) AS count FROM word " +
            "WHERE meaning LIKE '%' || :text || '%' GROUP BY lemma_id ORDER BY count DESC LIMIT :limit"
    )
    suspend fun formsMeaning(text: String, limit: Int): List<SearchForm>
}

@Database(entities = [Surah::class, Ayah::class, Lemma::class, QuranWord::class, SearchForm::class, JoinedLetters::class], version = 4, exportSchema = true)
abstract class QuranDatabase : RoomDatabase() {
    abstract fun dao(): QuranDao

    companion object {
        const val PAGES = 604
        const val WORDS = 77432
        const val CORE_WORDS = 333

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
