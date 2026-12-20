package com.worder.app

import com.worder.app.game.Language
import com.worder.app.game.Mark
import com.worder.app.game.normalizeWord
import com.worder.app.game.scoreGuess
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class EngineTest {
    @Test
    fun scoringFixtures() {
        val fixtures = JSONObject(File("../../shared/fixtures/scoring.json").readText()).getJSONArray("cases")
        for (i in 0 until fixtures.length()) {
            val case = fixtures.getJSONObject(i)
            val answer = case.getString("answer")
            val guess = case.getString("guess")
            val language = if ((answer + guess).any { it == 'Ñ' || it == 'Á' }) Language.ES else Language.EN
            val expected = case.getJSONArray("marks")
            val actual = scoreGuess(answer, guess, language)
            assertEquals(case.getString("name"), expected.length(), actual.size)
            for (j in 0 until expected.length()) {
                assertEquals(case.getString("name"), mark(expected.getString(j)), actual[j])
            }
        }
    }

    @Test
    fun spanishNormalization() {
        assertEquals("ARBOL", normalizeWord("ÁRBOL", Language.ES))
        assertEquals("NIÑOS", normalizeWord("niños", Language.ES))
    }

    private fun mark(value: String): Mark = when (value) {
        "correct" -> Mark.CORRECT
        "present" -> Mark.PRESENT
        else -> Mark.ABSENT
    }
}
