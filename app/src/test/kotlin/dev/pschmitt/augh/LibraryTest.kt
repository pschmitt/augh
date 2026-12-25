package dev.pschmitt.augh

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryTest {
    private fun sign(id: Long, vararg texts: String) = Sign(id, texts.map { Page(it) })

    private val library = Library(listOf(sign(3, "c"), sign(1, "a"), sign(2, "b")), currentId = 1)

    private val rich =
        Library(
            signs =
                listOf(
                    Sign(
                        id = 7,
                        pages =
                            listOf(
                                Page(
                                    "ÄTSCH \"quoted\"\n👏",
                                    Look(
                                        font = FontChoice.MONO,
                                        position = VerticalPosition.BOTTOM,
                                        foreground = Palette.LEMON,
                                        background = Palette.PLUM,
                                        animation = AnimationStyle.STROBE,
                                        speed = 2.25f,
                                        blinkRateHz = 7.3f,
                                        blinkIntensity = 0.41f,
                                    ),
                                ),
                                Page(""),
                            ),
                        selected = 1,
                        transition = TransitionStyle.SPIN,
                        transitionSpeed = 0.35f,
                        tapAction = TapAction.SOUND,
                    )
                ),
            currentId = 7,
            recentTexts = listOf("one", "two"),
            settings =
                ShowSettings(
                    keepScreenAwake = false,
                    maxBrightness = true,
                    loopPages = true,
                    highIntensity = true,
                ),
        )

    @Test
    fun everythingSurvivesBeingSaved() {
        assertEquals(rich, libraryFromJson(rich.toJson()))
        assertEquals(Library(), libraryFromJson(Library().toJson()))
        val borrowed = rich.signs.first().copy(keepScreenAwake = false)
        assertEquals(borrowed, signFromJson(borrowed.toJsonObject()))
    }

    @Test
    fun valuesFromALaterVersionFallBackToTheDefault() {
        val json = rich.toJson().replace("\"SPIN\"", "\"TORNADO\"").replace("\"PLUM\"", "\"NEON\"")
        val sign = libraryFromJson(json).signs.single()
        assertEquals(TransitionStyle.NONE, sign.transition)
        assertEquals(Look().background, sign.pages.first().look.background)
        assertEquals("ÄTSCH \"quoted\"\n👏", sign.pages.first().text)
    }

    @Test
    fun signsMoveUpAndDownAndStopAtTheEnds() {
        assertEquals(listOf(1L, 3L, 2L), library.move(1, -1).signs.map { it.id })
        assertEquals(listOf(3L, 2L, 1L), library.move(1, 1).signs.map { it.id })
        assertEquals(library, library.move(3, -1))
        assertEquals(library, library.move(2, 1))
        assertEquals(library, library.move(99, 1))
    }

    @Test
    fun aDeletedSignComesBackWhereItWas() {
        val deleted = library.remove(1)
        assertEquals(listOf(3L, 2L), deleted.signs.map { it.id })
        assertEquals(3L, deleted.current?.id)
        assertEquals(library, deleted.add(library.sign(1)!!, 1))
    }

    @Test
    fun aDeletedSignDoesNotReplaceANewerOneWithItsId() {
        val last = library.signs.first()
        val newer = library.remove(3).let { it.add(sign(it.nextId, "new")) }
        assertEquals(3L, newer.signs.first().id)
        val restored = newer.add(last, 0)
        assertEquals(listOf("c", "new", "a", "b"), restored.signs.map { it.page.text })
        assertEquals(4, restored.signs.map { it.id }.toSet().size)
    }

    @Test
    fun recentTextsAreUniqueNewestFirstAndFew() {
        val texts = listOf("a", "b", " a ", "", "c", "d", "e", "f")
        val recent = texts.fold(Library()) { library, text -> library.rememberText(text) }
        assertEquals(listOf("f", "e", "d", "c", "a"), recent.recentTexts)
    }

    @Test
    fun changingALookChangesOnlyTheSelectedPage() {
        val sign = sign(1, "a", "b", "c").copy(selected = 1)
        val changed = sign.withLook { it.copy(font = FontChoice.SERIF) }
        assertEquals(
            listOf(FontChoice.SANS, FontChoice.SERIF, FontChoice.SANS),
            changed.pages.map { it.look.font },
        )
    }

    @Test
    fun strobeAndHighSpeedNeedHighIntensityMode() {
        val look = Look(animation = AnimationStyle.STROBE, speed = 4f, blinkRateHz = 10f)
        assertEquals(look, look.limited(true))
        val limited = look.limited(false)
        assertEquals(AnimationStyle.BLINK, limited.animation)
        assertEquals(1f, limited.speed)
        assertEquals(4f, limited.blinkRateHz)
    }

    @Test
    fun everyOfferedPairIsReadable() {
        COLOR_PAIRS.forEach {
            assertTrue(it.label, it.foreground.contrastWith(it.background) >= 3.0)
        }
        assertEquals(21.0, blackOnWhite(), 3.5)
        assertEquals(1.0, Palette.RED.contrastWith(Palette.RED), 0.0001)
    }

    private fun blackOnWhite() = Palette.INK.contrastWith(Palette.WHITE)

    @Test
    fun aNewSignGetsColoursThatAreNotOnTopOfThePile() {
        assertEquals(COLOR_PAIRS.first(), Library().freshPair())
        val pile = Library(listOf(Sign(1, listOf(Page("x", Look().with(COLOR_PAIRS[0]))))))
        assertEquals(COLOR_PAIRS[1], pile.freshPair())
    }

    @Test
    fun withoutAnySignThereIsNoCurrentOne() {
        assertNull(Library().current)
        assertEquals(1L, library.current?.id)
    }
}
