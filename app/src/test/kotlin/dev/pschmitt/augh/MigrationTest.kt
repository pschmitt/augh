package dev.pschmitt.augh

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Preferences as AUGH! up to 1.0.1 wrote them. */
class MigrationTest {
    private val old =
        mapOf<String, Any?>(
            "pages" to """["PLEASE WAIT","BACK IN 5\nMINUTES","","👏 \"ok\""]""",
            "selectedPage" to 1,
            "font" to "MONO",
            "foreground" to "LEMON",
            "background" to "PLUM",
            "animation" to "BLINK_BACKGROUND",
            "transition" to "CHECKERBOARD",
            "tapAction" to "NEXT_PAGE",
            "speed" to 0.4f,
            "blinkRateHz" to 3.2f,
            "blinkIntensity" to 0.6f,
            "keepScreenAwake" to false,
            "maxBrightnessWhenPresenting" to true,
            "loopPages" to true,
            "highIntensityMode" to true,
            "recentTexts" to """["HELLO","TAXI!"]""",
            "sendErrorReports" to false,
        )

    @Test
    fun theOldDeckBecomesTheFirstSign() {
        val library = libraryFromOldPreferences(old)
        val sign = library.signs.single()
        assertEquals(
            listOf("PLEASE WAIT", "BACK IN 5\nMINUTES", "", "👏 \"ok\""),
            sign.pages.map { it.text },
        )
        val look =
            Look(
                font = FontChoice.MONO,
                foreground = Palette.LEMON,
                background = Palette.PLUM,
                animation = AnimationStyle.BLINK_BACKGROUND,
                speed = 0.4f,
                blinkRateHz = 3.2f,
                blinkIntensity = 0.6f,
            )
        assertTrue(sign.pages.all { it.look == look })
        assertEquals(1, sign.selected)
        assertEquals(TransitionStyle.CHECKERBOARD, sign.transition)
        assertEquals(0.4f, sign.transitionSpeed)
        assertEquals(TapAction.NEXT_PAGE, sign.tapAction)
        assertEquals(sign, library.current)
        assertEquals(listOf("HELLO", "TAXI!"), library.recentTexts)
        assertEquals(
            ShowSettings(
                keepScreenAwake = false,
                maxBrightness = true,
                loopPages = true,
                highIntensity = true,
            ),
            library.settings,
        )
        assertEquals(library, libraryFromJson(library.toJson()))
    }

    @Test
    fun aFreshInstallStartsWithNothing() {
        assertEquals(Library(), libraryFromOldPreferences(emptyMap()))
        // Only the crash report setting was ever touched
        assertEquals(Library(), libraryFromOldPreferences(mapOf("sendErrorReports" to true)))
    }

    @Test
    fun settingsMoveEvenWithoutADeck() {
        val library = libraryFromOldPreferences(mapOf("loopPages" to true, "pages" to "[]"))
        assertNull(library.current)
        assertTrue(library.settings.loopPages)
    }

    @Test
    fun brokenValuesDoNotTakeTheRestWithThem() {
        val broken =
            old +
                mapOf(
                    "selectedPage" to 99,
                    "font" to "COMIC",
                    "speed" to "fast",
                    "recentTexts" to "not json",
                )
        val library = libraryFromOldPreferences(broken)
        val sign = library.signs.single()
        assertEquals(4, sign.pages.size)
        assertEquals(3, sign.selected)
        assertEquals(FontChoice.SANS, sign.page.look.font)
        assertEquals(Palette.PLUM, sign.page.look.background)
        assertEquals(1f, sign.page.look.speed)
        assertEquals(emptyList<String>(), library.recentTexts)
    }

    @Test
    fun aStrobeKeptFromHighIntensityModeIsNotForgotten() {
        val strobe = old + mapOf("animation" to "STROBE", "highIntensityMode" to false)
        val look = libraryFromOldPreferences(strobe).signs.single().page.look
        assertEquals(AnimationStyle.STROBE, look.animation)
        assertEquals(AnimationStyle.BLINK, look.limited(false).animation)
    }
}
