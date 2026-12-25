package dev.pschmitt.augh

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.util.LruCache
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Without it, small letters are rounded to whole pixels and a line no longer fits. */
internal val EXACT_WIDTHS = TextStyle(textMotion = TextMotion.Animated)

private fun signStyle(font: FontChoice, width: Float) =
    TextStyle(
        fontFamily = signFamily(font, width),
        fontWeight = if (font.stretches) FontWeight.Black else FontWeight.Bold,
        letterSpacing = if (font.stretches) (-0.01).em else TextUnit.Unspecified,
        textMotion = TextMotion.Animated,
    )

/**
 * One line of text at [REFERENCE_SIZE]. The ink of its letters does not end where Android says that
 * the text does: a W reaches over it to the sides, an Å upwards and a g downwards. [left] and
 * [right] are counted from where the text begins, [top] and [bottom] away from the baseline.
 */
internal class LineInk(
    val advance: Float,
    val left: Float,
    val right: Float,
    val top: Float,
    val bottom: Float,
    val height: Float,
    val baseline: Float,
)

/**
 * The height of a line relative to its font size. Lines of capitals sit closest together. A line
 * cannot be lower than its font says; the bundled font says 0.84. Letters that would reach out of
 * their line, into the one above or below, make it higher.
 */
internal fun leadingOf(font: FontChoice, text: String, ink: LineInk): Float {
    val capitalsOnly = text.none { it.isLowerCase() || it in "gjpqy,;()[]{}|@$" || it > '~' }
    val natural = ink.height / REFERENCE_SIZE
    val wanted = if (font.stretches) if (capitalsOnly) 0.84f else 1.02f else 0f
    val out = maxOf(ink.top - ink.baseline, ink.bottom - (ink.height - ink.baseline))
    return maxOf(wanted, natural, natural + 2 * out / REFERENCE_SIZE + 0.04f)
}

/** Where the baseline is in a line of this height: Android puts what is added around the text. */
private fun baselineOf(ink: LineInk, leading: Float) =
    ink.baseline / REFERENCE_SIZE + (leading - ink.height / REFERENCE_SIZE) / 2

/** A line of a sign and where to draw it. */
internal class PlacedLine(val layout: TextLayoutResult, val at: Offset)

/** Fits signs and remembers what it measured. */
internal class SignFitter(private val resolver: FontFamily.Resolver, private val font: FontChoice) {
    // Its own density: one sp is one pixel, whatever font size the phone is set to
    private val measurer = TextMeasurer(resolver, Density(1f), LayoutDirection.Ltr, 0)
    private val inks = LruCache<Pair<String, Float>, LineInk>(800)
    private val fits = LruCache<Triple<String, Float, Float>, SignFit>(24)

    fun fit(text: String, maxWidth: Float, maxHeight: Float): SignFit {
        val key = Triple(text, maxWidth, maxHeight)
        fits.get(key)?.let {
            return it
        }
        return fitSign(
                text = text,
                maxWidth = maxWidth,
                maxHeight = maxHeight,
                stretches = font.stretches,
                measure = { line, width -> inkOf(line, width).run { right - left } },
                leading = ::leading,
                air = { line ->
                    val ink = inkOf(line, NORMAL_WIDTH)
                    val leading = leading(line)
                    val baseline = baselineOf(ink, leading)
                    baseline - ink.top / REFERENCE_SIZE to
                        leading - baseline - ink.bottom / REFERENCE_SIZE
                },
            )
            .also { fits.put(key, it) }
    }

    private fun leading(line: String) = leadingOf(font, line, inkOf(line, NORMAL_WIDTH))

    fun layoutOf(line: String, fontWidth: Float, size: Float) =
        measurer.measure(
            line,
            signStyle(font, fontWidth).copy(fontSize = size.sp),
            overflow = TextOverflow.Visible,
            softWrap = false,
            maxLines = 1,
        )

