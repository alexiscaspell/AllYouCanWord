package com.worder.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.worder.app.R
import com.worder.app.data.Settings
import com.worder.app.game.Difficulty
import com.worder.app.game.GameStatus
import com.worder.app.game.Language
import com.worder.app.game.MAX_GUESSES
import com.worder.app.game.Mark
import com.worder.app.game.WORD_LENGTH
import com.worder.app.game.keyboardMarks

@Composable
fun WorderApp(viewModel: WorderViewModel, television: Boolean) {
    val state by viewModel.state.collectAsState()
    val colors = worderColors(state.settings)
    WorderTheme(state.settings) {
        if (!state.ready) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bg),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.fulllogo),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.width(if (television) 360.dp else 240.dp),
                )
            }
            return@WorderTheme
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || state.screen != Screen.GAME) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Enter -> {
                            viewModel.enter(); true
                        }
                        Key.Backspace -> {
                            viewModel.backspace(); true
                        }
                        else -> {
                            val char = event.utf16CodePoint.toChar()
                            if (char.isLetter() || char == 'ñ' || char == 'Ñ') {
                                viewModel.type(char.toString()); true
                            } else false
                        }
                    }
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = if (television) 980.dp else 500.dp)
                    .fillMaxHeight()
                    .padding(if (television) 24.dp else 8.dp),
            ) {
                TopBar(state, colors, television, viewModel)
                when (state.screen) {
                    Screen.HOME -> HomeScreen(state, colors, television, viewModel)
                    Screen.GAME -> GameScreen(state, colors, television, viewModel)
                    Screen.STATS -> StatsScreen(state, colors, television, viewModel)
                    Screen.SETTINGS -> SettingsScreen(state, colors, television, viewModel)
                }
            }
            state.message?.let { message ->
                Text(
                    text = message,
                    color = colors.bg,
                    modifier = Modifier
                        .padding(top = 72.dp)
                        .background(colors.fg, RoundedCornerShape(6.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun TopBar(state: UiState, colors: WorderColors, television: Boolean, viewModel: WorderViewModel) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (television) 72.dp else 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FocusButton(if (state.screen == Screen.HOME) "Stats" else "Back", colors, television) {
            viewModel.go(if (state.screen == Screen.HOME) Screen.STATS else Screen.HOME)
        }
        Text(
            text = stringResource(R.string.app_name),
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            color = colors.fg,
            fontWeight = FontWeight.Black,
            fontSize = if (television) 26.sp else 16.sp,
            letterSpacing = if (television) 1.sp else 0.sp,
            maxLines = 2,
        )
        FocusButton("Settings", colors, television) { viewModel.go(Screen.SETTINGS) }
    }
}

@Composable
private fun HomeScreen(state: UiState, colors: WorderColors, television: Boolean, viewModel: WorderViewModel) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (television) focus.requestFocus() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(if (television) 8.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier
                .width(if (television) 150.dp else 220.dp)
                .padding(bottom = 4.dp),
        )
        Text(
            "Unlimited Wordle-style puzzles in English and Spanish. Guess the 5-letter word in 6 tries.",
            color = colors.muted,
            fontSize = if (television) 22.sp else 16.sp,
            textAlign = TextAlign.Center,
        )
        FocusButton(
            label = if (state.game?.status == GameStatus.PLAYING) "Continue" else "Play",
            colors = colors,
            television = television,
            filled = true,
            expand = true,
            modifier = Modifier.focusRequester(focus),
        ) { viewModel.play() }
        FocusButton("Stats", colors, television, expand = true) { viewModel.go(Screen.STATS) }
        FocusButton("Settings", colors, television, expand = true) { viewModel.go(Screen.SETTINGS) }
    }
}

