package com.vocabtrainer.app.data

import java.util.Calendar
import kotlin.math.floor

object MemoryCurve {
    val intervals = listOf(1, 2, 4, 7, 15, 30)
    const val MAX_STAGE = 5
    const val DAILY_NEW_GOAL = 20

    fun nextStage(stage: Int): Int = (stage + 1).coerceAtMost(MAX_STAGE)

    fun intervalDays(stage: Int, wrongCount: Int): Int {
        val base = intervals[stage.coerceIn(0, MAX_STAGE)]
        val factor = when {
            wrongCount >= 6 -> 0.25f
            wrongCount >= 3 -> 0.5f
            wrongCount >= 1 -> 0.75f
            else -> 1f
        }
        return maxOf(1, floor(base * factor).toInt())
    }

    fun difficultyLabel(wrongCount: Int): String = when {
        wrongCount >= 6 -> "高频错词"
        wrongCount >= 3 -> "较难"
        wrongCount >= 1 -> "需巩固"
        else -> "正常"
    }
}

object DateUtils {
    fun today(): Int {
        val calendar = Calendar.getInstance()
        return calendar.get(Calendar.YEAR) * 10000 +
            (calendar.get(Calendar.MONTH) + 1) * 100 +
            calendar.get(Calendar.DAY_OF_MONTH)
    }

    fun plusDays(days: Int): Int = plusDays(today(), days)

    fun plusDays(date: Int, days: Int): Int {
        val calendar = Calendar.getInstance()
        calendar.set(date / 10000, date / 100 % 100 - 1, date % 100, 0, 0, 0)
        calendar.add(Calendar.DAY_OF_YEAR, days)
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

    fun formatShort(date: Int): String = "${date / 100 % 100}/${date % 100}"
}

val ReviewWord.accuracyPercent: Int
    get() = if (reviewCount == 0) 0 else (correctCount * 100 / reviewCount).coerceIn(0, 100)

val ReviewWord.hasStats: Boolean
    get() = reviewCount > 0 || wrongCount > 0

class ReviewRepository(private val dao: ReviewDao) {

    val all: kotlinx.coroutines.flow.Flow<List<ReviewWord>> = dao.observeAll()

    val countsByUnit: kotlinx.coroutines.flow.Flow<List<UnitCount>> = dao.observeCountsByUnit()

    val masteredByUnit: kotlinx.coroutines.flow.Flow<List<UnitCount>> = dao.observeMasteredByUnit()

    val favorites: kotlinx.coroutines.flow.Flow<List<Favorite>> = dao.observeFavorites()

    val dailyStats: kotlinx.coroutines.flow.Flow<List<DailyStat>> = dao.observeStats()

    suspend fun dueWords(): List<ReviewWord> = dao.dueWords(DateUtils.today())

    suspend fun reviewPool(unitNo: Int?, includeUpcoming: Boolean): List<ReviewWord> {
        val rows = if (unitNo == null) dao.reviewPool() else dao.reviewPoolByUnit(unitNo)
        return if (includeUpcoming) rows else rows.filter { it.dueDate <= DateUtils.today() }
    }

    suspend fun markStudyForgotten(word: Word) {
        val today = DateUtils.today()
        val existing = dao.find(word.id)
        val base = existing ?: ReviewWord(
            wordId = word.id,
            unitNo = word.unitNo,
            english = word.english,
            meaning = word.meaning,
            stage = 0,
            dueDate = today,
            lastReviewed = today,
            wrongCount = 0,
            addedAt = today
        )
        dao.upsert(
            base.copy(
                unitNo = word.unitNo,
                english = word.english,
                meaning = word.meaning,
                stage = 0,
                dueDate = today,
                lastReviewed = today,
                wrongCount = base.wrongCount + 1,
                mastered = false,
                shortTermPending = true
            )
        )
    }

    suspend fun markStudyRemembered(word: Word) {
        val item = dao.find(word.id) ?: return
        if (item.shortTermPending) {
            resolveShortTerm(item.wordId, remembered = true)
        }
    }

    suspend fun resolveShortTerm(wordId: String, remembered: Boolean) {
        val item = dao.find(wordId) ?: return
        val today = DateUtils.today()
        dao.upsert(
            item.copy(
                stage = 0,
                shortTermPending = false,
                dueDate = DateUtils.plusDays(1),
                lastReviewed = today,
                wrongCount = item.wrongCount + if (remembered) 0 else 1,
                correctCount = item.correctCount + if (remembered) 1 else 0,
                reviewCount = item.reviewCount + 1,
                mastered = false
            )
        )
    }

    suspend fun markReviewForgotten(item: ReviewWord) {
        val today = DateUtils.today()
        dao.upsert(
            item.copy(
                stage = 0,
                dueDate = today,
                shortTermPending = true,
                lastReviewed = today,
                wrongCount = item.wrongCount + 1,
                reviewCount = item.reviewCount + 1
            )
        )
    }

    suspend fun markReviewRemembered(item: ReviewWord) {
        val today = DateUtils.today()
        val base = item.copy(
            lastReviewed = today,
            correctCount = item.correctCount + 1,
            reviewCount = item.reviewCount + 1,
            shortTermPending = false
        )
        val updated = when {
            item.shortTermPending -> base.copy(
                stage = 0,
                dueDate = DateUtils.plusDays(1)
            )

            item.stage >= MemoryCurve.MAX_STAGE -> base.copy(
                mastered = true,
                dueDate = 0
            )

            else -> {
                val next = item.stage + 1
                base.copy(
                    stage = next,
                    dueDate = DateUtils.plusDays(MemoryCurve.intervalDays(next, item.wrongCount))
                )
            }
        }
        dao.upsert(updated)
    }

    suspend fun resetToLearning(wordId: String) {
        val item = dao.find(wordId) ?: return
        dao.upsert(
            item.copy(
                stage = 0,
                mastered = false,
                shortTermPending = false,
                dueDate = DateUtils.plusDays(1),
                lastReviewed = DateUtils.today()
            )
        )
    }

    suspend fun remove(wordId: String) = dao.delete(wordId)

    suspend fun toggleFavorite(wordId: String) {
        if (dao.findFavorite(wordId) != null) {
            dao.deleteFavorite(wordId)
        } else {
            dao.upsertFavorite(Favorite(wordId, DateUtils.today()))
        }
    }

    suspend fun logStudy() = bumpToday(learned = 1, reviewed = 0)

    suspend fun logReview() = bumpToday(learned = 0, reviewed = 1)

    private suspend fun bumpToday(learned: Int, reviewed: Int) {
        val today = DateUtils.today()
        dao.insertStatIfAbsent(DailyStat(today, 0, 0))
        dao.addStat(today, learned, reviewed)
    }
}