    fun inkOf(line: String, fontWidth: Float): LineInk {
        val key = line to fontWidth
        inks.get(key)?.let {
            return it
        }
        val layout = layoutOf(line, fontWidth, REFERENCE_SIZE)
        val style = signStyle(font, fontWidth)
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                typeface =
                    resolver.resolve(style.fontFamily, style.fontWeight ?: FontWeight.Normal).value
                        as? Typeface
                textSize = REFERENCE_SIZE
                if (style.letterSpacing.isEm) letterSpacing = style.letterSpacing.value
            }
        val bounds = Rect().also { paint.getTextBounds(line, 0, line.length, it) }
        // Nothing to see, but room for a letter: it is where the cursor is
        if (bounds.isEmpty) bounds.set(0, (-0.7f * REFERENCE_SIZE).toInt(), 0, 0)
        return LineInk(
                advance = layout.size.width.toFloat(),
                left = bounds.left.toFloat(),
                right = bounds.right.toFloat(),
                top = -bounds.top.toFloat(),
                bottom = bounds.bottom.toFloat(),
                height = layout.size.height.toFloat(),
                baseline = layout.firstBaseline,
            )
            .also { inks.put(key, it) }
    }

    /** Where the first line begins, for the ink to be at [position] in [maxHeight]. */
    fun topOf(fit: SignFit, maxHeight: Float, position: VerticalPosition): Float {
        val free = maxHeight - fit.inkHeight
        val ink =
            when (position) {
                VerticalPosition.TOP -> 0f
                VerticalPosition.MIDDLE -> free / 2
                VerticalPosition.BOTTOM -> free
            }
        return ink - fit.above
    }

    /** The lines of [text], each by itself, placed by their ink. */
    fun place(
        text: String,
        maxWidth: Float,
        maxHeight: Float,
        align: TextAlign,
        position: VerticalPosition,
    ): List<PlacedLine> {
        val fit = fit(text, maxWidth, maxHeight)
        var top = topOf(fit, maxHeight, position)
        return fit.lines.mapNotNull { line ->
            val words = text.substring(line.start, line.end)
            val leading = line.lineHeight / line.size
            val baseline = top + line.size * baselineOf(inkOf(words, NORMAL_WIDTH), leading)
            top += line.lineHeight
            if (words.isBlank()) return@mapNotNull null
            val seen = words.trimEnd()
            val ink = inkOf(seen, line.width)
            val scale = line.size / REFERENCE_SIZE
            val free = maxWidth - (ink.right - ink.left) * scale
            val left = if (align == TextAlign.Start) 0f else free / 2
            val layout = layoutOf(seen, line.width, line.size)
            PlacedLine(layout, Offset(left - ink.left * scale, baseline - layout.firstBaseline))
        }
    }

    /** How wide the text field has to be for Android not to break any of the lines. */
    fun fieldWidth(text: String, fit: SignFit, maxWidth: Float): Int {
        val widest =
            fit.lines.maxOf {
                inkOf(text.substring(it.start, it.end), it.width).advance * it.size / REFERENCE_SIZE
            }
        return ceil(maxOf(maxWidth, widest * 1.03f + 4)).toInt()
    }

    /**
     * [text] with every line of [fit] in its own size. Each line is a paragraph, and no character
     * is added or taken away, so places in the text stay what they are. Only behind a line break at
     * the very end follows one more, as an empty paragraph would not be shown.
     */
    fun styled(text: String, fit: SignFit, density: Density): AnnotatedString {
        val shown =
            StringBuilder(text).apply {
                // A line break would add a line to the paragraph it ends; a space there is not seen
                fit.lines.forEach { if (it.end < text.length) setCharAt(it.end, ' ') }
                if (fit.lines.last().start == text.length) append(' ')
            }
        val spans = mutableListOf<AnnotatedString.Range<SpanStyle>>()
        val paragraphs = mutableListOf<AnnotatedString.Range<ParagraphStyle>>()
        fit.lines.forEachIndexed { index, line ->
            val end = if (index == fit.lines.lastIndex) shown.length else line.end + 1
            with(density) {
                spans +=
                    AnnotatedString.Range(
                        signStyle(font, line.width).toSpanStyle().copy(fontSize = line.size.toSp()),
                        line.start,
                        end,
                    )
                paragraphs +=
                    AnnotatedString.Range(
                        ParagraphStyle(
                            lineHeight = line.lineHeight.toSp(),
                            lineHeightStyle =
                                LineHeightStyle(
                                    LineHeightStyle.Alignment.Center,
                                    LineHeightStyle.Trim.None,
                                ),
                        ),
                        line.start,
                        end,
                    )
            }
        }
        return AnnotatedString(shown.toString(), spans, paragraphs)
    }
}

@Composable
internal fun rememberSignFitter(font: FontChoice): SignFitter {
    val resolver = LocalFontFamilyResolver.current
    return remember(resolver, font) { SignFitter(resolver, font) }
}

/** Signs always fill their space: the font size set in Android has no say in them. */
@Composable
private fun PlainDensity(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalDensity provides Density(LocalDensity.current.density),
        content = content,
    )
}

/** [text] as large as it fits, in the middle of the space there is. */
@Composable
internal fun Poster(
    text: String,
    font: FontChoice,
    color: Color,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Center,
    position: VerticalPosition = VerticalPosition.MIDDLE,
) {
    val fitter = rememberSignFitter(font)
    Spacer(
        modifier
            .fillMaxSize()
            .clearAndSetSemantics { this.text = AnnotatedString(text) }
            // Drawn, not laid out as text: that would cut off what reaches out of its line
            .drawWithCache {
                val lines = fitter.place(text, size.width, size.height, align, position)
                onDrawBehind { lines.forEach { drawText(it.layout, color, it.at) } }
            }
    )
}

