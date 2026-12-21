package com.worder.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.worder.app.BuildConfig
import com.worder.app.R
import com.worder.app.game.Difficulty
import com.worder.app.game.GameStatus
import com.worder.app.game.Language
import com.worder.app.game.MAX_GUESSES
import com.worder.app.game.Mark
import com.worder.app.game.WORD_LENGTH
import com.worder.app.game.keyboardMarks
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun WorderApp(viewModel: WorderViewModel, television: Boolean) {
    val state by viewModel.state.collectAsState()
    val colors = worderColors(state.settings)
    val toastShake = rememberShakeOffset(state.shakeKey)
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
                    modifier = Modifier.size(if (television) 360.dp else 280.dp),
                )
            }
            return@WorderTheme
        }
        BackHandler(enabled = state.screen != Screen.HOME) { viewModel.go(Screen.HOME) }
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
                    .systemBarsPadding()
                    .widthIn(max = if (television) 980.dp else 500.dp)
                    .fillMaxHeight()
                    .padding(
                        start = if (television) 32.dp else 8.dp,
                        end = if (television) 32.dp else 8.dp,
                        top = if (television) 16.dp else 0.dp,
                        bottom = if (television) 24.dp else 12.dp,
                    ),
            ) {
                TopBar(state, colors, television, viewModel)
                when (state.screen) {
                    Screen.HOME -> HomeScreen(state, colors, television, viewModel)
                    Screen.GAME -> GameScreen(state, colors, television, viewModel)
                    Screen.STATS -> StatsScreen(state, colors, television)
                    Screen.SETTINGS -> SettingsScreen(state, colors, television, viewModel)
                }
            }
            state.message?.let { message ->
                Text(
                    text = message,
                    color = colors.bg,
                    modifier = Modifier
                        .systemBarsPadding()
                        .padding(top = 72.dp)
                        .graphicsLayer { translationX = toastShake * density }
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
    val home = state.screen == Screen.HOME
    val t = uiStrings(state.settings.language)
    val title = when (state.screen) {
        Screen.STATS -> t.statsTitle
        Screen.SETTINGS -> t.settingsTitle
        else -> stringResource(R.string.app_name)
    }
    val leftFocus = remember { FocusRequester() }
    LaunchedEffect(state.screen, television) {
        if (television && state.screen == Screen.STATS) leftFocus.requestFocus()
    }
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (television) 72.dp else 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                symbol = if (home) "▦" else "←",
                colors = colors,
                television = television,
                modifier = Modifier.focusRequester(leftFocus),
            ) {
                viewModel.go(if (home) Screen.STATS else Screen.HOME)
            }
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                color = colors.fg,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (television) 26.sp else 17.sp,
                letterSpacing = if (television) 1.sp else 0.4.sp,
                lineHeight = if (television) 30.sp else 20.sp,
                maxLines = 2,
            )
            IconButton("⚙", colors, television) { viewModel.go(Screen.SETTINGS) }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.border),
        )
    }
}

@Composable
private fun IconButton(
    symbol: String,
    colors: WorderColors,
    television: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .size(if (television) 64.dp else 48.dp)
            .clip(shape)
            .focusRing(focused, colors.fg, shape)
            .onFocusChanged { focused = it.isFocused }
            .then(if (television) Modifier.focusable() else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = colors.fg, fontSize = if (television) 28.sp else 20.sp)
    }
}

@Composable
private fun HomeScreen(state: UiState, colors: WorderColors, television: Boolean, viewModel: WorderViewModel) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (television) focus.requestFocus() }
    if (television) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(56.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.logo),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(1f, matchHeightConstraintsFirst = true),
            )
            Column(
                modifier = Modifier.width(440.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                HomeActions(state, colors, television, viewModel, focus)
            }
        }
        return
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .widthIn(max = 240.dp),
        )
        HomeActions(state, colors, television, viewModel, focus)
    }
}

