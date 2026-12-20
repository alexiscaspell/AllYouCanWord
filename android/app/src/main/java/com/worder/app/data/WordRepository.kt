package com.worder.app.data

import android.content.Context
import com.worder.app.game.Difficulty
import com.worder.app.game.Language

class WordRepository(private val context: Context) {
    fun guesses(language: Language): Set<String> = read(fileName(language, "guesses")).toSet()

    fun answers(language: Language, difficulty: Difficulty): List<String> =
        read(fileName(language, "answers_${difficulty.name.lowercase()}"))

    private fun fileName(language: Language, suffix: String): String {
        val prefix = if (language == Language.EN) "en" else "es"
        return "words/${prefix}_$suffix.txt"
    }

    private fun read(path: String): List<String> =
        context.assets.open(path).bufferedReader().readLines().map { it.trim() }.filter { it.isNotEmpty() }
}
