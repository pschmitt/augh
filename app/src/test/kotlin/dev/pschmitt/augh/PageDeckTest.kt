package dev.pschmitt.augh

import org.junit.Assert.assertEquals
import org.junit.Test

class PageDeckTest {
    private val deck = PageDeck(listOf("a", "b", "c", "d"), 1)

    @Test
    fun movingKeepsTheSelectionOnItsPage() {
        for (from in 0..3) {
            for (to in 0..3) {
                for (selected in 0..3) {
                    val moved = deck.copy(selected = selected).move(from, to)
                    assertEquals(deck.pages[from], moved.pages[to])
                    assertEquals(deck.pages[selected], moved.pages[moved.selected])
                }
            }
        }
    }

    @Test
    fun movingOutsideTheDeckChangesNothing() {
        assertEquals(deck, deck.move(0, -1))
        assertEquals(deck, deck.move(3, 4))
    }

    @Test
    fun deletingAndRestoringBringsThePageBack() {
        for (index in 0..3) {
            val restored = deck.delete(index).restore(index, deck.pages[index])
            assertEquals(deck.pages, restored.pages)
            assertEquals(index, restored.selected)
        }
    }

    @Test
    fun deletingKeepsTheSelectionOnItsPage() {
        assertEquals(PageDeck(listOf("b", "c", "d"), 0), deck.delete(0))
        assertEquals(PageDeck(listOf("a", "b", "c"), 1), deck.delete(3))
        assertEquals(PageDeck(listOf("a", "b", "c"), 2), deck.copy(selected = 3).delete(3))
    }

    @Test
    fun theLastPageStays() {
        val one = PageDeck(listOf("a"), 0)
        assertEquals(one, one.delete(0))
    }

    @Test
    fun restoringIntoAShorterDeckAppends() {
        assertEquals(PageDeck(listOf("a", "x"), 1), PageDeck(listOf("a"), 0).restore(3, "x"))
    }

    @Test
    fun aDraggedPagePassesSeveralOthersInOneGo() {
        val widths = listOf(200, 100, 100, 100)
        assertEquals(PageDrag(0, 50f), settleDrag(0, 50f, widths, 10f))
        assertEquals(PageDrag(1, -50f), settleDrag(0, 60f, widths, 10f))
        assertEquals(PageDrag(3, 0f), settleDrag(0, 330f, widths, 10f))
        assertEquals(PageDrag(0, 0f), settleDrag(3, -430f, widths, 10f))
    }

    @Test
    fun aDraggedPageStopsAtTheEnds() {
        val widths = listOf(100, 100)
        assertEquals(PageDrag(1, 390f), settleDrag(0, 500f, widths, 10f))
        assertEquals(PageDrag(0, -500f), settleDrag(0, -500f, widths, 10f))
    }
}
