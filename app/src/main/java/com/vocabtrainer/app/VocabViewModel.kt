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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VocabViewModel(application: Application) : AndroidViewModel(application) {

    private val wordRepository = WordRepository(application)
    private val reviewRepository = ReviewRepository(AppDatabase.get(application).reviewDao())

    private val _units = MutableStateFlow<List<WordUnit>>(emptyList())
    val units: StateFlow<List<WordUnit>> = _units.asStateFlow()

    private val _wordsLoading = MutableStateFlow(true)
    val wordsLoading: StateFlow<Boolean> = _wordsLoading.asStateFlow()

    @Volatile
    private var wordsById: Map<String, Word> = emptyMap()

    val totalWords: Int
        get() = _units.value.sumOf { it.words.size }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = runCatching { wordRepository.loadUnits() }.getOrDefault(emptyList())
            wordsById = loaded.asSequence()
                .flatMap { it.words.asSequence() }
                .associateBy { it.id }
            _units.value = loaded
            _wordsLoading.value = false
        }
    }

    val reviewWords: StateFlow<List<ReviewWord>> = reviewRepository.all
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unitReviewCounts: StateFlow<Map<Int, Int>> = reviewRepository.countsByUnit
        .map { counts -> counts.associate { it.unitNo to it.count } }
        .catch { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val unitMasteredCounts: StateFlow<Map<Int, Int>> = reviewRepository.masteredByUnit
        .map { counts -> counts.associate { it.unitNo to it.count } }
        .catch { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val favorites: StateFlow<List<Favorite>> = reviewRepository.favorites
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dailyStats: StateFlow<List<DailyStat>> = reviewRepository.dailyStats
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun wordById(id: String): Word? = wordsById[id]

    fun searchWords(query: String): List<Word> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return _units.value.asSequence()
            .flatMap { it.words.asSequence() }
            .filter { it.english.contains(q, ignoreCase = true) || it.meaning.contains(q) }
            .take(100)
            .toList()
    }

    suspend fun reviewPool(unitNo: Int?, includeUpcoming: Boolean): List<ReviewWord> =
        runCatching { reviewRepository.reviewPool(unitNo, includeUpcoming) }
            .getOrDefault(emptyList())

    fun markStudyForgotten(word: Word) {
        viewModelScope.launch { runCatching { reviewRepository.markStudyForgotten(word) } }
    }

    fun markStudyRemembered(word: Word) {
        viewModelScope.launch { runCatching { reviewRepository.markStudyRemembered(word) } }
    }

    fun resolveShortTerm(wordId: String, remembered: Boolean) {
        viewModelScope.launch { runCatching { reviewRepository.resolveShortTerm(wordId, remembered) } }
    }

    fun markReviewForgotten(item: ReviewWord) {
        viewModelScope.launch { runCatching { reviewRepository.markReviewForgotten(item) } }
    }

    fun markReviewRemembered(item: ReviewWord) {
        viewModelScope.launch { runCatching { reviewRepository.markReviewRemembered(item) } }
    }

    fun resetToLearning(wordId: String) {
        viewModelScope.launch { runCatching { reviewRepository.resetToLearning(wordId) } }
    }

    fun toggleFavorite(wordId: String) {
        viewModelScope.launch { runCatching { reviewRepository.toggleFavorite(wordId) } }
    }

    fun remove(wordId: String) {
        viewModelScope.launch { runCatching { reviewRepository.remove(wordId) } }
    }

    fun logStudy() {
        viewModelScope.launch { runCatching { reviewRepository.logStudy() } }
    }

    fun logReview() {
        viewModelScope.launch { runCatching { reviewRepository.logReview() } }
    }
}
