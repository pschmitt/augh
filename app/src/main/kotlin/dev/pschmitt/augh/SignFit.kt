package dev.pschmitt.augh

import kotlin.math.abs
import kotlin.math.floor

/** The width axis of the bundled font, in percent of its normal width. */
internal const val NARROWEST = 62f
internal const val NORMAL_WIDTH = 100f
internal const val WIDEST = 125f

/** The font size [fitSign] measures in. */
internal const val REFERENCE_SIZE = 200f

private const val WIDTH_STEP = 3f

/** How much bigger than the smallest line a short line may get. */
private const val MAX_LINE_RATIO = 1.5f

/** Leaves a little air at the edges: letters are not exactly as wide in every size. */
private const val SAFETY = 0.985f

/** The same for small signs, where rounding to whole pixels counts for more. */
private const val SAFETY_PIXELS = 2f

private fun inside(space: Float) = (space * SAFETY - SAFETY_PIXELS).coerceAtLeast(1f)

/** One line of a fitted sign: its place in the text, its font size and its font width. */
internal data class FitLine(
    val start: Int,
    /** Where its words end. The space or line break after them, if any, is at [end]. */
    val end: Int,
    val size: Float,
    val width: Float,
    val lineHeight: Float,
)

/**
 * The lines, one under the other, are higher than what is seen of them: [above] is how far below
 * the top of the first line its ink begins, [below] how far above the end of the last line its ink
 * ends. Both are negative when letters reach out of their line.
 */
internal data class SignFit(val lines: List<FitLine>, val above: Float, val below: Float) {
    val height: Float
        get() = lines.sumOf { it.lineHeight.toDouble() }.toFloat()

    val inkHeight: Float
        get() = height - above - below
}

/**
 * Sets [text] as large as it goes into [maxWidth] x [maxHeight], like a poster: the lines break
 * where that leaves the biggest letters, and every line is stretched to the full width by its size
 * and, when [stretches], by the width of its letters.
 *
 * [measure] gives the width of the ink of a text at [REFERENCE_SIZE] and a font width; [leading]
 * the height of a line relative to its font size, and [air] how much of it is free above and below
 * the ink.
 */
