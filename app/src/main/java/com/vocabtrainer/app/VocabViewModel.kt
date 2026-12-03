package com.vocabtrainer.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vocabtrainer.app.data.AppDatabase
import com.vocabtrainer.app.data.DailyStat
import com.vocabtrainer.app.data.Favorite
import com.vocabtrainer.app.data.ReviewRepository
import com.vocabtrainer.app.data.ReviewWord
import com.vocabtrainer.app.data.Word
import com.vocabtrainer.app.data.WordRepository
import com.vocabtrainer.app.data.WordUnit
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VocabViewModel(application: Application) : AndroidViewModel(application) {

    private val wordRepository = WordRepository(application)
    private val reviewRepository = ReviewRepository(AppDatabase.get(application).reviewDao())

    val units: List<WordUnit> = wordRepository.units

    private val wordsById: Map<String, Word> by lazy {
        units.asSequence().flatMap { it.words.asSequence() }.associateBy { it.id }
    }

    val totalWords: Int = units.sumOf { it.words.size }

    val reviewWords: StateFlow<List<ReviewWord>> = reviewRepository.all
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unitReviewCounts: StateFlow<Map<Int, Int>> = reviewRepository.countsByUnit
        .map { counts -> counts.associate { it.unitNo to it.count } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val unitMasteredCounts: StateFlow<Map<Int, Int>> = reviewRepository.masteredByUnit
        .map { counts -> counts.associate { it.unitNo to it.count } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val favorites: StateFlow<List<Favorite>> = reviewRepository.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dailyStats: StateFlow<List<DailyStat>> = reviewRepository.dailyStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun wordById(id: String): Word? = wordsById[id]

    fun searchWords(query: String): List<Word> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return units.asSequence()
            .flatMap { it.words.asSequence() }
            .filter { it.english.contains(q, ignoreCase = true) || it.meaning.contains(q) }
            .take(100)
            .toList()
    }

    suspend fun reviewPool(unitNo: Int?, includeUpcoming: Boolean): List<ReviewWord> =
        reviewRepository.reviewPool(unitNo, includeUpcoming)

    fun markStudyForgotten(word: Word) {
        viewModelScope.launch { reviewRepository.markStudyForgotten(word) }
    }

    fun markStudyRemembered(word: Word) {
        viewModelScope.launch { reviewRepository.markStudyRemembered(word) }
    }

    fun resolveShortTerm(wordId: String, remembered: Boolean) {
        viewModelScope.launch { reviewRepository.resolveShortTerm(wordId, remembered) }
    }

    fun markReviewForgotten(item: ReviewWord) {
        viewModelScope.launch { reviewRepository.markReviewForgotten(item) }
    }

    fun markReviewRemembered(item: ReviewWord) {
        viewModelScope.launch { reviewRepository.markReviewRemembered(item) }
    }

    fun resetToLearning(wordId: String) {
        viewModelScope.launch { reviewRepository.resetToLearning(wordId) }
    }

    fun toggleFavorite(wordId: String) {
        viewModelScope.launch { reviewRepository.toggleFavorite(wordId) }
    }

    fun remove(wordId: String) {
        viewModelScope.launch { reviewRepository.remove(wordId) }
    }

    fun logStudy() {
        viewModelScope.launch { reviewRepository.logStudy() }
    }

    fun logReview() {
        viewModelScope.launch { reviewRepository.logReview() }
    }
}
