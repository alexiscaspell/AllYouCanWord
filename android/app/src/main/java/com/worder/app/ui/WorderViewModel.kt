package com.worder.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.worder.app.BuildConfig
import com.worder.app.data.AppStore
import com.worder.app.data.AppUpdater
import com.worder.app.data.DictionaryClient
import com.worder.app.data.InstallLaunchResult
import com.worder.app.data.Settings
import com.worder.app.data.Stats
import com.worder.app.data.WordDefinition
import com.worder.app.data.WordRepository
import com.worder.app.data.isNewerVersion
import com.worder.app.game.Difficulty
import com.worder.app.game.GameState
import com.worder.app.game.GameStatus
import com.worder.app.game.Language
import com.worder.app.game.WORD_LENGTH
import com.worder.app.game.normalizeWord
import com.worder.app.game.pickAnswer
import com.worder.app.game.submitGuess
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Screen { HOME, GAME, STATS, SETTINGS }

const val FLIP_MS = 500
const val FLIP_STAGGER_MS = 300
const val REVEAL_MS = FLIP_STAGGER_MS * (WORD_LENGTH - 1) + FLIP_MS
const val BOUNCE_STAGGER_MS = 100
const val BOUNCE_MS = 1000
const val BOUNCE_TOTAL_MS = BOUNCE_STAGGER_MS * (WORD_LENGTH - 1) + BOUNCE_MS

data class UiState(
    val screen: Screen = Screen.HOME,
    val settings: Settings = Settings(),
    val game: GameState? = null,
    val stats: Stats = Stats(),
    val message: String? = null,
    val shakeKey: Int = 0,
    val revealingRow: Int? = null,
    val bounceRow: Int? = null,
    val ready: Boolean = false,
    val checkingUpdate: Boolean = false,
    val updateStatus: String? = null,
    val definitionOpen: Boolean = false,
    val definitionLoading: Boolean = false,
    val definitionWord: String? = null,
    val definition: WordDefinition? = null,
    val definitionError: Boolean = false,
)

class WorderViewModel(application: Application) : AndroidViewModel(application) {
    private val store = AppStore(application)
    private val words = WordRepository(application)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state
    private var messageJob: Job? = null
    private var revealJob: Job? = null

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
            revealJob?.cancel()
            _state.update {
                it.copy(
                    game = game,
                    screen = Screen.GAME,
                    message = null,
                    revealingRow = null,
                    bounceRow = null,
                    definitionOpen = false,
                    definitionLoading = false,
                    definitionWord = null,
                    definition = null,
                    definitionError = false,
                )
            }
        }
    }

    fun openDefinition() {
        val current = _state.value
        val game = current.game ?: return
        val word = game.answer
        if (current.definitionWord == word && (current.definition != null || current.definitionError)) {
            _state.update { it.copy(definitionOpen = true) }
            return
        }
        _state.update {
            it.copy(
                definitionOpen = true,
                definitionLoading = true,
                definitionWord = word,
                definition = null,
                definitionError = false,
            )
        }
        viewModelScope.launch {
            val result = try {
                DictionaryClient.fetch(word, game.language)
            } catch (_: Exception) {
                null
            }
            _state.update { state ->
                if (state.definitionWord != word) state
                else state.copy(
                    definitionLoading = false,
                    definition = result,
                    definitionError = result == null,
                )
            }
        }
    }

    fun closeDefinition() {
        _state.update { it.copy(definitionOpen = false) }
    }

    fun type(letter: String) {
        if (_state.value.revealingRow != null) return
        val game = _state.value.game ?: return
        if (game.status != GameStatus.PLAYING || game.current.length >= WORD_LENGTH) return
        val normalized = normalizeWord(letter, game.language)
        if (normalized.length != 1) return
        persist(game.copy(current = game.current + normalized))
    }

    fun backspace() {
        if (_state.value.revealingRow != null) return
        val game = _state.value.game ?: return
        if (game.status != GameStatus.PLAYING || game.current.isEmpty()) return
        persist(game.copy(current = game.current.dropLast(1)))
    }

    fun enter() {
        if (_state.value.revealingRow != null) return
        val game = _state.value.game ?: return
        val allowed = words.guesses(game.language)
        val (next, error) = submitGuess(game, allowed)
        val t = uiStrings(_state.value.settings.language)
        if (error == "short") {
            flash(t.notEnoughLetters)
            return
        }
        if (error == "invalid") {
            flash(t.notInWordList)
            return
        }
        persist(next)
        revealRow(next.guesses.size - 1, won = next.status == GameStatus.WON)
        if (next.status != GameStatus.PLAYING) {
            viewModelScope.launch {
                val stats = store.recordResult(next.language, next.status == GameStatus.WON, next.guesses.size)
                _state.update { it.copy(stats = stats) }
            }
        }
    }

    private fun revealRow(row: Int, won: Boolean) {
        revealJob?.cancel()
        _state.update { it.copy(revealingRow = row, bounceRow = null) }
        revealJob = viewModelScope.launch {
            delay(REVEAL_MS.toLong())
            _state.update { it.copy(revealingRow = null, bounceRow = if (won) row else null) }
            if (won) {
                delay(BOUNCE_TOTAL_MS.toLong())
                _state.update { it.copy(bounceRow = null) }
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
                revealJob?.cancel()
            }
            val stats = store.loadStats(next.language)
            _state.update {
                if (languageOrDifficultyChanged) {
                    it.copy(
                        settings = next,
                        stats = stats,
                        game = null,
                        revealingRow = null,
                        bounceRow = null,
                        updateStatus = null,
                    )
                } else {
                    it.copy(settings = next, stats = stats)
                }
            }
        }
    }

    private fun persist(game: GameState) {
        messageJob?.cancel()
        _state.update { it.copy(game = game, message = null) }
        viewModelScope.launch { store.saveGame(game) }
    }

    private fun flash(message: String) {
        messageJob?.cancel()
        _state.update { it.copy(message = message, shakeKey = it.shakeKey + 1) }
        messageJob = viewModelScope.launch {
            delay(1200)
            _state.update { it.copy(message = null) }
        }
    }

    fun checkForUpdate(television: Boolean) {
        if (_state.value.checkingUpdate) return
        val t = uiStrings(_state.value.settings.language)
        viewModelScope.launch {
            _state.update { it.copy(checkingUpdate = true, updateStatus = t.checkingForUpdates) }
            try {
                val release = AppUpdater.checkLatestRelease(television)
                if (!isNewerVersion(release.version, BuildConfig.VERSION_NAME)) {
                    _state.update {
                        it.copy(
                            checkingUpdate = false,
                            updateStatus = "${t.upToDate} (v${BuildConfig.VERSION_NAME})",
                        )
                    }
                    return@launch
                }
                _state.update { it.copy(updateStatus = "${t.downloading} v${release.version}...") }
                val context = getApplication<Application>()
                val apk = AppUpdater.downloadApk(context, release.apkUrl, release.version)
                val status = when (AppUpdater.installApk(context, apk)) {
                    InstallLaunchResult.STARTED -> "${t.installing} v${release.version}..."
                    InstallLaunchResult.NEEDS_PERMISSION -> t.allowInstalls
                }
                _state.update { it.copy(checkingUpdate = false, updateStatus = status) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        checkingUpdate = false,
                        updateStatus = e.message?.let { detail -> "${t.updateFailed}: $detail" } ?: t.updateFailed,
                    )
                }
            }
        }
    }

    private fun refreshStats() {
        viewModelScope.launch {
            val stats = store.loadStats(_state.value.settings.language)
            _state.update { it.copy(stats = stats) }
        }
    }
}
