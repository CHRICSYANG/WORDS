package com.vocabtrainer.app.data

import java.util.Calendar

object MemoryCurve {
    val intervals = listOf(1, 2, 4, 7, 15, 30)
    const val MAX_STAGE = 5

    fun nextStage(stage: Int): Int = (stage + 1).coerceAtMost(MAX_STAGE)

    fun intervalDays(stage: Int): Int = intervals[stage.coerceIn(0, MAX_STAGE)]
}

object DateUtils {
    fun today(): Int = ymd(0)

    fun plusDays(days: Int): Int = ymd(days)

    private fun ymd(offsetDays: Int): Int {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, offsetDays)
        return calendar.get(Calendar.YEAR) * 10000 +
            (calendar.get(Calendar.MONTH) + 1) * 100 +
            calendar.get(Calendar.DAY_OF_MONTH)
    }

    fun format(date: Int): String {
        val year = date / 10000
        val month = date / 100 % 100
        val day = date % 100
        return "%04d-%02d-%02d".format(year, month, day)
    }
}

class ReviewRepository(private val dao: ReviewDao) {

    val all: kotlinx.coroutines.flow.Flow<List<ReviewWord>> = dao.observeAll()

    fun countsByUnit(): kotlinx.coroutines.flow.Flow<List<UnitCount>> = dao.observeCountsByUnit()

    suspend fun dueWords(): List<ReviewWord> = dao.dueWords(DateUtils.today())

    suspend fun markForgotten(word: Word) {
        val existing = dao.find(word.id)
        val today = DateUtils.today()
        dao.upsert(
            ReviewWord(
                wordId = word.id,
                unitNo = word.unitNo,
                english = word.english,
                meaning = word.meaning,
                stage = 0,
                dueDate = DateUtils.plusDays(1),
                lastReviewed = today,
                wrongCount = (existing?.wrongCount ?: 0) + 1,
                addedAt = existing?.addedAt ?: today
            )
        )
    }

    suspend fun markForgotten(item: ReviewWord) {
        dao.upsert(
            item.copy(
                stage = 0,
                dueDate = DateUtils.plusDays(1),
                lastReviewed = DateUtils.today(),
                wrongCount = item.wrongCount + 1
            )
        )
    }

    suspend fun markRemembered(item: ReviewWord) {
        val newStage = MemoryCurve.nextStage(item.stage)
        dao.upsert(
            item.copy(
                stage = newStage,
                dueDate = DateUtils.plusDays(MemoryCurve.intervalDays(newStage)),
                lastReviewed = DateUtils.today()
            )
        )
    }

    suspend fun remove(wordId: String) = dao.delete(wordId)
}
