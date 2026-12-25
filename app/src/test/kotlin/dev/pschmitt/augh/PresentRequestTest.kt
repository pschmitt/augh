package dev.pschmitt.augh

import org.junit.Assert.assertEquals
import org.junit.Test

class PresentRequestTest {
    private val look = Look(font = FontChoice.SERIF, background = Palette.SKY)
    private val saved =
        Sign(
            id = 5,
            pages = listOf(Page("one"), Page("two", look)),
            selected = 1,
            tapAction = TapAction.FLASH,
        )

    @Test
    fun newWordsTakeTheSavedLook() {
        val shown = PresentRequest(pages = listOf("a", "b")).applyTo(saved)
        assertEquals(listOf(Page("a", look), Page("b", look)), shown.pages)
        assertEquals(0, shown.selected)
        assertEquals(TapAction.FLASH, shown.tapAction)
    }

    @Test
    fun withoutWordsTheSavedPagesAreShown() {
        val shown = PresentRequest(foreground = Palette.RED, speed = 0.5f).applyTo(saved)
        assertEquals(listOf("one", "two"), shown.pages.map { it.text })
        assertEquals(listOf(Palette.RED, Palette.RED), shown.pages.map { it.look.foreground })
        assertEquals(Palette.SKY, shown.pages[1].look.background)
        assertEquals(0.5f, shown.transitionSpeed)
    }

    @Test
    fun withoutAnythingSavedOrAskedForThereStillIsASign() {
        assertEquals(BLANK_SIGN, PresentRequest().applyTo(null).page.text)
        assertEquals(BLANK_SIGN, PresentRequest(pages = emptyList()).applyTo(saved).page.text)
    }

    @Test
    fun namesAreReadInAnyCase() {
        assertEquals(Palette.RED, enumNamed<Palette>("red"))
        assertEquals(TapAction.NEXT_PAGE, enumNamed<TapAction>("Next_Page"))
        assertEquals(null, enumNamed<Palette>("ultraviolet"))
    }
}