@Composable
private fun HomeActions(
    state: UiState,
    colors: WorderColors,
    television: Boolean,
    viewModel: WorderViewModel,
    focus: FocusRequester,
) {
    val t = uiStrings(state.settings.language)
    Text(
        t.tagline,
        color = colors.muted,
        fontSize = if (television) 22.sp else 16.sp,
        lineHeight = if (television) 30.sp else 23.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    FocusButton(
        label = if (state.game?.status == GameStatus.PLAYING) t.continueGame else t.play,
        colors = colors,
        television = television,
        filled = true,
        expand = true,
        modifier = Modifier.focusRequester(focus),
    ) { viewModel.play() }
    FocusButton(t.stats, colors, television, expand = true) { viewModel.go(Screen.STATS) }
    FocusButton(t.settings, colors, television, expand = true) { viewModel.go(Screen.SETTINGS) }
}

@Composable
private fun GameScreen(state: UiState, colors: WorderColors, television: Boolean, viewModel: WorderViewModel) {
    val game = state.game ?: return
    val firstKey = remember { FocusRequester() }
    val enterKey = remember { FocusRequester() }
    val nextWord = remember { FocusRequester() }
    LaunchedEffect(game.status, state.revealingRow, television) {
        if (!television || state.revealingRow != null) return@LaunchedEffect
        if (game.status == GameStatus.PLAYING) firstKey.requestFocus() else nextWord.requestFocus()
    }
    // On TV, once a full word is typed, move the remote's focus straight to ENTER.
    LaunchedEffect(game.current.length, game.status) {
        if (!television || game.status != GameStatus.PLAYING) return@LaunchedEffect
        if (game.current.length == WORD_LENGTH) enterKey.requestFocus()
    }
    if (television) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .padding(top = 16.dp),
        ) {
            val gap = 6.dp
            val tile = ((maxHeight - gap * (MAX_GUESSES - 1)) / MAX_GUESSES).coerceAtMost(88.dp)
            val boardWidth = tile * WORD_LENGTH + gap * (WORD_LENGTH - 1)
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(48.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Board(state, colors, television = true, width = boardWidth, gap = gap)
                Column(
                    Modifier
                        .weight(1f)
                        .widthIn(max = 600.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ResultPanel(state, colors, television, viewModel, nextWord)
                    Keyboard(state, colors, television = true, viewModel, firstKey, enterKey, Modifier.fillMaxWidth())
                }
            }
        }
    } else {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Board(state, colors, television = false)
            ResultPanel(state, colors, television, viewModel, nextWord)
            Spacer(Modifier.weight(1f))
            Keyboard(state, colors, television = false, viewModel, firstKey, FocusRequester(), Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Board(
    state: UiState,
    colors: WorderColors,
    television: Boolean,
    width: Dp? = null,
    gap: Dp = 5.dp,
) {
    val game = state.game ?: return
    val rowShake = rememberShakeOffset(state.shakeKey)
    val tileFont = if (width != null) {
        with(LocalDensity.current) { ((width - gap * (WORD_LENGTH - 1)) / WORD_LENGTH * 0.5f).toSp() }
    } else {
        26.sp
    }
    Column(
        modifier = if (width != null) {
            Modifier.width(width)
        } else {
            Modifier
                .padding(vertical = 16.dp)
                .fillMaxWidth()
                .widthIn(max = 350.dp)
        },
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        repeat(MAX_GUESSES) { rowIndex ->
            val guess = game.guesses.getOrNull(rowIndex)
            val current = if (rowIndex == game.guesses.size) game.current else ""
            val shake = if (rowIndex == game.guesses.size) rowShake else 0f
            Row(
                modifier = Modifier.graphicsLayer { translationX = shake * density },
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                repeat(WORD_LENGTH) { col ->
                    Tile(
                        letter = guess?.word?.getOrNull(col)?.toString() ?: current.getOrNull(col)?.toString().orEmpty(),
                        mark = guess?.marks?.getOrNull(col),
                        colors = colors,
                        fontSize = tileFont,
                        revealDelayMs = if (rowIndex == state.revealingRow) col * FLIP_STAGGER_MS else null,
                        bounceDelayMs = if (rowIndex == state.bounceRow) col * BOUNCE_STAGGER_MS else null,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun Tile(
    letter: String,
    mark: Mark?,
    colors: WorderColors,
    fontSize: TextUnit,
    revealDelayMs: Int?,
    bounceDelayMs: Int?,
    modifier: Modifier,
) {
    val rotation = remember { Animatable(0f) }
    var revealed by remember(revealDelayMs) { mutableStateOf(revealDelayMs == null) }
    LaunchedEffect(revealDelayMs) {
        if (revealDelayMs == null) return@LaunchedEffect
        rotation.snapTo(0f)
        delay(revealDelayMs.toLong())
        rotation.animateTo(90f, tween(FLIP_MS / 2, easing = LinearEasing))
        revealed = true
        rotation.animateTo(0f, tween(FLIP_MS / 2, easing = LinearEasing))
    }

    val pop = remember { Animatable(1f) }
    var previousLetter by remember { mutableStateOf(letter) }
    LaunchedEffect(letter) {
        if (previousLetter.isEmpty() && letter.isNotEmpty() && mark == null) {
            pop.snapTo(0f)
            pop.animateTo(1f, tween(100, easing = LinearEasing))
        }
        previousLetter = letter
    }

    val bounce = remember { Animatable(1f) }
    LaunchedEffect(bounceDelayMs) {
        if (bounceDelayMs == null) return@LaunchedEffect
        bounce.snapTo(0f)
        delay(bounceDelayMs.toLong())
        bounce.animateTo(1f, tween(BOUNCE_MS, easing = LinearEasing))
    }

    val shownMark = if (revealed) mark else null
    val bg = markColor(shownMark, colors) ?: colors.bg
    val border = when {
        shownMark != null -> bg
        letter.isNotEmpty() -> colors.filledBorder
        else -> colors.border
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                rotationX = rotation.value
                cameraDistance = 12f * density
                val scale = 1f + 0.12f * sin(pop.value * PI.toFloat())
                scaleX = scale
                scaleY = scale
                translationY = bounceOffset(bounce.value) * density
            }
            .background(bg)
            .border(2.dp, border),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            letter,
            color = if (shownMark != null) colors.onAccent else colors.fg,
            fontWeight = FontWeight.ExtraBold,
            fontSize = fontSize,
        )
    }
}

private fun Modifier.focusRing(focused: Boolean, color: Color, shape: Shape): Modifier =
    if (focused) border(3.dp, color, shape) else this

private val BOUNCE_KEYFRAMES = listOf(0f to 0f, 0.2f to 0f, 0.4f to -30f, 0.5f to 5f, 0.6f to -15f, 0.8f to 2f, 1f to 0f)

private fun bounceOffset(progress: Float): Float {
    for (i in 1 until BOUNCE_KEYFRAMES.size) {
        val (endT, endV) = BOUNCE_KEYFRAMES[i]
        if (progress <= endT) {
            val (startT, startV) = BOUNCE_KEYFRAMES[i - 1]
            val fraction = if (endT == startT) 1f else (progress - startT) / (endT - startT)
            return startV + (endV - startV) * fraction
        }
    }
    return 0f
}

@Composable
private fun rememberShakeOffset(shakeKey: Int): Float {
    val progress = remember { Animatable(1f) }
    val initialKey = remember { shakeKey }
    LaunchedEffect(shakeKey) {
        if (shakeKey == initialKey) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(500, easing = LinearEasing))
    }
    val p = progress.value
    return if (p >= 1f) 0f else 6f * sin(p * 8f * PI.toFloat()) * (1f - p * 0.5f)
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
    if (game.status == GameStatus.PLAYING || state.revealingRow != null) return
    val t = uiStrings(state.settings.language)
    Column(
        modifier = Modifier
            .padding(top = 8.dp, bottom = 12.dp)
            .fillMaxWidth()
            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            if (game.status == GameStatus.WON) t.youWon else "${t.theWordWas} ${game.answer}",
            color = colors.fg,
            fontWeight = FontWeight.Bold,
            fontSize = if (television) 24.sp else 17.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocusButton(t.nextWord, colors, television, filled = true, modifier = Modifier.focusRequester(focus)) {
                viewModel.startGame()
            }
            FocusButton(t.stats, colors, television) { viewModel.go(Screen.STATS) }
            if (game.status == GameStatus.WON) {
                FocusButton(t.definition, colors, television) { viewModel.openDefinition() }
            }
        }
    }
    if (state.definitionOpen) {
        DefinitionDialog(state, colors, television) { viewModel.closeDefinition() }
    }
}

@Composable
private fun DefinitionDialog(
    state: UiState,
    colors: WorderColors,
    television: Boolean,
    onDismiss: () -> Unit,
) {
    val t = uiStrings(state.settings.language)
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (television) closeFocus.requestFocus() }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.bg, RoundedCornerShape(12.dp))
                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                .padding(if (television) 24.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                (state.definition?.word ?: state.definitionWord ?: "").uppercase(),
                color = colors.fg,
                fontWeight = FontWeight.Bold,
                fontSize = if (television) 26.sp else 20.sp,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = if (television) 360.dp else 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when {
                    state.definitionLoading -> Text(
                        t.loadingDefinition,
                        color = colors.muted,
                        fontSize = if (television) 20.sp else 15.sp,
                    )
                    state.definitionError || state.definition == null -> Text(
                        t.definitionNotFound,
                        color = colors.muted,
                        fontSize = if (television) 20.sp else 15.sp,
                    )
                    else -> state.definition.items.forEachIndexed { idx, item ->
                        val prefix = if (item.partOfSpeech != null) "${idx + 1}. (${item.partOfSpeech}) " else "${idx + 1}. "
                        Text(
                            prefix + item.text,
                            color = colors.fg,
                            fontSize = if (television) 19.sp else 15.sp,
                            lineHeight = if (television) 26.sp else 21.sp,
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                FocusButton(t.close, colors, television, filled = true, modifier = Modifier.focusRequester(closeFocus)) {
                    onDismiss()
                }
            }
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
    enterKey: FocusRequester,
    modifier: Modifier,
) {
    val game = state.game ?: return
    val marks = keyboardMarks(state.revealingRow?.let { game.guesses.take(it) } ?: game.guesses)
    val rows = if (state.settings.language == Language.ES) SPANISH_ROWS else ENGLISH_ROWS
    val keySpacing = if (television) 6.dp else 4.dp
    val rowSpacing = if (television) 6.dp else 8.dp
    Column(
        modifier.padding(
            top = if (television) 0.dp else 8.dp,
            bottom = if (television) 8.dp else 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(rowSpacing),
    ) {
        rows.forEachIndexed { index, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(keySpacing, Alignment.CenterHorizontally)) {
                if (index == 2) {
                    KeyCap(uiStrings(state.settings.language).enter, null, colors, television, Modifier.weight(1.5f).focusRequester(enterKey)) { viewModel.enter() }
                }
                row.forEachIndexed { keyIndex, letter ->
                    val keyModifier = if (index == 0 && keyIndex == 0) Modifier.weight(1f).focusRequester(firstKey) else Modifier.weight(1f)
                    KeyCap(letter.toString(), marks[letter], colors, television, keyModifier) { viewModel.type(letter.toString()) }
                }
                if (index == 2) KeyCap("⌫", null, colors, television, Modifier.weight(1.5f)) { viewModel.backspace() }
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
    val shape = RoundedCornerShape(4.dp)
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .height(if (television) 64.dp else 56.dp)
            .then(if (television) Modifier.padding(2.dp) else Modifier)
            .clip(shape)
            .background(bg, shape)
            .focusRing(focused, colors.fg, shape)
            .onFocusChanged { focused = it.isFocused }
            .then(if (television) Modifier.focusable() else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (mark != null) colors.onAccent else colors.keyFg,
            fontWeight = FontWeight.Bold,
            fontSize = when {
                label.length > 1 -> if (television) 15.sp else 13.sp
                else -> if (television) 22.sp else 17.sp
            },
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun StatsScreen(state: UiState, colors: WorderColors, television: Boolean) {
    val stats = state.stats
    val t = uiStrings(state.settings.language)
    val winPct = if (stats.played == 0) 0 else (stats.wins * 100) / stats.played
    val max = (stats.distribution.maxOrNull() ?: 1).coerceAtLeast(1)
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCell(stats.played.toString(), t.played, colors, television, Modifier.weight(1f))
            StatCell(winPct.toString(), t.winPct, colors, television, Modifier.weight(1f))
            StatCell(stats.currentStreak.toString(), t.streak, colors, television, Modifier.weight(1f))
            StatCell(stats.maxStreak.toString(), t.maxStreak, colors, television, Modifier.weight(1f))
        }
        Text(
            t.guessDistribution,
            color = colors.fg,
            fontWeight = FontWeight.Bold,
            fontSize = if (television) 26.sp else 22.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            stats.distribution.forEachIndexed { index, count ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${index + 1}", color = colors.fg, modifier = Modifier.width(16.dp))
                    Box(
                        Modifier
                            .fillMaxWidth((count / max.toFloat()).coerceAtLeast(0.08f))
                            .widthIn(min = 24.dp)
                            .background(colors.correct)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Text(count.toString(), color = colors.onAccent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(value: String, label: String, colors: WorderColors, television: Boolean, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = colors.fg, fontWeight = FontWeight.Bold, fontSize = if (television) 32.sp else 26.sp)
        Text(label, color = colors.muted, fontSize = if (television) 18.sp else 14.sp)
    }
}

@Composable
private fun SettingsScreen(state: UiState, colors: WorderColors, television: Boolean, viewModel: WorderViewModel) {
    val settings = state.settings
    val t = uiStrings(settings.language)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (television) focus.requestFocus() }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingRow(t.language, colors, television) {
            SelectBox(
                value = settings.language,
                options = listOf(Language.EN to "English", Language.ES to "Español"),
                colors = colors,
                television = television,
                modifier = Modifier.focusRequester(focus),
            ) { language -> viewModel.updateSettings { it.copy(language = language) } }
        }
        SettingRow(t.difficulty, colors, television) {
            SelectBox(
                value = settings.difficulty,
                options = listOf(Difficulty.COMMON to t.common, Difficulty.HARD to t.hard),
                colors = colors,
                television = television,
            ) { difficulty -> viewModel.updateSettings { it.copy(difficulty = difficulty) } }
        }
        SettingRow(t.colorblind, colors, television) {
            SettingSwitch(settings.colorblind, colors) {
                viewModel.updateSettings { current -> current.copy(colorblind = it) }
            }
        }
        SettingRow(t.darkTheme, colors, television) {
            SettingSwitch(settings.dark, colors) {
                viewModel.updateSettings { current -> current.copy(dark = it) }
            }
        }
        SettingRow(t.version, colors, television) {
            Text(
                "v${BuildConfig.VERSION_NAME}",
                color = colors.muted,
                fontSize = if (television) 20.sp else 16.sp,
            )
        }
        FocusButton(
            label = if (state.checkingUpdate) t.checking else t.checkForUpdates,
            colors = colors,
            television = television,
            filled = true,
            expand = true,
        ) {
            viewModel.checkForUpdate(television)
        }
        state.updateStatus?.let { status ->
            Text(
                status,
                color = colors.muted,
                fontSize = if (television) 18.sp else 14.sp,
            )
        }
        Text(
            t.credits,
            color = colors.muted,
            fontSize = if (television) 18.sp else 15.sp,
            lineHeight = if (television) 26.sp else 22.sp,
        )
    }
}

@Composable
private fun SettingRow(label: String, colors: WorderColors, television: Boolean, control: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (television) 64.dp else 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = colors.fg, fontSize = if (television) 22.sp else 16.sp, modifier = Modifier.weight(1f))
        control()
    }
}

@Composable
private fun <T> SelectBox(
    value: T,
    options: List<Pair<T, String>>,
    colors: WorderColors,
    television: Boolean,
    modifier: Modifier = Modifier,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Box {
        Row(
            modifier = modifier
                .heightIn(min = if (television) 56.dp else 40.dp)
                .widthIn(min = if (television) 200.dp else 140.dp)
                .clip(shape)
                .background(colors.bg, shape)
                .border(if (focused) 3.dp else 1.dp, if (focused) colors.fg else colors.filledBorder, shape)
                .onFocusChanged { focused = it.isFocused }
                .then(if (television) Modifier.focusable() else Modifier)
                .clickable { expanded = true }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                options.firstOrNull { it.first == value }?.second.orEmpty(),
                color = colors.fg,
                fontSize = if (television) 20.sp else 16.sp,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.weight(1f))
            Text("▾", color = colors.muted, fontSize = if (television) 20.sp else 14.sp)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(colors.bg),
        ) {
            options.forEach { (option, label) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            label,
                            color = colors.fg,
                            fontWeight = if (option == value) FontWeight.Bold else FontWeight.Normal,
                            fontSize = if (television) 20.sp else 16.sp,
                        )
                    },
                    onClick = {
                        expanded = false
                        if (option != value) onSelect(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun SettingSwitch(checked: Boolean, colors: WorderColors, onChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = colors.onAccent,
            checkedTrackColor = colors.correct,
            checkedBorderColor = colors.correct,
            uncheckedThumbColor = colors.muted,
            uncheckedTrackColor = colors.bg,
            uncheckedBorderColor = colors.filledBorder,
        ),
    )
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
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .then(if (expand) Modifier.fillMaxWidth() else Modifier)
            .heightIn(min = if (television) 64.dp else 48.dp)
            .clip(shape)
            .background(if (filled) colors.correct else colors.key, shape)
            .focusRing(focused, colors.fg, shape)
            .onFocusChanged { focused = it.isFocused }
            .then(if (television) Modifier.focusable() else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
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