@Composable
private fun GameScreen(state: UiState, colors: WorderColors, television: Boolean, viewModel: WorderViewModel) {
    val game = state.game ?: return
    val firstKey = remember { FocusRequester() }
    LaunchedEffect(game.status, television) {
        if (television) firstKey.requestFocus()
    }
    if (television) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Board(state, colors, television = true)
                ResultPanel(state, colors, television, viewModel, firstKey)
            }
            Keyboard(state, colors, television = true, viewModel, firstKey, Modifier.weight(1f))
        }
    } else {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Board(state, colors, television = false)
            ResultPanel(state, colors, television, viewModel, firstKey)
            Spacer(Modifier.weight(1f))
            Keyboard(state, colors, television = false, viewModel, firstKey, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Board(state: UiState, colors: WorderColors, television: Boolean) {
    val game = state.game ?: return
    Column(
        modifier = Modifier
            .padding(vertical = 12.dp)
            .width(if (television) 360.dp else 320.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        repeat(MAX_GUESSES) { rowIndex ->
            val guess = game.guesses.getOrNull(rowIndex)
            val current = if (rowIndex == game.guesses.size) game.current else ""
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(WORD_LENGTH) { col ->
                    val letter = guess?.word?.getOrNull(col)?.toString() ?: current.getOrNull(col)?.toString().orEmpty()
                    val mark = guess?.marks?.getOrNull(col)
                    val bg = markColor(mark, colors) ?: colors.bg
                    val border = when {
                        mark != null -> bg
                        letter.isNotEmpty() -> colors.filledBorder
                        else -> colors.border
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .background(bg)
                            .border(2.dp, border),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            letter,
                            color = if (mark != null) colors.onAccent else colors.fg,
                            fontWeight = FontWeight.Black,
                            fontSize = if (television) 28.sp else 26.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultPanel(
    state: UiState,
    colors: WorderColors,
    television: Boolean,
    viewModel: WorderViewModel,
    focus: FocusRequester,
) {
    val game = state.game ?: return
    if (game.status == GameStatus.PLAYING) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            if (game.status == GameStatus.WON) "You won" else "The word was ${game.answer}",
            color = colors.fg,
            fontWeight = FontWeight.Bold,
            fontSize = if (television) 24.sp else 18.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocusButton("Next word", colors, television, filled = true, modifier = Modifier.focusRequester(focus)) {
                viewModel.startGame()
            }
            FocusButton("Stats", colors, television) { viewModel.go(Screen.STATS) }
        }
    }
}

@Composable
private fun Keyboard(
    state: UiState,
    colors: WorderColors,
    television: Boolean,
    viewModel: WorderViewModel,
    firstKey: FocusRequester,
    modifier: Modifier,
) {
    val game = state.game ?: return
    val marks = keyboardMarks(game.guesses)
    val rows = if (state.settings.language == Language.ES) SPANISH_ROWS else ENGLISH_ROWS
    Column(modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEachIndexed { index, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                if (index == 2) KeyCap("ENTER", null, colors, television, Modifier.weight(1.4f)) { viewModel.enter() }
                row.forEachIndexed { keyIndex, letter ->
                    val keyModifier = if (index == 0 && keyIndex == 0) Modifier.weight(1f).focusRequester(firstKey) else Modifier.weight(1f)
                    KeyCap(letter.toString(), marks[letter], colors, television, keyModifier) { viewModel.type(letter.toString()) }
                }
                if (index == 2) KeyCap("⌫", null, colors, television, Modifier.weight(1.4f)) { viewModel.backspace() }
            }
        }
    }
}

@Composable
private fun KeyCap(
    label: String,
    mark: Mark?,
    colors: WorderColors,
    television: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val bg = markColor(mark, colors) ?: colors.key
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .height(if (television) 64.dp else 52.dp)
            .padding(2.dp)
            .background(bg, RoundedCornerShape(4.dp))
            .border(if (focused) 3.dp else 0.dp, colors.fg, RoundedCornerShape(4.dp))
            .onFocusChanged { focused = it.isFocused }
            .then(if (television) Modifier.focusable() else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (mark != null) colors.onAccent else colors.keyFg, fontWeight = FontWeight.Bold, fontSize = if (label.length > 1) 12.sp else 16.sp)
    }
}

@Composable
private fun StatsScreen(state: UiState, colors: WorderColors, television: Boolean, viewModel: WorderViewModel) {
    val stats = state.stats
    val winPct = if (stats.played == 0) 0 else (stats.wins * 100) / stats.played
    val max = (stats.distribution.maxOrNull() ?: 1).coerceAtLeast(1)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (television) focus.requestFocus() }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            StatCell(stats.played.toString(), "Played", colors)
            StatCell(winPct.toString(), "Win %", colors)
            StatCell(stats.currentStreak.toString(), "Streak", colors)
            StatCell(stats.maxStreak.toString(), "Max", colors)
        }
        Text("Guess distribution", color = colors.fg, fontWeight = FontWeight.Bold, fontSize = if (television) 22.sp else 18.sp)
        stats.distribution.forEachIndexed { index, count ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}", color = colors.fg, modifier = Modifier.width(20.dp))
                Box(
                    Modifier
                        .fillMaxWidth(count / max.toFloat())
                        .background(colors.correct)
                        .padding(4.dp),
                ) {
                    Text(count.toString(), color = colors.onAccent, modifier = Modifier.align(Alignment.CenterEnd))
                }
            }
        }
        FocusButton("Play", colors, television, filled = true, expand = true, modifier = Modifier.focusRequester(focus)) { viewModel.play() }
    }
}

