package dev.pschmitt.augh

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** What [SignFitter] works out has to be what Android then draws. */
@RunWith(AndroidJUnit4::class)
class PosterTest {
    private val density = Density(1f)
    private val measurer =
        TextMeasurer(
            createFontFamilyResolver(InstrumentationRegistry.getInstrumentation().targetContext),
            density,
            LayoutDirection.Ltr,
            0,
        )

    @Test
    fun signsAreDrawnTheWayTheyWereFitted() {
        val texts =
            listOf(
                "TAXI!",
                "PLEASE WAIT",
                "one sec…",
                "Größe\njagen, ÄRGER",
                "👏👏👏",
                "👏 THANKS a lot",
                "ends with a break\n",
                "a  b   c ",
                "こんにちは 世界",
                "مرحبا بالعالم",
                "Would the owner of the blue bike please come to the front desk",
            )
        for (font in FontChoice.entries) {
            val fitter = SignFitter(measurer, font)
            for (text in texts) {
                for ((width, height) in listOf(1000 to 1200, 2200 to 900, 240 to 130)) {
                    val fit = fitter.fit(text, width.toFloat(), height.toFloat())
                    val drawn =
                        measurer.measure(
                            fitter.styled(text, fit, density),
                            EXACT_WIDTHS,
                            constraints = Constraints(maxWidth = width),
                        )
                    val name = "$font '$text' in $width x $height"
                    assertEquals(name, fit.lines.size, drawn.lineCount)
                    assertTrue("$name is ${drawn.size}", drawn.size.height <= height * 1.03f)
                    assertEquals(name, fit.height, drawn.size.height.toFloat(), height * 0.04f)
                }
            }
        }
    }
}
