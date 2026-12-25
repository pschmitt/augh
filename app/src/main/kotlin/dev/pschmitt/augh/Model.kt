package dev.pschmitt.augh

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import kotlin.math.pow

internal enum class AnimationStyle(val label: String, val description: String, val icon: Int) {
    STATIC("Still", "Clean and calm", R.drawable.ic_static),
    SCROLL("Scroll", "Keep it moving", R.drawable.ic_scroll),
    BLINK("Blink", "Only the words", R.drawable.ic_blink),
    BLINK_BACKGROUND("Flash", "Behind the words", R.drawable.ic_background),
    INVERT("Invert", "Swap the colours", R.drawable.ic_invert),
    STROBE("Strobe", "Words and background", R.drawable.ic_strobe),
}

internal enum class TransitionStyle(val label: String, val description: String, val icon: Int) {
    NONE("None", "No drama", R.drawable.ic_none),
    FADE("Fade", "A tasteful entrance", R.drawable.ic_fade),
    WIPE("Wipe", "Corporate presentation energy", R.drawable.ic_wipe),
    BLINDS("Blinds", "You paid for PowerPoint", R.drawable.ic_blinds),
    CHECKERBOARD("Checkerboard", "Absolutely cursed", R.drawable.ic_checkerboard),
    SPIN("Spin", "Please stop the spinning", R.drawable.ic_spin),
}

internal enum class TapAction(val label: String, val description: String, val icon: Int) {
    OFF("Nothing", "Taps do nothing", R.drawable.ic_off),
    INVERT("Invert", "Swap text and background", R.drawable.ic_invert),
    FLASH("Flash", "A tiny attention grab", R.drawable.ic_flash),
    SOUND("Sound", "A tiny device-safe beep", R.drawable.ic_sound),
    NEXT_PAGE("Next page", "Go on to the next page", R.drawable.ic_next),
}

internal enum class FontChoice(val label: String) {
    /** The bundled Archivo, which can also grow wider or narrower. */
    SANS("Modern"),
    DISPLAY("Display"),
    SERIF("Editorial"),
    MONO("Mono");

    val stretches: Boolean
        get() = this == SANS

    /** The system font behind the choices that are not bundled. */
    val systemFamily: FontFamily
        get() =
            when (this) {
                SANS -> FontFamily.SansSerif
                DISPLAY -> FontFamily.Cursive
                SERIF -> FontFamily.Serif
                MONO -> FontFamily.Monospace
            }
}

/** Where the words sit when they leave room above or below. */
internal enum class VerticalPosition(val label: String, val icon: Int) {
    TOP("Top", R.drawable.ic_align_top),
    MIDDLE("Middle", R.drawable.ic_center_vertical),
    BOTTOM("Bottom", R.drawable.ic_align_bottom),
}

internal enum class Palette(val label: String, val argb: Long) {
    INK("Ink", 0xFF17131D),
    CREAM("Cream", 0xFFFFF7E9),
    RED("Red", 0xFFE63946),
    PEACH("Peach", 0xFFFFB38A),
    PLUM("Plum", 0xFF6C2E70),
    LILAC("Lilac", 0xFFC9B6FF),
    MINT("Mint", 0xFFA8E6CF),
    SKY("Sky", 0xFF9ED9FF),
    LEMON("Lemon", 0xFFFFE27A),
    WHITE("White", 0xFFFFFFFF);

    val color: Color
        get() = Color(argb)

