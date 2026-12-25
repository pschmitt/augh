package dev.pschmitt.augh

import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

private val CONTROLS_HEIGHT = 48.dp

/** A sign, held up. [taps] act like a tap on it. */
@Composable
internal fun ShowScreen(
    sign: Sign,
    page: Int,
    settings: ShowSettings,
    window: Window,
    taps: Flow<Unit>,
    turnBackHint: Boolean,
    onPage: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val still = rememberReducedMotion()
    val index = page.coerceIn(sign.pages.indices)
    val shown = sign.pages[index]
    val transition = if (still) TransitionStyle.NONE else sign.transition
    var inverted by rememberSaveable { mutableStateOf(false) }
    var flashes by remember { mutableIntStateOf(0) }
    var flashing by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    var turns by remember { mutableIntStateOf(0) }
    val zoom = remember { Animatable(if (still) 1f else 0.82f) }

    val awake = sign.keepScreenAwake ?: settings.keepScreenAwake
    DisposableEffect(awake) {
        if (awake) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    DisposableEffect(settings.maxBrightness) {
        val before = window.attributes.screenBrightness
        if (settings.maxBrightness) {
            window.attributes = window.attributes.apply { screenBrightness = 1f }
        }
        onDispose { window.attributes = window.attributes.apply { screenBrightness = before } }
    }

    LaunchedEffect(Unit) {
        if (!still) zoom.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        ready = true
    }
    LaunchedEffect(index) { if (ready) turns++ }
    LaunchedEffect(flashes) {
        if (flashes > 0) {
            flashing = true
            delay(180)
            flashing = false
        }
    }

    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            if (!still) zoom.animateTo(0.82f, tween(280, easing = FastOutSlowInEasing))
            onClose()
        }
    }

    fun movePage(delta: Int) {
        val next = pageIndexAfterMove(index, delta, sign.pages.size, settings.loopPages)
        if (next != index && !closing) onPage(next)
    }

    fun tap() {
        when (sign.tapAction) {
            TapAction.OFF -> Unit
            TapAction.INVERT -> inverted = !inverted
            TapAction.FLASH -> flashes++
            TapAction.SOUND -> scope.launch { playTapSound(context) }
            TapAction.NEXT_PAGE -> movePage(1)
        }
    }

    // Not ::tap and ::movePage: references to a local function are equal whatever it has captured,
    // so
    // the first one would stay
    val currentTap by rememberUpdatedState { tap() }
    val currentMove by rememberUpdatedState { delta: Int -> movePage(delta) }
    LaunchedEffect(taps) { taps.collect { currentTap() } }

    PredictiveBackHandler(!closing) { progress ->
        try {
            progress.collect { if (!still) zoom.snapTo(1f - it.progress * 0.12f) }
            close()
        } catch (cancelled: CancellationException) {
            scope.launch { zoom.animateTo(1f) }
            throw cancelled
        }
    }

    val colors = rememberMovingColors(shown.look, inverted, !still)
    val controls = colors.controls(shown.look, inverted)
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    val side =
        maxOf(
            cutout.calculateStartPadding(LayoutDirection.Ltr),
            cutout.calculateEndPadding(LayoutDirection.Ltr),
        )
    Box(Modifier.fillMaxSize().background(colors.background)) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom.value
                    scaleY = zoom.value
                }
                .pointerInput(Unit) {
                    var distance = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { distance = 0f },
                        onHorizontalDrag = { _, amount -> distance += amount },
                        onDragEnd = {
                            if (abs(distance) > 64f) currentMove(if (distance < 0) 1 else -1)
                        },
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = ready && !closing && sign.tapAction != TapAction.OFF,
                    onClickLabel = sign.tapAction.label,
                    onClick = { tap() },
                )
                .semantics {
                    if (sign.pages.size > 1) {
                        customActions =
                            listOf(
                                CustomAccessibilityAction("Next page") { movePage(1).let { true } },
                                CustomAccessibilityAction("Previous page") {
                                    movePage(-1).let { true }
                                },
                            )
                    }
                }
        ) {
            val spin = rememberSpin(transition, sign.transitionSpeed, turns)
            AnimatedContent(
                index,
                Modifier.fillMaxSize().graphicsLayer { rotationZ = spin },
                transitionSpec = {
                    pageTransition(
                        if (ready) transition else TransitionStyle.NONE,
                        sign.transitionSpeed,
                        if (targetState >= initialState) 1 else -1,
                    )
                },
                label = "page",
            ) { at ->
                SignFace(
                    sign.pages[at.coerceIn(sign.pages.indices)],
                    PaddingValues(
                        start = side.coerceAtLeast(18.dp),
                        end = side.coerceAtLeast(18.dp),
                        top = cutout.calculateTopPadding().coerceAtLeast(12.dp),
                        bottom = cutout.calculateBottomPadding() + CONTROLS_HEIGHT + 4.dp,
                    ),
                    Modifier.fillMaxSize(),
                    inverted,
                    !still,
                )
            }
            if (turns > 0) {
                PageTransitionOverlay(
                    transition,
                    turns,
                    if (inverted) shown.look.background.color else shown.look.foreground.color,
                    sign.transitionSpeed,
                )
            }
            if (flashing) {
                Box(
                    Modifier.fillMaxSize()
                        .background(shown.look.foreground.color.copy(alpha = 0.82f))
                )
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(
                    start = side.coerceAtLeast(18.dp),
                    end = side.coerceAtLeast(6.dp),
                    bottom = cutout.calculateBottomPadding(),
                )
                .height(CONTROLS_HEIGHT),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                if (turnBackHint) {
                    Text(
                        "Turn the phone back to edit",
                        color = controls,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                    )
                }
            }
            if (sign.pages.size > 1) PageDots(index, sign.pages.size, controls)
            Box(Modifier.weight(1f), Alignment.CenterEnd) {
                TextButton(
                    { close() },
                    Modifier.height(48.dp),
                    enabled = !closing,
                    colors =
                        ButtonDefaults.textButtonColors(
                            contentColor = controls,
                            disabledContentColor = controls,
                        ),
                ) {
                    Symbol(R.drawable.ic_close, Modifier.padding(end = 6.dp))
                    Text("Close", fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PageDots(index: Int, count: Int, color: Color) {
    val label = "Page ${index + 1} of $count"
    if (count > 12) {
        Text(
            "${index + 1} / $count",
            Modifier.clearAndSetSemantics { contentDescription = label },
            color,
            fontWeight = FontWeight.Bold,
        )
        return
    }
    Row(
        Modifier.clearAndSetSemantics { contentDescription = label },
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        repeat(count) {
            Box(
                Modifier.height(8.dp)
                    .then(if (it == index) Modifier.width(26.dp) else Modifier.size(8.dp))
                    .background(if (it == index) color else color.copy(alpha = 0.45f), CircleShape)
            )
        }
    }
}
