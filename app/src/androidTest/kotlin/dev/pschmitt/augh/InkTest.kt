package dev.pschmitt.augh

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.view.ViewGroup.LayoutParams
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val WIDTH = 900
private const val HEIGHT = 1100
private const val MARGIN = 100

/**
 * Letters may reach over the space Android reserves for them: W and V to the sides, Å and g up and
 * down. Signs are drawn here with room around them, to see where the ink really goes.
 */
@RunWith(AndroidJUnit4::class)
class InkTest {
    private data class Case(
        val kind: String,
        val text: String,
        val font: FontChoice,
        val width: Int,
        val height: Int,
    )

    private val texts =
        listOf(
            "PLEASE WAIT see",
            "WAVY",
            "V",
            "TAXI AT 7",
            "JAY fjord",
            "Åre ÜBER ÖL",
            "ÅÅÅ",
            "gypsy jog",
            "W\nÅgy\nV",
            "off (ƒ) fly!",
            "👏👏",
            "👏 Wow",
            "مرحبا",
            "こんにちは",
        )

    @Composable
    private fun Sign(case: Case) {
        when (case.kind) {
            "poster" -> Poster(case.text, case.font, Color.White, Modifier.fillMaxSize())
            "field" ->
                PosterField(
                    value = TextFieldValue(case.text),
                    onValueChange = {},
                    font = case.font,
                    color = Color.White,
                    placeholder = "Say it",
                    position = VerticalPosition.MIDDLE,
                    interactionSource = remember { MutableInteractionSource() },
                    modifier = Modifier.fillMaxSize(),
                )
            else -> ScrollingPoster(case.text, case.font, Color.White, 0f, Modifier.fillMaxSize())
        }
    }

    /** Draws every case and returns the bounds of its ink, relative to the space it was given. */
    private fun inkOf(cases: List<Case>, check: (Case, Rect) -> Unit) {
        var current by mutableStateOf(cases.first())
        lateinit var view: ComposeView
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                view =
                    ComposeView(activity).apply {
                        setContent {
                            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                                Box(Modifier.fillMaxSize().background(Color.Black)) {
                                    key(current) {
                                        Box(
                                            Modifier.align(Alignment.TopStart)
                                                .offset(MARGIN.dp, MARGIN.dp)
                                                .requiredSize(current.width.dp, current.height.dp)
                                        ) {
                                            Sign(current)
                                        }
                                    }
                                }
                            }
                        }
                    }
                activity.setContentView(
                    view,
                    LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
                )
            }
            for (case in cases) {
                scenario.onActivity { current = case }
                val drawn = CountDownLatch(1)
                scenario.onActivity {
                    // Composed in the next frame, and laid out by the end of it
                    view.postOnAnimation {
                        view.postOnAnimation { view.postOnAnimation { drawn.countDown() } }
                    }
                }
                assertTrue(drawn.await(10, TimeUnit.SECONDS))
                scenario.onActivity {
                    val bitmap =
                        Bitmap.createBitmap(
                            case.width + 2 * MARGIN,
                            case.height + 2 * MARGIN,
                            Bitmap.Config.ARGB_8888,
                        )
                    view.draw(Canvas(bitmap))
                    check(case, inkIn(bitmap).apply { offset(-MARGIN, -MARGIN) })
                    bitmap.recycle()
                }
            }
        }
    }

    private fun inkIn(bitmap: Bitmap): Rect {
        val row = IntArray(bitmap.width)
        val ink = Rect(bitmap.width, bitmap.height, -1, -1)
        for (y in 0 until bitmap.height) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            for (x in row.indices) {
                val bright = maxOf(row[x] shr 16 and 255, row[x] shr 8 and 255, row[x] and 255)
                if (bright > 40) ink.union(Rect(x, y, x + 1, y + 1))
            }
        }
        return ink
    }

    private fun cases(vararg kinds: String) = kinds.flatMap { kind ->
        FontChoice.entries.flatMap { font ->
            texts.flatMap { text ->
                listOf(WIDTH to HEIGHT, WIDTH to 380, 260 to 150).map { (width, height) ->
                    Case(kind, text, font, width, height)
                }
            }
        }
    }

    private fun report(problems: List<String>) =
        assertTrue(
            "${problems.size} wrong:\n" + problems.take(30).joinToString("\n"),
            problems.isEmpty(),
        )

    @Test
    fun noLetterIsCutOffAndTheInkIsInTheMiddle() {
        val problems = mutableListOf<String>()
        inkOf(cases("poster", "field")) { case, ink ->
            val right = case.width - ink.right
            val bottom = case.height - ink.bottom
            val touches = ink.left < 1 || ink.top < 1 || right < 1 || bottom < 1
            val offCentre =
                abs(ink.left - right) > 3 + case.width / 50 ||
                    abs(ink.top - bottom) > 3 + case.height / 50
            if (touches || offCentre) {
                problems += "$case: gaps ${ink.left} ${ink.top} $right $bottom"
            }
        }
        report(problems)
    }

    @Test
    fun aScrollingSignIsNotCutOffAboveOrBelow() {
        val problems = mutableListOf<String>()
        inkOf(cases("scrolling")) { case, ink ->
            val bottom = case.height - ink.bottom
            if (ink.top < 1 || bottom < 1) problems += "$case: gaps ${ink.top} $bottom"
        }
        report(problems)
    }
}
