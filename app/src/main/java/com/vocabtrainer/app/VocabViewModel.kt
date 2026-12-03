package com.vocabtrainer.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vocabtrainer.app.data.AppDatabase
import com.vocabtrainer.app.data.ReviewRepository
import com.vocabtrainer.app.data.ReviewWord
import com.vocabtrainer.app.data.WordUnit
import com.vocabtrainer.app.data.Word
import com.vocabtrainer.app.data.WordRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VocabViewModel(application: Application) : AndroidViewModel(application) {

    private val wordRepository = WordRepository(application)
    private val reviewRepository = ReviewRepository(AppDatabase.get(application).reviewDao())

    val units: List<WordUnit> = wordRepository.units

    val reviewWords: StateFlow<List<ReviewWord>> = reviewRepository.all
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unitReviewCounts: StateFlow<Map<Int, Int>> = reviewRepository.countsByUnit()
        .map { counts -> counts.associate { it.unitNo to it.count } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    suspend fun dueWords(): List<ReviewWord> = reviewRepository.dueWords()

    fun markForgotten(word: Word) {
        viewModelScope.launch { reviewRepository.markForgotten(word) }
    }

    fun markForgotten(item: ReviewWord) {
        viewModelScope.launch { reviewRepository.markForgotten(item) }
    }

    fun markRemembered(item: ReviewWord) {
        viewModelScope.launch { reviewRepository.markRemembered(item) }
    }

    fun remove(wordId: String) {
        viewModelScope.launch { reviewRepository.remove(wordId) }
    }
}
