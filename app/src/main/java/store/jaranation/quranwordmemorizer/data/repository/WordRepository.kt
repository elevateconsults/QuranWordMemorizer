package store.jaranation.quranwordmemorizer.data.repository

import store.jaranation.quranwordmemorizer.data.local.Word
import store.jaranation.quranwordmemorizer.data.local.WordDao
import store.jaranation.quranwordmemorizer.data.local.ProgressDao
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** Word bank changes. Words the user adds go straight into their practice, and edits follow them there. */
class WordRepository(private val wordDao: WordDao, private val progressDao: ProgressDao) {
    val allWords: Flow<List<Word>> = wordDao.getAllWords()
    
    fun getWordsBySource(source: String): Flow<List<Word>> =
        wordDao.getWordsBySource(source)

    suspend fun getWordsByIds(wordIds: Set<Int>): List<Word> =
        wordDao.getWordsByIdsSync(wordIds.toList())

    suspend fun insert(word: Word) {
        val id = wordDao.insertWord(word).toInt()
        progressDao.save(
            StudyRepository.bankCard(word.copy(id = id)).copy(introducedDay = LocalDate.now().toEpochDay())
        )
    }

    suspend fun update(word: Word) {
        wordDao.updateWord(word)
        val card = StudyRepository.bankCard(word)
        progressDao.updateContent(card.key, card.arabic, card.meaning, card.transliteration, card.root)
    }

    suspend fun delete(word: Word) {
        wordDao.deleteWord(word)
        progressDao.deleteCard(StudyRepository.bankKey(word.id))
    }
    
    suspend fun getWordById(id: Int): Word? {
        return wordDao.getWordById(id)
    }

    suspend fun getQuranicWordsCount(): Int = wordDao.getQuranicWordsCount()
    
    suspend fun getUserWordsCount(): Int = wordDao.getUserWordsCount()
    
    suspend fun getTotalWordsCount(): Int = wordDao.getTotalWordsCount()
} 