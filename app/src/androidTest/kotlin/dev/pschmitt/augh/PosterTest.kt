package dev.pschmitt.augh

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The text field has to break and place the lines like the sign, or the cursor is elsewhere. */
@RunWith(AndroidJUnit4::class)
class PosterTest {
    private val density = Density(1f)
    private val resolver =
        createFontFamilyResolver(InstrumentationRegistry.getInstrumentation().targetContext)
    private val measurer = TextMeasurer(resolver, density, LayoutDirection.Ltr, 0)

    @Test
    fun theTextFieldHasTheLinesOfTheSign() {
        val texts =
            listOf(
                "TAXI!",
                "PLEASE WAIT",
                "PLEASE WAIT see",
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
            val fitter = SignFitter(resolver, font)
            for (text in texts) {
                for ((width, height) in listOf(1000 to 1200, 2200 to 900, 240 to 130)) {
                    val fit = fitter.fit(text, width.toFloat(), height.toFloat())
                    val field =
                        measurer.measure(
                            fitter.styled(text, fit, density),
                            EXACT_WIDTHS,
                            constraints =
                                Constraints(
                                    maxWidth = fitter.fieldWidth(text, fit, width.toFloat())
                                ),
                        )
                    val name = "$font '$text' in $width x $height"
                    assertEquals(name, fit.lines.size, field.lineCount)
                    assertEquals(name, fit.height, field.size.height.toFloat(), height * 0.04f)
                }
            }
        }
    }
}
