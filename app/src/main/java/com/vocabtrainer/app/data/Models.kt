package com.vocabtrainer.app.data

data class Word(
    val id: String,
    val unitNo: Int,
    val english: String,
    val meaning: String
)

data class WordUnit(
    val no: Int,
    val title: String,
    val words: List<Word>
) {
    val displayTitle: String
        get() = title.replaceFirst(Regex("^0*\\d+\\s*[-–—]\\s*"), "").trim()
}
