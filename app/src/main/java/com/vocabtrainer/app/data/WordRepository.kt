package com.vocabtrainer.app.data

import android.content.Context
import org.json.JSONObject

class WordRepository(context: Context) {

    private val appContext = context.applicationContext

    val units: List<WordUnit> by lazy { loadUnits() }

    private fun loadUnits(): List<WordUnit> {
        val text = appContext.assets.open("words.json").bufferedReader().use { it.readText() }
        val root = JSONObject(text)
        val unitArray = root.getJSONArray("units")
        return (0 until unitArray.length()).map { i ->
            val unitJson = unitArray.getJSONObject(i)
            val unitNo = unitJson.getInt("no")
            val wordArray = unitJson.getJSONArray("words")
            val words = (0 until wordArray.length()).map { j ->
                val wordJson = wordArray.getJSONObject(j)
                Word(
                    id = wordJson.getString("id"),
                    unitNo = unitNo,
                    english = wordJson.getString("en"),
                    meaning = wordJson.getString("zh")
                )
            }
            WordUnit(
                no = unitNo,
                title = unitJson.getString("title"),
                words = words
            )
        }
    }
}