@Composable
private fun StatCell(value: String, label: String, colors: WorderColors) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = colors.fg, fontWeight = FontWeight.Black, fontSize = 28.sp)
        Text(label, color = colors.muted)
    }
}

@Composable
private fun SettingsScreen(state: UiState, colors: WorderColors, television: Boolean, viewModel: WorderViewModel) {
    val settings = state.settings
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (television) focus.requestFocus() }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Language", color = colors.fg, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocusButton("English", colors, television, filled = settings.language == Language.EN, modifier = Modifier.focusRequester(focus)) {
                viewModel.updateSettings { it.copy(language = Language.EN) }
            }
            FocusButton("Español", colors, television, filled = settings.language == Language.ES) {
                viewModel.updateSettings { it.copy(language = Language.ES) }
            }
        }
        Text("Difficulty", color = colors.fg, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocusButton("Common", colors, television, filled = settings.difficulty == Difficulty.COMMON) {
                viewModel.updateSettings { it.copy(difficulty = Difficulty.COMMON) }
            }
            FocusButton("Hard", colors, television, filled = settings.difficulty == Difficulty.HARD) {
                viewModel.updateSettings { it.copy(difficulty = Difficulty.HARD) }
            }
        }
        SettingSwitch("Colorblind", settings.colorblind, colors) {
            viewModel.updateSettings { current -> current.copy(colorblind = it) }
        }
        SettingSwitch("Dark theme", settings.dark, colors) {
            viewModel.updateSettings { current -> current.copy(dark = it) }
        }
        Text(
            "English words come from SCOWL and AGID. Spanish words come from RLA-ES, with commonness from wordfreq.",
            color = colors.muted,
        )
        FocusButton("Back", colors, television, expand = true) { viewModel.go(Screen.HOME) }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, colors: WorderColors, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = colors.fg)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun FocusButton(
    label: String,
    colors: WorderColors,
    television: Boolean,
    filled: Boolean = false,
    expand: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .then(if (expand) Modifier.fillMaxWidth() else Modifier)
            .height(if (television) 64.dp else 48.dp)
            .padding(2.dp)
            .background(if (filled) colors.correct else colors.key, RoundedCornerShape(8.dp))
            .border(if (focused) 3.dp else 0.dp, colors.fg, RoundedCornerShape(8.dp))
            .onFocusChanged { focused = it.isFocused }
            .then(if (television) Modifier.focusable() else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (filled) colors.onAccent else colors.keyFg,
            fontWeight = FontWeight.Bold,
            fontSize = if (television) 20.sp else 16.sp,
        )
    }
}
