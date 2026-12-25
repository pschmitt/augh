package dev.pschmitt.augh

import android.util.LruCache
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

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
 * The height of a line relative to its font size. Lines of capitals sit closest together. A line
 * cannot be lower than its font says, which is what [natural] is; the bundled font says 0.84.
 */
internal fun leadingOf(font: FontChoice, text: String, natural: Float): Float {
    val capitalsOnly = text.none { it.isLowerCase() || it in "gjpqy,;()[]{}|@$" || it in 'À'..'ß' }
    val wanted = if (font.stretches) if (capitalsOnly) 0.84f else 1.02f else 0f
    return maxOf(wanted, natural)
}

/** Fits signs and remembers what it measured. */
internal class SignFitter(private val measurer: TextMeasurer, private val font: FontChoice) {
    private val sizes = LruCache<Pair<String, Float>, IntSize>(800)
    private val fits = LruCache<Triple<String, Float, Float>, SignFit>(24)

    fun fit(text: String, maxWidth: Float, maxHeight: Float): SignFit {
        val key = Triple(text, maxWidth, maxHeight)
        fits.get(key)?.let {
            return it
        }
        var fit =
            fitSign(
                text = text,
                maxWidth = maxWidth,
                maxHeight = maxHeight,
                stretches = font.stretches,
                measure = { line, width -> sizeOf(line, width).width.toFloat() },
                leading = {
                    leadingOf(font, it, sizeOf(it, NORMAL_WIDTH).height / REFERENCE_SIZE)
                },
            )
        // Letters are not exactly as wide in every size and next to every other letter. Android
        // must
        // not break a line of its own because of that
        repeat(8) {
            if (breaksNowhereElse(text, fit, maxWidth)) return@repeat
            fit = fit.scaled(0.98f)
        }
        return fit.also { fits.put(key, it) }
    }

    private fun breaksNowhereElse(text: String, fit: SignFit, maxWidth: Float): Boolean {
        val constraints = Constraints(maxWidth = maxWidth.toInt().coerceAtLeast(1))
        val drawn =
            measurer.measure(
                styled(text, fit, Density(1f)),
                EXACT_WIDTHS,
                constraints = constraints,
            )
        return drawn.lineCount <= fit.lines.size
    }

    private fun sizeOf(text: String, fontWidth: Float): IntSize {
        val key = text to fontWidth
        return sizes.get(key)
            ?: measurer
                .measure(
                    text,
                    signStyle(font, fontWidth).copy(fontSize = REFERENCE_SIZE.sp),
                    softWrap = false,
                    maxLines = 1,
                )
                .size
                .also { sizes.put(key, it) }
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
    return remember(resolver, font) {
        // Its own density: one sp is one pixel, whatever font size the phone is set to
        SignFitter(TextMeasurer(resolver, Density(1f), LayoutDirection.Ltr, 0), font)
    }
}

/** Signs always fill their space: the font size set in Android has no say in them. */
@Composable
private fun PlainDensity(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalDensity provides Density(LocalDensity.current.density),
        content = content,
    )
}

internal val VerticalPosition.alignment: Alignment
    get() =
        when (this) {
            VerticalPosition.TOP -> Alignment.TopCenter
            VerticalPosition.MIDDLE -> Alignment.Center
            VerticalPosition.BOTTOM -> Alignment.BottomCenter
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
    PlainDensity {
        BoxWithConstraints(modifier, contentAlignment = position.alignment) {
            val fitter = rememberSignFitter(font)
            val density = LocalDensity.current
            val maxWidth = constraints.maxWidth.toFloat()
            val maxHeight = constraints.maxHeight.toFloat()
            val styled =
                remember(text, fitter, density, maxWidth, maxHeight) {
                    fitter.styled(text, fitter.fit(text, maxWidth, maxHeight), density)
                }
            BasicText(
                styled,
                modifier =
                    Modifier.fillMaxWidth().clearAndSetSemantics {
                        this.text = AnnotatedString(text)
                    },
                style = EXACT_WIDTHS.copy(color = color, textAlign = align),
            )
        }
    }
}

/** The same sign, being written. */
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
        BoxWithConstraints(modifier, contentAlignment = position.alignment) {
            val fitter = rememberSignFitter(font)
            val density = LocalDensity.current
            val maxWidth = constraints.maxWidth.toFloat()
            val maxHeight = constraints.maxHeight.toFloat()
            val empty =
                remember(fitter, maxWidth, maxHeight) {
                    fitter.fit(placeholder, maxWidth, maxHeight)
                }
            val fitted =
                remember(fitter, density, maxWidth, maxHeight) {
                    VisualTransformation { written ->
                        val text = written.text
                        if (text.isEmpty()) TransformedText(written, OffsetMapping.Identity)
                        else {
                            val styled =
                                fitter.styled(text, fitter.fit(text, maxWidth, maxHeight), density)
                            TransformedText(
                                styled,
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
                    fieldModifier.fillMaxWidth().semantics {
                        contentDescription = "Words on the sign"
                    },
                textStyle =
                    with(density) {
                        signStyle(font, empty.lines.first().width)
                            .copy(
                                color = color,
                                textAlign = TextAlign.Center,
                                fontSize = empty.lines.first().size.toSp(),
                                lineHeight = empty.lines.first().lineHeight.toSp(),
                            )
                    },
                keyboardOptions =
                    KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                cursorBrush = SolidColor(color),
                visualTransformation = fitted,
                interactionSource = interactionSource,
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.Center) {
                        if (value.text.isEmpty()) {
                            Poster(
                                placeholder,
                                font,
                                color,
                                Modifier.fillMaxWidth().alpha(0.4f).clearAndSetSemantics {},
                            )
                        }
                        field()
                    }
                },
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
    PlainDensity {
        BoxWithConstraints(modifier.clipToBounds()) {
            val resolver = LocalFontFamilyResolver.current
            val density = LocalDensity.current
            val line = remember(text) { text.replace('\n', ' ').trim() }
            val width = constraints.maxWidth.toFloat()
            val height = constraints.maxHeight.toFloat()
            val size = minOf(height * 0.96f / if (font.stretches) 0.84f else 1.2f, width * 0.46f)
            val layout =
                remember(line, font, size, resolver) {
                    TextMeasurer(resolver, Density(1f), LayoutDirection.Ltr, 0)
                        .measure(
                            line,
                            signStyle(font, SCROLLING_WIDTH).copy(fontSize = size.sp),
                            softWrap = false,
                            maxLines = 1,
                        )
                }
            var travelled by remember(layout) { mutableFloatStateOf(width * 0.2f) }
            val round = layout.size.width + size * 0.45f
            LaunchedEffect(layout, speed, width) {
                var last = withFrameNanos { it }
                while (true) {
                    withFrameNanos { now ->
                        travelled =
                            (travelled + (now - last) / 1e9f * width * 0.45f * speed) % round
                        last = now
                    }
                }
            }
            Box(
                Modifier.fillMaxWidth()
                    .fillMaxHeight()
                    .semantics { this.text = AnnotatedString(text) }
                    .drawBehind {
                        val top = (this.size.height - layout.size.height) / 2
                        var left = -travelled
                        while (left < this.size.width) {
                            drawText(layout, color, Offset(left, top))
                            left += round
                        }
                    }
            )
        }
    }
}

private const val SCROLLING_WIDTH = 74f
