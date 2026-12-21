package com.worder.app.data

import com.worder.app.game.Language
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class DefinitionItem(
    val partOfSpeech: String?,
    val text: String,
)

data class WordDefinition(
    val word: String,
    val items: List<DefinitionItem>,
)

object DictionaryClient {
    suspend fun fetch(word: String, language: Language): WordDefinition? = withContext(Dispatchers.IO) {
        val query = word.trim().lowercase()
        if (query.isEmpty()) return@withContext null
        when (language) {
            Language.EN -> fetchEnglish(query)
            Language.ES -> fetchSpanish(query, followSuggestion = true)
        }
    }

    private fun fetchEnglish(word: String): WordDefinition? {
        val encoded = URLEncoder.encode(word, "UTF-8")
        val (code, body) = get("https://api.dictionaryapi.dev/api/v2/entries/en/$encoded")
        if (code != 200 || body.isNullOrBlank()) return null
        val entries = JSONArray(body)
        val items = mutableListOf<DefinitionItem>()
        var headword = word
        for (i in 0 until entries.length()) {
            val entry = entries.getJSONObject(i)
            if (i == 0) headword = entry.optString("word").ifBlank { word }
            val meanings = entry.optJSONArray("meanings") ?: continue
            for (m in 0 until meanings.length()) {
                val meaning = meanings.getJSONObject(m)
                val pos = meaning.optString("partOfSpeech").ifBlank { null }
                val defs = meaning.optJSONArray("definitions") ?: continue
                for (d in 0 until defs.length()) {
                    val text = defs.getJSONObject(d).optString("definition").trim()
                    if (text.isNotEmpty()) {
                        items.add(DefinitionItem(pos, text))
                        if (items.size >= 4) return WordDefinition(headword, items)
                    }
                }
            }
        }
        return if (items.isNotEmpty()) WordDefinition(headword, items) else null
    }

    private fun fetchSpanish(word: String, followSuggestion: Boolean): WordDefinition? {
        val encoded = URLEncoder.encode(word, "UTF-8")
        val (code, body) = get("https://rae-api.com/api/words/$encoded")
        if (body.isNullOrBlank()) return null
        val root = JSONObject(body)
        val data = root.optJSONObject("data")
        if (code != 200 || root.optBoolean("ok", true) == false || data == null) {
            if (followSuggestion) {
                val suggestions = root.optJSONArray("suggestions")
                val suggestion = suggestions?.optString(0)?.trim()?.lowercase()
                if (!suggestion.isNullOrEmpty() && suggestion != word) {
                    return fetchSpanish(suggestion, followSuggestion = false)
                }
            }
            return null
        }
        val headword = data.optString("word").ifBlank { word }
        val meanings = data.optJSONArray("meanings") ?: return null
        val items = mutableListOf<DefinitionItem>()
        for (m in 0 until meanings.length()) {
            val senses = meanings.getJSONObject(m).optJSONArray("senses") ?: continue
            for (s in 0 until senses.length()) {
                val sense = senses.getJSONObject(s)
                val pos = sense.optString("category").ifBlank { null }
                val text = sense.optString("description").ifBlank { sense.optString("raw") }.trim()
                if (text.isNotEmpty()) {
                    items.add(DefinitionItem(pos, text))
                    if (items.size >= 4) return WordDefinition(headword, items)
                }
            }
        }
        return if (items.isNotEmpty()) WordDefinition(headword, items) else null
    }

    private fun get(url: String): Pair<Int, String?> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "AllYouCanWord-Android")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }
            code to body
        } finally {
            conn.disconnect()
        }
    }
}
