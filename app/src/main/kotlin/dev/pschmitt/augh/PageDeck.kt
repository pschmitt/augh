package dev.pschmitt.augh

/** The pages of a sign and which one the editor shows. */
internal data class PageDeck<T>(val pages: List<T>, val selected: Int) {

    /** The page at [from] goes to [to]; the selection stays on the page it was on. */
    fun move(from: Int, to: Int): PageDeck<T> {
        if (from !in pages.indices || to !in pages.indices || from == to) return this
        val moved = pages.toMutableList().apply { add(to, removeAt(from)) }
        val nowSelected =
            when {
                selected == from -> to
                from < to && selected in from + 1..to -> selected - 1
                from > to && selected in to until from -> selected + 1
                else -> selected
            }
        return PageDeck(moved, nowSelected)
    }

    /** Without the page at [index]. The last page stays: a sign has at least one. */
    fun delete(index: Int): PageDeck<T> {
        if (pages.size <= 1 || index !in pages.indices) return this
        val left = pages.filterIndexed { page, _ -> page != index }
        val nowSelected = if (selected > index) selected - 1 else selected
        return PageDeck(left, nowSelected.coerceIn(left.indices))
    }

    /**
     * Puts a deleted page back where it was, as far as the deck still reaches there, and shows it.
     */
    fun restore(index: Int, page: T): PageDeck<T> {
        val at = index.coerceIn(0, pages.size)
        return PageDeck(pages.toMutableList().apply { add(at, page) }, at)
    }
}

/** Where a dragged page is: its place in the row and how far it is from there, in pixels. */
internal data class PageDrag(val index: Int, val distance: Float)

/**
 * The place a page dragged [distance] pixels away from [index] belongs to. It changes places with a
 * neighbour once it is over half of it; [widths] are the chips' widths in the order shown, [gap]
 * the space between them.
 */
internal fun settleDrag(index: Int, distance: Float, widths: List<Int>, gap: Float): PageDrag {
    var at = index
    var rest = distance
    val order = widths.toMutableList()
    while (at < order.lastIndex && rest > (order[at + 1] + gap) / 2) {
        rest -= order[at + 1] + gap
        order.add(at + 1, order.removeAt(at))
        at++
    }
    while (at > 0 && at <= order.lastIndex && rest < -(order[at - 1] + gap) / 2) {
        rest += order[at - 1] + gap
        order.add(at - 1, order.removeAt(at))
        at--
    }
    return PageDrag(at, rest)
}
