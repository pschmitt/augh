package dev.pschmitt.augh

import android.content.Intent

/** Public action and extra names for controlling AUGH! from another Android app. */
object AughIntents {
    const val ACTION_PRESENT = "dev.pschmitt.augh.action.PRESENT"
    const val ACTION_NEXT_PAGE = "dev.pschmitt.augh.action.NEXT_PAGE"
    const val ACTION_PREVIOUS_PAGE = "dev.pschmitt.augh.action.PREVIOUS_PAGE"
    const val ACTION_TRIGGER_ACTION = "dev.pschmitt.augh.action.TRIGGER_ACTION"

    const val EXTRA_TEXT = "dev.pschmitt.augh.extra.TEXT"
    const val EXTRA_PAGES = "dev.pschmitt.augh.extra.PAGES"
    const val EXTRA_FONT = "dev.pschmitt.augh.extra.FONT"
    const val EXTRA_FOREGROUND = "dev.pschmitt.augh.extra.FOREGROUND"
    const val EXTRA_BACKGROUND = "dev.pschmitt.augh.extra.BACKGROUND"
    const val EXTRA_ANIMATION = "dev.pschmitt.augh.extra.ANIMATION"
    const val EXTRA_SPEED = "dev.pschmitt.augh.extra.SPEED"
    const val EXTRA_BLINK_INTENSITY = "dev.pschmitt.augh.extra.BLINK_INTENSITY"
    const val EXTRA_TRANSITION = "dev.pschmitt.augh.extra.TRANSITION"
    const val EXTRA_TAP_ACTION = "dev.pschmitt.augh.extra.TAP_ACTION"
    const val EXTRA_KEEP_SCREEN_AWAKE = "dev.pschmitt.augh.extra.KEEP_SCREEN_AWAKE"
}

/** What a `PRESENT` intent asks for. Null means: as in the app. */
internal data class PresentRequest(
    val pages: List<String>? = null,
    val font: FontChoice? = null,
    val foreground: Palette? = null,
    val background: Palette? = null,
    val animation: AnimationStyle? = null,
    val speed: Float? = null,
    val blinkIntensity: Float? = null,
    val transition: TransitionStyle? = null,
    val tapAction: TapAction? = null,
    val keepScreenAwake: Boolean? = null,
) {
    /** [current] with the pages and the look asked for. New words take the look of its page. */
    fun applyTo(current: Sign?): Sign {
        val base = current ?: Sign(id = 0, pages = listOf(Page(BLANK_SIGN)))
        val basePages =
            pages
                ?.map { Page(it, base.page.look) }
                ?.ifEmpty { listOf(Page(BLANK_SIGN, base.page.look)) } ?: base.pages
        return base.copy(
            selected = 0,
            pages =
                basePages.map { page ->
                    val look = page.look
                    page.copy(
                        look =
                            look.copy(
                                font = font ?: look.font,
                                foreground = foreground ?: look.foreground,
                                background = background ?: look.background,
                                animation = animation ?: look.animation,
                                speed = speed ?: look.speed,
                                blinkIntensity = blinkIntensity ?: look.blinkIntensity,
                            )
                    )
                },
            transition = transition ?: base.transition,
            transitionSpeed = speed ?: base.transitionSpeed,
            tapAction = tapAction ?: base.tapAction,
            keepScreenAwake = keepScreenAwake,
        )
    }
}

internal fun Intent.presentRequest() =
    PresentRequest(
        pages =
            getStringArrayListExtra(AughIntents.EXTRA_PAGES)?.toList()
                ?: getStringArrayExtra(AughIntents.EXTRA_PAGES)?.toList()
                ?: (getStringExtra(AughIntents.EXTRA_TEXT) ?: getStringExtra(Intent.EXTRA_TEXT))
                    ?.let(::listOf),
        font = enumNamed(getStringExtra(AughIntents.EXTRA_FONT)),
        foreground = enumNamed(getStringExtra(AughIntents.EXTRA_FOREGROUND)),
        background = enumNamed(getStringExtra(AughIntents.EXTRA_BACKGROUND)),
        animation = enumNamed(getStringExtra(AughIntents.EXTRA_ANIMATION)),
        speed = floatExtra(AughIntents.EXTRA_SPEED),
        blinkIntensity = floatExtra(AughIntents.EXTRA_BLINK_INTENSITY)?.coerceIn(0.2f, 1f),
        transition = enumNamed(getStringExtra(AughIntents.EXTRA_TRANSITION)),
        tapAction = enumNamed(getStringExtra(AughIntents.EXTRA_TAP_ACTION)),
        keepScreenAwake =
            if (hasExtra(AughIntents.EXTRA_KEEP_SCREEN_AWAKE)) {
                getBooleanExtra(AughIntents.EXTRA_KEEP_SCREEN_AWAKE, true)
            } else null,
    )

private fun Intent.floatExtra(name: String): Float? =
    if (hasExtra(name)) getFloatExtra(name, Float.NaN).takeUnless { it.isNaN() } else null