internal fun fitSign(
    text: String,
    maxWidth: Float,
    maxHeight: Float,
    stretches: Boolean,
    measure: (String, Float) -> Float,
    leading: (String) -> Float,
    air: (String) -> Pair<Float, Float> = { 0f to 0f },
): SignFit {
    val narrow = if (stretches) NARROWEST else NORMAL_WIDTH
    val wide = if (stretches) WIDEST else NORMAL_WIDTH
    val room = inside(maxWidth)

    fun widthOf(start: Int, end: Int, fontWidth: Float) =
        text.substring(start, end).trimEnd().let {
            if (it.isEmpty()) 0f else measure(it, fontWidth) / REFERENCE_SIZE
        }

    val paragraphs = wordsOf(text)
    val wordWidth = paragraphs.flatten().associateWith { widthOf(it.first, it.last + 1, narrow) }
    val space = measure("n n", narrow).minus(measure("nn", narrow)) / REFERENCE_SIZE

    fun sizesOf(widths: List<Float>, lines: List<IntRange>): List<Float> {
        val full = widths.map { if (it <= 0f) Float.MAX_VALUE else room / it }
        val smallest = full.min().let { if (it == Float.MAX_VALUE) maxHeight else it }
        val sizes = full.map { minOf(it, smallest * MAX_LINE_RATIO) }
        val height =
            sizes.zip(lines) { size, line -> size * leading(text.substring(line)) }.sum() -
                sizes.first() * air(text.substring(lines.first())).first -
                sizes.last() * air(text.substring(lines.last())).second
        val high = inside(maxHeight)
        val shrink = if (height > high) high / height else 1f
        return sizes.map { it * shrink }
    }

    fun score(lines: List<IntRange>): Float {
        val widths = lines.map { line ->
            val words =
                paragraphs.flatten().filter { it.first >= line.first && it.last <= line.last }
            words.sumOf { wordWidth.getValue(it).toDouble() }.toFloat() +
                space * (words.size - 1).coerceAtLeast(0)
        }
        val sizes = sizesOf(widths, lines)
        // The area the letters can cover, counting that narrow lines can be widened
        val area =
            sizes.indices.sumOf {
                (sizes[it] * minOf(room, widths[it] * sizes[it] * wide / narrow)).toDouble()
            }
        return (area * kotlin.math.sqrt(sizes.min().toDouble())).toFloat()
    }

    val longestWord = wordWidth.values.maxOrNull() ?: 0f
    val everything = wordWidth.values.sum() + space * wordWidth.size
    val steps = if (wordWidth.size > 60) 16 else 32
    val candidates =
        (0..steps)
            .map { step ->
                val limit = longestWord + (everything - longestWord) * step * step / (steps * steps)
                breakLines(paragraphs, wordWidth, space, limit + 0.0001f)
            }
            .distinct()
    val lines = if (candidates.size == 1) candidates.first() else candidates.maxBy(::score)

    val sizes = sizesOf(lines.map { widthOf(it.first, it.last + 1, narrow) }, lines)
    val fitted = lines.mapIndexed { index, line ->
        val end = line.last + 1
        var size = sizes[index]
        var width = narrow
        if (stretches && !line.isEmpty()) {
            width = widthFilling(room / size) { widthOf(line.first, end, it) }
            val taken = widthOf(line.first, end, width) * size
            if (taken > room) size *= room / taken
        }
        FitLine(line.first, end, size, width, size * leading(text.substring(line)))
    }
    return SignFit(
        fitted,
        above = fitted.first().size * air(text.substring(lines.first())).first,
        below = fitted.last().size * air(text.substring(lines.last())).second,
    )
}

/** The words of each paragraph, as places in [text]. Extra spaces belong to the word before. */
private fun wordsOf(text: String): List<List<IntRange>> {
    val paragraphs = mutableListOf<List<IntRange>>()
    var start = 0
    while (true) {
        val end = text.indexOf('\n', start).let { if (it < 0) text.length else it }
        val words = mutableListOf<IntRange>()
        var from = start
        for (at in start until end) {
            val lastSpace = text[at] == ' ' && at + 1 < end && text[at + 1] != ' '
            if (lastSpace && text.substring(from, at).isNotBlank()) {
                words += from until at
                from = at + 1
            }
        }
        // An empty paragraph still is a line of its own
        words += from until end
        paragraphs += words
        if (end == text.length) return paragraphs
        start = end + 1
    }
}

private fun breakLines(
    paragraphs: List<List<IntRange>>,
    widths: Map<IntRange, Float>,
    space: Float,
    limit: Float,
): List<IntRange> = paragraphs.flatMap { words ->
    val lines = mutableListOf(words.first())
    var taken = widths.getValue(words.first())
    for (word in words.drop(1)) {
        val width = widths.getValue(word)
        if (taken + space + width <= limit) {
            lines[lines.lastIndex] = lines.last().first..word.last
            taken += space + width
        } else {
            lines += word
            taken = width
        }
    }
    lines
}

/** The font width at which a line is [target] wide, or as near as the font gets. */
private fun widthFilling(target: Float, measured: (Float) -> Float): Float {
    val normal = measured(NORMAL_WIDTH)
    val (from, to) = if (target < normal) NARROWEST to NORMAL_WIDTH else NORMAL_WIDTH to WIDEST
    val low = measured(from)
    val high = measured(to)
    if (abs(high - low) < 0.0001f) return NORMAL_WIDTH
    val exact = (from + (target - low) / (high - low) * (to - from)).coerceIn(NARROWEST, WIDEST)
    // In steps: every width is a font of its own in memory
    return NARROWEST + floor((exact - NARROWEST) / WIDTH_STEP) * WIDTH_STEP
}
