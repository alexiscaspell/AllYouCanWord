package com.worder.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.worder.app.data.AppStore
import com.worder.app.data.Settings
import com.worder.app.data.Stats
import com.worder.app.data.WordRepository
import com.worder.app.game.Difficulty
import com.worder.app.game.GameState
import com.worder.app.game.GameStatus
import com.worder.app.game.Language
import com.worder.app.game.WORD_LENGTH
import com.worder.app.game.normalizeWord
import com.worder.app.game.pickAnswer
import com.worder.app.game.submitGuess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Screen { HOME, GAME, STATS, SETTINGS }

data class UiState(
    val screen: Screen = Screen.HOME,
    val settings: Settings = Settings(),
    val game: GameState? = null,
    val stats: Stats = Stats(),
    val message: String? = null,
    val shake: Boolean = false,
    val ready: Boolean = false,
)

class WorderViewModel(application: Application) : AndroidViewModel(application) {
    private val store = AppStore(application)
    private val words = WordRepository(application)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch {
            val settings = store.currentSettings()
            val game = store.loadGame()
            val stats = store.loadStats(settings.language)
            _state.value = UiState(settings = settings, game = game, stats = stats, ready = true)
        }
    }

    fun go(screen: Screen) {
        _state.update { it.copy(screen = screen, message = null) }
        if (screen == Screen.STATS) refreshStats()
    }

    fun play() {
        val current = _state.value
        val game = current.game
        if (game != null && game.status == GameStatus.PLAYING &&
            game.language == current.settings.language &&
            game.difficulty == current.settings.difficulty
        ) {
            go(Screen.GAME)
        } else {
            startGame()
        }
    }

    fun startGame() {
        viewModelScope.launch {
            val settings = _state.value.settings
            val answers = words.answers(settings.language, settings.difficulty)
            val used = store.loadUsed(settings.language, settings.difficulty)
            val answer = pickAnswer(answers, used)
            val nextUsed = if (answer in used && used.size >= answers.size) setOf(answer) else used + answer
            store.saveUsed(settings.language, settings.difficulty, nextUsed)
            val game = GameState(
                answer = answer,
                language = settings.language,
                difficulty = settings.difficulty,
            )
            store.saveGame(game)
            _state.update { it.copy(game = game, screen = Screen.GAME, message = null, shake = false) }
        }
    }

    fun type(letter: String) {
        val game = _state.value.game ?: return
        if (game.status != GameStatus.PLAYING || game.current.length >= WORD_LENGTH) return
        val normalized = normalizeWord(letter, game.language)
        if (normalized.length != 1) return
        persist(game.copy(current = game.current + normalized))
    }

    fun backspace() {
        val game = _state.value.game ?: return
        if (game.status != GameStatus.PLAYING || game.current.isEmpty()) return
        persist(game.copy(current = game.current.dropLast(1)))
    }

    fun enter() {
        val game = _state.value.game ?: return
        val allowed = words.guesses(game.language)
        val (next, error) = submitGuess(game, allowed)
        if (error == "short") {
            flash("Not enough letters")
            return
        }
        if (error == "invalid") {
            flash("Not in word list")
            return
        }
        persist(next)
        if (next.status != GameStatus.PLAYING) {
            viewModelScope.launch {
                val stats = store.recordResult(next.language, next.status == GameStatus.WON, next.guesses.size)
                _state.update { it.copy(stats = stats) }
            }
        }
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        viewModelScope.launch {
            val next = transform(_state.value.settings)
            val languageOrDifficultyChanged =
                next.language != _state.value.settings.language ||
                    next.difficulty != _state.value.settings.difficulty
            store.saveSettings(next)
            if (languageOrDifficultyChanged) {
                store.saveGame(null)
            }
            val stats = store.loadStats(next.language)
            _state.update {
                it.copy(
                    settings = next,
                    stats = stats,
                    game = if (languageOrDifficultyChanged) null else it.game,
                )
            }
        }
    }

    private fun persist(game: GameState) {
        _state.update { it.copy(game = game, message = null, shake = false) }
        viewModelScope.launch { store.saveGame(game) }
    }

    private fun flash(message: String) {
        _state.update { it.copy(message = message, shake = true) }
        viewModelScope.launch {
            kotlinx.coroutines.delay(900)
            _state.update { it.copy(message = null, shake = false) }
        }
    }

    private fun refreshStats() {
        viewModelScope.launch {
            val stats = store.loadStats(_state.value.settings.language)
            _state.update { it.copy(stats = stats) }
        }
    }
}
