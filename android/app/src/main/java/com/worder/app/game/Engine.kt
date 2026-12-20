package com.worder.app.game

enum class Mark { CORRECT, PRESENT, ABSENT }
enum class Language { EN, ES }
enum class Difficulty { COMMON, HARD }
enum class GameStatus { PLAYING, WON, LOST }

data class GuessRow(val word: String, val marks: List<Mark>)

data class GameState(
    val answer: String,
    val guesses: List<GuessRow> = emptyList(),
    val current: String = "",
    val status: GameStatus = GameStatus.PLAYING,
    val language: Language,
    val difficulty: Difficulty,
)

const val WORD_LENGTH = 5
const val MAX_GUESSES = 6

fun normalizeWord(raw: String, language: Language): String {
    val upper = raw.trim().uppercase()
    if (language == Language.EN) {
        return upper.filter { it in 'A'..'Z' }
    }
    val protected = upper.replace('Ñ', '\u0001')
    val decomposed = java.text.Normalizer.normalize(protected, java.text.Normalizer.Form.NFD)
    val stripped = decomposed.filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
    return stripped.replace('\u0001', 'Ñ').filter { it in 'A'..'Z' || it == 'Ñ' }
}

fun scoreGuess(answerRaw: String, guessRaw: String, language: Language): List<Mark> {
    val answer = normalizeWord(answerRaw, language)
    val guess = normalizeWord(guessRaw, language)
    val marks = MutableList(WORD_LENGTH) { Mark.ABSENT }
    val remaining = mutableMapOf<Char, Int>()

    for (i in 0 until WORD_LENGTH) {
        if (guess[i] == answer[i]) {
            marks[i] = Mark.CORRECT
        } else {
            remaining[answer[i]] = (remaining[answer[i]] ?: 0) + 1
        }
    }

    for (i in 0 until WORD_LENGTH) {
        if (marks[i] == Mark.CORRECT) continue
        val letter = guess[i]
        val count = remaining[letter] ?: 0
        if (count > 0) {
            marks[i] = Mark.PRESENT
            remaining[letter] = count - 1
        }
    }
    return marks
}

fun keyboardMarks(guesses: List<GuessRow>): Map<Char, Mark> {
    val rank = mapOf(Mark.ABSENT to 1, Mark.PRESENT to 2, Mark.CORRECT to 3)
    val result = mutableMapOf<Char, Mark>()
    for (row in guesses) {
        row.word.forEachIndexed { index, letter ->
            val mark = row.marks[index]
            val current = result[letter]
            if (current == null || rank.getValue(mark) > rank.getValue(current)) {
                result[letter] = mark
            }
        }
    }
    return result
}

fun pickAnswer(answers: List<String>, used: Set<String>): String {
    val unused = answers.filterNot { it in used }
    val pool = unused.ifEmpty { answers }
    return pool.random()
}

fun submitGuess(state: GameState, allowed: Set<String>): Pair<GameState, String?> {
    if (state.status != GameStatus.PLAYING) return state to null
    if (state.current.length < WORD_LENGTH) return state to "short"
    val guess = normalizeWord(state.current, state.language)
    if (guess !in allowed) return state to "invalid"
    val marks = scoreGuess(state.answer, guess, state.language)
    val guesses = state.guesses + GuessRow(guess, marks)
    val status = when {
        guess == state.answer -> GameStatus.WON
        guesses.size >= MAX_GUESSES -> GameStatus.LOST
        else -> GameStatus.PLAYING
    }
    return state.copy(guesses = guesses, current = "", status = status) to null
}
