package dev.pschmitt.augh

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SignFitTest {
    /** Every letter is half as wide as high, and follows the font width. */
    private fun fit(text: String, width: Float, height: Float, stretches: Boolean = true) =
        fitSign(
            text,
            width,
            height,
            stretches,
            { line, fontWidth -> line.length * REFERENCE_SIZE * 0.5f * fontWidth / 100f },
            { 1f },
        )

    private fun linesOf(text: String, fit: SignFit) =
        fit.lines.map { text.substring(it.start, it.end) }

    private val texts =
        listOf(
            "",
            " ",
            "A",
            "TAXI!",
            "PLEASE WAIT",
            "one sec…",
            "a\n\nb\n",
            "\n",
            "two  spaces   here ",
            "Rindfleischetikettierungsüberwachungsaufgabenübertragungsgesetz",
            "The quick brown fox jumps over the lazy dog. ".repeat(12),
            "👏👏👏",
        )

    @Test
    fun everyLineFitsAndNoCharacterGetsLost() {
        for (text in texts) {
            for ((width, height) in listOf(1000f to 500f, 400f to 900f, 90f to 50f)) {
                for (stretches in listOf(true, false)) {
                    val fit = fit(text, width, height, stretches)
                    val name = "'${text.take(20)}' in $width x $height"
                    assertTrue(name, fit.height <= height * 1.001f)
                    fit.lines.forEach { line ->
                        val letters = text.substring(line.start, line.end).trimEnd().length
                        assertTrue(name, letters * line.size * 0.5f * line.width / 100f <= width)
                        assertTrue(name, line.width in NARROWEST..WIDEST)
                    }
                    assertEquals(name, 0, fit.lines.first().start)
                    assertEquals(name, text.length, fit.lines.last().end)
                    fit.lines.zipWithNext { one, next ->
                        assertEquals(name, one.end + 1, next.start)
                        assertTrue(name, text[one.end] == ' ' || text[one.end] == '\n')
                    }
                }
            }
        }
    }

    @Test
    fun wordsStackWhenThatMakesThemBigger() {
        assertEquals(
            listOf("PLEASE", "WAIT"),
            linesOf("PLEASE WAIT", fit("PLEASE WAIT", 400f, 600f)),
        )
        assertEquals(listOf("PLEASE WAIT"), linesOf("PLEASE WAIT", fit("PLEASE WAIT", 1200f, 150f)))
    }

    @Test
    fun aWordIsNeverBroken() {
        val fit = fit("CONGRATULATIONS", 100f, 1000f)
        assertEquals(1, fit.lines.size)
    }

    @Test
    fun shortLinesFillTheWidthToo() {
        val fit = fit("PLEASE WAIT", 400f, 900f)
        assertTrue(fit.lines[1].size > fit.lines[0].size)
    }

    @Test
    fun aLineWithRoomToTheSidesGetsWiderLetters() {
        assertTrue(fit("TAXI!", 1000f, 300f).lines.single().width > NORMAL_WIDTH)
        assertEquals(
            NORMAL_WIDTH,
            fit("TAXI!", 1000f, 300f, stretches = false).lines.single().width,
        )
    }
}
