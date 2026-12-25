package dev.pschmitt.augh

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

internal fun pageIndexAfterMove(index: Int, delta: Int, pageCount: Int, loop: Boolean): Int {
    if (pageCount <= 0) return 0
    val target = index + delta
    return if (loop) Math.floorMod(target, pageCount) else target.coerceIn(0, pageCount - 1)
}

private val AnimationStyle.flashes: Boolean
    get() =
        this == AnimationStyle.BLINK ||
            this == AnimationStyle.BLINK_BACKGROUND ||
            this == AnimationStyle.STROBE

internal fun pulseDurationMillis(look: Look, refreshRateHz: Float): Int {
    val durationMillis =
        if (look.animation.flashes) {
            500f / look.blinkRateHz.coerceAtMost(refreshRateHz / 2f).coerceAtLeast(MIN_BLINK_RATE)
        } else if (look.speed <= MIN_SPEED) 0f else 220f / look.speed
    return durationMillis.roundToInt().coerceAtLeast(50)
}

private fun motionDurationMillis(baseDuration: Int, speed: Float): Int =
    if (speed <= MIN_SPEED) 0 else (baseDuration / speed).toInt().coerceAtLeast(60)

@Composable
internal fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    fun scale(name: String) = Settings.Global.getFloat(resolver, name, 1f)
    return scale(Settings.Global.ANIMATOR_DURATION_SCALE) == 0f ||
        scale(Settings.Global.TRANSITION_ANIMATION_SCALE) == 0f
}

/** Goes from 0 to 1 and back, in the rhythm of [look]. Stays 0 when it does not blink or invert. */
@Composable
private fun rememberPulse(look: Look): Float {
    val moves =
        look.animation.flashes ||
            (look.animation == AnimationStyle.INVERT && look.speed > MIN_SPEED)
    if (!moves) return 0f
    val refreshRateHz = LocalView.current.display?.refreshRate?.takeIf { it > 0f } ?: 60f
    val duration = pulseDurationMillis(look, refreshRateHz)
    return key(duration) {
        val pulse by
            rememberInfiniteTransition(label = "sign")
                .animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(duration), RepeatMode.Reverse),
                    label = "sign-pulse",
                )
        pulse
    }
}

/** The colours of a page at this moment of its motion. */
internal data class MovingColors(val foreground: Color, val background: Color, val alpha: Float) {
    /** For the controls beside the words, which must not vanish while the background flashes. */
    fun controls(look: Look, inverted: Boolean): Color {
        val words = if (inverted) look.background.color else look.foreground.color
        val behind = if (inverted) look.foreground.color else look.background.color
        fun distance(color: Color) =
            kotlin.math.abs(color.red - background.red) +
                kotlin.math.abs(color.green - background.green) +
                kotlin.math.abs(color.blue - background.blue)
        return if (distance(words) >= distance(behind)) words else behind
    }
}

@Composable
internal fun rememberMovingColors(look: Look, inverted: Boolean, moves: Boolean): MovingColors {
    val foreground = if (inverted) look.background.color else look.foreground.color
    val background = if (inverted) look.foreground.color else look.background.color
    if (!moves) return MovingColors(foreground, background, 1f)
    val pulse = rememberPulse(look)
    val animation = look.animation
    return MovingColors(
        foreground =
            if (animation == AnimationStyle.INVERT) lerp(foreground, background, pulse)
            else foreground,
        background =
            when (animation) {
                AnimationStyle.BLINK_BACKGROUND,
                AnimationStyle.STROBE,
                AnimationStyle.INVERT -> lerp(background, foreground, pulse)
                else -> background
            },
        alpha =
            if (animation == AnimationStyle.BLINK || animation == AnimationStyle.STROBE) {
                (1f - pulse * look.blinkIntensity * 0.94f).coerceIn(0.04f, 1f)
            } else 1f,
    )
}