    private val luminance: Double
        get() {
            fun channel(shift: Int): Double {
                val value = ((argb shr shift) and 0xFF) / 255.0
                return if (value <= 0.03928) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
        }

    val isLight: Boolean
        get() = luminance > 0.36

    fun contrastWith(other: Palette): Double {
        val lighter = maxOf(luminance, other.luminance)
        val darker = minOf(luminance, other.luminance)
        return (lighter + 0.05) / (darker + 0.05)
    }
}

/** Colours that read well together, from across a street. */
internal data class ColorPair(val background: Palette, val foreground: Palette) {
    val label: String
        get() = "${foreground.label} on ${background.label.lowercase()}"
}

internal val COLOR_PAIRS =
    listOf(
        ColorPair(Palette.RED, Palette.CREAM),
        ColorPair(Palette.LEMON, Palette.INK),
        ColorPair(Palette.MINT, Palette.INK),
        ColorPair(Palette.SKY, Palette.INK),
        ColorPair(Palette.LILAC, Palette.INK),
        ColorPair(Palette.PLUM, Palette.LEMON),
        ColorPair(Palette.INK, Palette.PEACH),
        ColorPair(Palette.CREAM, Palette.RED),
    )

internal const val MIN_SPEED = 0f
internal const val NORMAL_MAX_SPEED = 1f
internal const val HIGH_INTENSITY_MAX_SPEED = 4f
internal const val MIN_BLINK_RATE = 0.5f
internal const val NORMAL_MAX_BLINK_RATE = 4f
internal const val HIGH_INTENSITY_MAX_BLINK_RATE = 10f
internal const val MIN_BLINK_INTENSITY = 0.2f

/** What is shown for a page without any words. */
internal const val BLANK_SIGN = "AUGH!"

internal data class Look(
    val font: FontChoice = FontChoice.SANS,
    val position: VerticalPosition = VerticalPosition.MIDDLE,
    val foreground: Palette = Palette.CREAM,
    val background: Palette = Palette.RED,
    val animation: AnimationStyle = AnimationStyle.STATIC,
    val speed: Float = 1f,
    val blinkRateHz: Float = 2f,
    val blinkIntensity: Float = 0.92f,
) {
    fun with(pair: ColorPair) = copy(foreground = pair.foreground, background = pair.background)

    val pair: ColorPair
        get() = ColorPair(background, foreground)

    /**
     * This look as it may be shown: without high-intensity mode there is no full strobe and nothing
     * goes faster than normal. The saved look keeps what was chosen.
     */
    fun limited(highIntensity: Boolean): Look =
        copy(
            animation =
                if (!highIntensity && animation == AnimationStyle.STROBE) AnimationStyle.BLINK
                else animation,
            speed = speed.coerceIn(MIN_SPEED, maxSpeed(highIntensity)),
            blinkRateHz = blinkRateHz.coerceIn(MIN_BLINK_RATE, maxBlinkRate(highIntensity)),
            blinkIntensity = blinkIntensity.coerceIn(MIN_BLINK_INTENSITY, 1f),
        )
}

internal fun maxSpeed(highIntensity: Boolean) =
    if (highIntensity) HIGH_INTENSITY_MAX_SPEED else NORMAL_MAX_SPEED

internal fun maxBlinkRate(highIntensity: Boolean) =
    if (highIntensity) HIGH_INTENSITY_MAX_BLINK_RATE else NORMAL_MAX_BLINK_RATE

internal data class Page(val text: String, val look: Look = Look())

/** One saved sign: its pages, and what holds for all of them. */
internal data class Sign(
    val id: Long,
    val pages: List<Page>,
    val selected: Int = 0,
    val transition: TransitionStyle = TransitionStyle.NONE,
    val transitionSpeed: Float = 1f,
    val tapAction: TapAction = TapAction.OFF,
    /** Set by an intent for this one showing; null follows the settings. */
    val keepScreenAwake: Boolean? = null,
) {
    init {
        require(pages.isNotEmpty()) { "a sign has at least one page" }
    }

    val page: Page
        get() = pages[selected.coerceIn(pages.indices)]

    val isBlank: Boolean
        get() = pages.all { it.text.isBlank() }

    val deck: PageDeck<Page>
        get() = PageDeck(pages, selected.coerceIn(pages.indices))

    fun withDeck(deck: PageDeck<Page>) = copy(pages = deck.pages, selected = deck.selected)

    fun withPage(change: (Page) -> Page) =
        copy(
            pages =
                pages.mapIndexed { index, page -> if (index == selected) change(page) else page }
        )

    fun withLook(change: (Look) -> Look) = withPage { it.copy(look = change(it.look)) }

    fun limited(highIntensity: Boolean) =
        copy(
            pages = pages.map { it.copy(look = it.look.limited(highIntensity)) },
            transitionSpeed = transitionSpeed.coerceIn(MIN_SPEED, maxSpeed(highIntensity)),
        )
}

internal data class ShowSettings(
    val keepScreenAwake: Boolean = true,
    val maxBrightness: Boolean = false,
    val loopPages: Boolean = false,
    val highIntensity: Boolean = false,
)

internal const val MAX_RECENT_TEXTS = 5

/** Everything the user made: the signs in the order the home page lists them, and the settings. */
internal data class Library(
    val signs: List<Sign> = emptyList(),
    /** The sign last edited or shown. Intents that do not bring their own words use it. */
    val currentId: Long? = null,
    val recentTexts: List<String> = emptyList(),
    val settings: ShowSettings = ShowSettings(),
) {
    val current: Sign?
        get() = sign(currentId) ?: signs.firstOrNull()

    fun sign(id: Long?): Sign? = signs.firstOrNull { it.id == id }

    val nextId: Long
        get() = (signs.maxOfOrNull { it.id } ?: 0L) + 1

    fun update(id: Long, change: (Sign) -> Sign) =
        copy(signs = signs.map { if (it.id == id) change(it) else it })

    /** A sign that comes back from being deleted gets a new id if its old one is taken by now. */
    fun add(sign: Sign, at: Int = 0): Library {
        val added = if (sign(sign.id) == null) sign else sign.copy(id = nextId)
        return copy(signs = signs.toMutableList().apply { add(at.coerceIn(0, size), added) })
    }

    fun remove(id: Long) = copy(signs = signs.filterNot { it.id == id })

    /** The sign goes [delta] places down the home page, or up when negative. */
    fun move(id: Long, delta: Int): Library {
        val from = signs.indexOfFirst { it.id == id }
        val to = from + delta
        if (from < 0 || to !in signs.indices) return this
        return copy(signs = signs.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun rememberText(text: String): Library {
        val clean = text.trim()
        if (clean.isEmpty()) return this
        return copy(
            recentTexts =
                (listOf(clean) + recentTexts.filterNot { it == clean }).take(MAX_RECENT_TEXTS)
        )
    }

    /** Colours for a new sign that differ from the ones on top of the pile. */
    fun freshPair(): ColorPair {
        val nearby = signs.take(COLOR_PAIRS.size - 1).map { it.pages.first().look.pair }
        return COLOR_PAIRS.firstOrNull { it !in nearby } ?: COLOR_PAIRS.first()
    }
}