/**
 * The same sign, being written. The text field only shows the cursor and what is selected, as
 * Android cuts off letters at its edges; the words are those of [Poster].
 */
@Composable
internal fun PosterField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    font: FontChoice,
    color: Color,
    placeholder: String,
    position: VerticalPosition,
    interactionSource: MutableInteractionSource,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
) {
    PlainDensity {
        BoxWithConstraints(modifier) {
            val fitter = rememberSignFitter(font)
            val density = LocalDensity.current
            val maxWidth = constraints.maxWidth.toFloat()
            val maxHeight = constraints.maxHeight.toFloat()
            val written = value.text.ifEmpty { placeholder }
            val fit =
                remember(written, fitter, maxWidth, maxHeight) {
                    fitter.fit(written, maxWidth, maxHeight)
                }
            val first = fit.lines.first()
            val fitted =
                remember(fitter, density, maxWidth, maxHeight) {
                    VisualTransformation { plain ->
                        val text = plain.text
                        if (text.isEmpty()) TransformedText(plain, OffsetMapping.Identity)
                        else {
                            TransformedText(
                                fitter.styled(text, fitter.fit(text, maxWidth, maxHeight), density),
                                object : OffsetMapping {
                                    override fun originalToTransformed(offset: Int) = offset

                                    override fun transformedToOriginal(offset: Int) =
                                        offset.coerceAtMost(text.length)
                                },
                            )
                        }
                    }
                }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier =
                    Modifier.layout { measurable, limits ->
                            val field =
                                measurable.measure(
                                    Constraints.fixedWidth(
                                        fitter.fieldWidth(written, fit, maxWidth)
                                    )
                                )
                            val top =
                                if (value.text.isEmpty()) (maxHeight - field.height) / 2
                                else fitter.topOf(fit, maxHeight, position)
                            layout(limits.maxWidth, limits.maxHeight) {
                                field.place((limits.maxWidth - field.width) / 2, top.roundToInt())
                            }
                        }
                        .then(fieldModifier)
                        .semantics { contentDescription = "Words on the sign" },
                textStyle =
                    with(density) {
                        signStyle(font, first.width)
                            .copy(
                                color = Color.Transparent,
                                textAlign = TextAlign.Center,
                                fontSize = first.size.toSp(),
                                lineHeight = first.lineHeight.toSp(),
                            )
                    },
                keyboardOptions =
                    KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                cursorBrush = SolidColor(color),
                visualTransformation = fitted,
                interactionSource = interactionSource,
            )
            // On top, for a selection to be behind the letters. It takes no touches
            Poster(
                written,
                font,
                color,
                Modifier.fillMaxSize()
                    .alpha(if (value.text.isEmpty()) 0.4f else 1f)
                    .clearAndSetSemantics {},
                position = position,
            )
        }
    }
}

/** One line of [text], big, running past from right to left without an end. */
@Composable
internal fun ScrollingPoster(
    text: String,
    font: FontChoice,
    color: Color,
    speed: Float,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.clipToBounds()) {
        val fitter = rememberSignFitter(font)
        val line = remember(text) { text.replace('\n', ' ').trim() }
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val ink = remember(line, fitter) { fitter.inkOf(line, SCROLLING_WIDTH) }
        val lineHeight =
            maxOf(if (font.stretches) 0.84f else 1.2f, (ink.top + ink.bottom) / REFERENCE_SIZE)
        val size = minOf(height * 0.96f / lineHeight, width * 0.46f)
        val layout = remember(line, fitter, size) { fitter.layoutOf(line, SCROLLING_WIDTH, size) }
        var travelled by remember(layout) { mutableFloatStateOf(width * 0.2f) }
        val round = layout.size.width + size * 0.45f
        LaunchedEffect(layout, speed, width) {
            var last = withFrameNanos { it }
            while (true) {
                withFrameNanos { now ->
                    travelled = (travelled + (now - last) / 1e9f * width * 0.45f * speed) % round
                    last = now
                }
            }
        }
        Box(
            Modifier.fillMaxSize()
                .semantics { this.text = AnnotatedString(text) }
                .drawBehind {
                    val baseline =
                        this.size.height / 2 + (ink.top - ink.bottom) / 2 * size / REFERENCE_SIZE
                    var left = -travelled
                    // One more than is needed: its first letter can reach out to the left
                    while (left < this.size.width + size) {
                        drawText(layout, color, Offset(left, baseline - layout.firstBaseline))
                        left += round
                    }
                }
        )
    }
}

private const val SCROLLING_WIDTH = 74f