/** A page as others see it: its colours up to the edges, its words inside [padding]. */
@Composable
internal fun SignFace(
    page: Page,
    padding: PaddingValues,
    modifier: Modifier = Modifier,
    inverted: Boolean = false,
    moves: Boolean = true,
) {
    val look = page.look
    val colors = rememberMovingColors(look, inverted, moves)
    Box(modifier.background(colors.background), contentAlignment = Alignment.Center) {
        val text = page.text.ifBlank { BLANK_SIGN }
        val words = Modifier.fillMaxSize().alpha(colors.alpha)
        if (moves && look.animation == AnimationStyle.SCROLL && look.speed > MIN_SPEED) {
            ScrollingPoster(
                text,
                look.font,
                colors.foreground,
                look.speed,
                words.padding(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding(),
                ),
            )
        } else {
            Poster(
                text,
                look.font,
                colors.foreground,
                words.padding(padding),
                position = look.position,
            )
        }
    }
}

internal fun pageTransition(
    style: TransitionStyle,
    speed: Float,
    direction: Int,
): ContentTransform {
    fun <T> time(base: Int) = tween<T>(motionDurationMillis(base, speed))
    val enter =
        when (style) {
            TransitionStyle.NONE -> fadeIn(tween(0))
            TransitionStyle.FADE -> fadeIn(time(260))
            TransitionStyle.WIPE ->
                slideInHorizontally(time(300)) { it * direction } + fadeIn(time(300))
            TransitionStyle.BLINDS -> scaleIn(time(320), initialScale = 0.82f) + fadeIn(time(320))
            TransitionStyle.CHECKERBOARD ->
                scaleIn(time(360), initialScale = 1.18f) + fadeIn(time(360))
            TransitionStyle.SPIN -> scaleIn(time(360), initialScale = 0.45f) + fadeIn(time(360))
        }
    val exit =
        when (style) {
            TransitionStyle.NONE -> fadeOut(tween(0))
            TransitionStyle.FADE -> fadeOut(time(260))
            TransitionStyle.WIPE ->
                slideOutHorizontally(time(300)) { -it * direction } + fadeOut(time(300))
            TransitionStyle.BLINDS -> fadeOut(time(320))
            TransitionStyle.CHECKERBOARD ->
                scaleOut(time(360), targetScale = 1.18f) + fadeOut(time(360))
            TransitionStyle.SPIN -> scaleOut(time(360), targetScale = 0.45f) + fadeOut(time(360))
        }
    return ContentTransform(enter, exit, sizeTransform = SizeTransform(clip = false))
}

/** The turn of a page that spins in. [trigger] starts it, except for the first value. */
@Composable
internal fun rememberSpin(style: TransitionStyle, speed: Float, trigger: Int): Float {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger > 0 && style == TransitionStyle.SPIN) {
            rotation.snapTo(360f)
            rotation.animateTo(0f, tween(motionDurationMillis(360, speed)))
        } else rotation.snapTo(0f)
    }
    return rotation.value
}

/** The blinds or the checkerboard over a page that comes in. */
@Composable
internal fun PageTransitionOverlay(
    style: TransitionStyle,
    trigger: Int,
    color: Color,
    speed: Float,
) {
    if (style != TransitionStyle.BLINDS && style != TransitionStyle.CHECKERBOARD) return
    val progress = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        progress.snapTo(1f)
        val base = if (style == TransitionStyle.BLINDS) 320 else 360
        progress.animateTo(0f, tween(motionDurationMillis(base, speed)))
    }
    Canvas(Modifier.fillMaxSize()) {
        val left = progress.value
        if (left <= 0f) return@Canvas
        if (style == TransitionStyle.BLINDS) {
            val blind = size.height / 10f
            for (index in 0 until 10 step 2) {
                drawRect(
                    color.copy(alpha = left * 0.94f),
                    Offset(0f, index * blind),
                    Size(size.width, blind * left),
                )
            }
        } else {
            val cell = 56f
            for (row in 0..(size.height / cell).toInt()) {
                for (column in 0..(size.width / cell).toInt()) {
                    if ((row + column) % 2 == 0) {
                        drawRect(
                            color.copy(alpha = left * 0.9f),
                            Offset(column * cell, row * cell),
                            Size(cell, cell),
                        )
                    }
                }
            }
        }
    }
}

internal suspend fun playTapSound(context: Context) {
    val audioManager = context.getSystemService(AudioManager::class.java)
    if (audioManager?.ringerMode == AudioManager.RINGER_MODE_SILENT) return
    val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 70)
    try {
        tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 120)
        delay(180)
    } finally {
        tone.release()
    }
}
