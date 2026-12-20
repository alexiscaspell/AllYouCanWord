package com.worder.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.worder.app.game.Difficulty
import com.worder.app.game.GameState
import com.worder.app.game.GameStatus
import com.worder.app.game.GuessRow
import com.worder.app.game.Language
import com.worder.app.game.Mark
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore("worder")

data class Settings(
    val language: Language = Language.EN,
    val difficulty: Difficulty = Difficulty.COMMON,
    val colorblind: Boolean = false,
    val dark: Boolean = true,
)

data class Stats(
    val played: Int = 0,
    val wins: Int = 0,
    val currentStreak: Int = 0,
    val maxStreak: Int = 0,
    val distribution: List<Int> = List(6) { 0 },
)

class AppStore(private val context: Context) {
    private val languageKey = stringPreferencesKey("language")
    private val difficultyKey = stringPreferencesKey("difficulty")
    private val colorblindKey = booleanPreferencesKey("colorblind")
    private val darkKey = booleanPreferencesKey("dark")
    private val gameKey = stringPreferencesKey("game")

    val settings: Flow<Settings> = context.dataStore.data.map { prefs ->
        Settings(
            language = if (prefs[languageKey] == "es") Language.ES else Language.EN,
            difficulty = if (prefs[difficultyKey] == "hard") Difficulty.HARD else Difficulty.COMMON,
            colorblind = prefs[colorblindKey] ?: false,
            dark = prefs[darkKey] ?: true,
        )
    }

    suspend fun currentSettings(): Settings = settings.first()

    suspend fun saveSettings(settings: Settings) {
        context.dataStore.edit { prefs ->
            prefs[languageKey] = if (settings.language == Language.ES) "es" else "en"
            prefs[difficultyKey] = if (settings.difficulty == Difficulty.HARD) "hard" else "common"
            prefs[colorblindKey] = settings.colorblind
            prefs[darkKey] = settings.dark
        }
    }

    suspend fun loadStats(language: Language): Stats {
        val prefs = context.dataStore.data.first()
        val prefix = statsPrefix(language)
        return Stats(
            played = prefs[intPreferencesKey("$prefix.played")] ?: 0,
            wins = prefs[intPreferencesKey("$prefix.wins")] ?: 0,
            currentStreak = prefs[intPreferencesKey("$prefix.streak")] ?: 0,
            maxStreak = prefs[intPreferencesKey("$prefix.max")] ?: 0,
            distribution = (0..5).map { prefs[intPreferencesKey("$prefix.d$it")] ?: 0 },
        )
    }

    suspend fun recordResult(language: Language, won: Boolean, guessCount: Int): Stats {
        val current = loadStats(language)
        val next = current.copy(
            played = current.played + 1,
            wins = current.wins + if (won) 1 else 0,
            currentStreak = if (won) current.currentStreak + 1 else 0,
            maxStreak = if (won) maxOf(current.maxStreak, current.currentStreak + 1) else current.maxStreak,
            distribution = current.distribution.mapIndexed { index, value ->
                if (won && index == guessCount - 1) value + 1 else value
            },
        )
        val prefix = statsPrefix(language)
        context.dataStore.edit { prefs ->
            prefs[intPreferencesKey("$prefix.played")] = next.played
            prefs[intPreferencesKey("$prefix.wins")] = next.wins
            prefs[intPreferencesKey("$prefix.streak")] = next.currentStreak
            prefs[intPreferencesKey("$prefix.max")] = next.maxStreak
            next.distribution.forEachIndexed { index, value ->
                prefs[intPreferencesKey("$prefix.d$index")] = value
            }
        }
        return next
    }

    suspend fun loadGame(): GameState? {
        val raw = context.dataStore.data.first()[gameKey] ?: return null
        return runCatching { decodeGame(raw) }.getOrNull()
    }

    suspend fun saveGame(game: GameState?) {
        context.dataStore.edit { prefs ->
            if (game == null) prefs.remove(gameKey) else prefs[gameKey] = encodeGame(game)
        }
    }

    suspend fun loadUsed(language: Language, difficulty: Difficulty): Set<String> {
        val key = stringPreferencesKey("used.${language.name}.${difficulty.name}")
        val raw = context.dataStore.data.first()[key] ?: return emptySet()
        return raw.split(',').filter { it.isNotBlank() }.toSet()
    }

    suspend fun saveUsed(language: Language, difficulty: Difficulty, used: Set<String>) {
        val key = stringPreferencesKey("used.${language.name}.${difficulty.name}")
        context.dataStore.edit { prefs -> prefs[key] = used.joinToString(",") }
    }

    private fun statsPrefix(language: Language) = "stats.${language.name.lowercase()}"

    private fun encodeGame(game: GameState): String {
        val guesses = JSONArray()
        game.guesses.forEach { row ->
            guesses.put(
                JSONObject()
                    .put("word", row.word)
                    .put("marks", JSONArray(row.marks.map { it.name })),
            )
        }
        return JSONObject()
            .put("answer", game.answer)
            .put("current", game.current)
            .put("status", game.status.name)
            .put("language", game.language.name)
            .put("difficulty", game.difficulty.name)
            .put("guesses", guesses)
            .toString()
    }

    private fun decodeGame(raw: String): GameState {
        val json = JSONObject(raw)
        val guessesJson = json.getJSONArray("guesses")
        val guesses = buildList {
            for (i in 0 until guessesJson.length()) {
                val row = guessesJson.getJSONObject(i)
                val marksJson = row.getJSONArray("marks")
                val marks = buildList {
                    for (j in 0 until marksJson.length()) add(Mark.valueOf(marksJson.getString(j)))
                }
                add(GuessRow(row.getString("word"), marks))
            }
        }
        return GameState(
            answer = json.getString("answer"),
            guesses = guesses,
            current = json.getString("current"),
            status = GameStatus.valueOf(json.getString("status")),
            language = Language.valueOf(json.getString("language")),
            difficulty = Difficulty.valueOf(json.getString("difficulty")),
        )
    }
}
