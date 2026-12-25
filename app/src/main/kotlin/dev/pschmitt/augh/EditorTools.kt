package dev.pschmitt.augh

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private typealias SignChange = ((Sign) -> Sign) -> Unit

/** Below this, words are hard to read from a distance. */
private const val READABLE_CONTRAST = 3.0

/** The pairs as small round buttons, for beside the keyboard. */
@Composable
internal fun PairDots(look: Look, onChange: SignChange, modifier: Modifier = Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()).selectableGroup()) {
        COLOR_PAIRS.forEach { pair ->
            val on = pair == look.pair
            Box(
                Modifier.size(48.dp)
                    .clip(CircleShape)
                    .selectable(on, role = Role.RadioButton) {
                        onChange { sign -> sign.withLook { it.with(pair) } }
                    }
                    .semantics { contentDescription = pair.label }
                    .then(
                        if (on)
                            Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        else Modifier
                    )
                    .padding(5.dp)
                    .background(pair.background.color, CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                Alignment.Center,
            ) {
                Sample("A", pair, 17)
            }
        }
    }
}

@Composable
private fun Sample(text: String, pair: ColorPair, size: Int) {
    Text(
        text,
        color = pair.foreground.color,
        fontFamily = signFamily(FontChoice.SANS, NORMAL_WIDTH),
        fontWeight = FontWeight.Black,
        fontSize = size.sp,
    )
}

@Composable
internal fun ColorTool(look: Look, onChange: SignChange) {
    var more by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(4.dp)) {
        COLOR_PAIRS.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { pair ->
                    val on = pair == look.pair
                    Box(
                        Modifier.weight(1f)
                            .clip(CardShape)
                            .selectable(on, role = Role.RadioButton) {
                                onChange { sign -> sign.withLook { it.with(pair) } }
                            }
                            .semantics { contentDescription = pair.label }
                            .then(
                                if (on)
                                    Modifier.border(
                                        3.dp,
                                        MaterialTheme.colorScheme.onSurface,
                                        CardShape,
                                    )
                                else Modifier
                            )
                            .padding(5.dp)
                            .background(pair.background.color, CardShape)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CardShape)
                            .heightIn(min = 48.dp),
                        Alignment.Center,
                    ) {
                        Sample("Aa", pair, 23)
                    }
                }
            }
        }
    }
    if (look.foreground.contrastWith(look.background) < READABLE_CONTRAST) {
        Row(
            Modifier.fillMaxWidth(),
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.ic_warning),
                null,
                Modifier.size(22.dp),
                MaterialTheme.colorScheme.error,
            )
            Text(
                "These colours are hard to read from a distance.",
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        ToolButton(
            R.drawable.ic_palette,
            if (more) "Fewer colours" else "Mix your own",
            { more = !more },
        )
        ToolButton(
            R.drawable.ic_swap,
            "Swap",
            {
                onChange { sign ->
                    sign.withLook {
                        it.copy(foreground = it.background, background = it.foreground)
                    }
                }
            },
        )
    }
    if (more) {
        Swatches("Words", look.foreground) { color ->
            onChange { sign -> sign.withLook { it.copy(foreground = color) } }
        }
        Swatches("Background", look.background) { color ->
            onChange { sign -> sign.withLook { it.copy(background = color) } }
        }
    }
}

@Composable
private fun ToolButton(icon: Int, label: String, onClick: () -> Unit) {
    TextButton(onClick, Modifier.heightIn(min = 48.dp)) {
        Symbol(icon, Modifier.padding(end = 6.dp))
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Swatches(title: String, selected: Palette, onSelect: (Palette) -> Unit) {
    Column {
        Text(title, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup()) {
            Palette.entries.forEach { color ->
                val on = color == selected
                Box(
                    Modifier.size(48.dp)
                        .clip(CircleShape)
                        .selectable(on, role = Role.RadioButton) { onSelect(color) }
                        .semantics { contentDescription = "$title: ${color.label}" }
                        .padding(5.dp)
                        .background(color.color, CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                    Alignment.Center,
                ) {
                    if (on) {
                        Icon(
                            painterResource(R.drawable.ic_check),
                            null,
                            Modifier.size(22.dp),
                            (if (color.isLight) Palette.INK else Palette.CREAM).color,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LettersTool(look: Look, onChange: SignChange) {
    CardGrid(
        FontChoice.entries,
        look.font,
        { font -> onChange { s -> s.withLook { it.copy(font = font) } } },
    ) { font ->
        Text(
            font.label,
            fontFamily = signFamily(font, NORMAL_WIDTH),
            fontWeight = if (font.stretches) FontWeight.Black else FontWeight.Bold,
            fontSize = 22.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Text("Where the words sit", fontWeight = FontWeight.Bold)
    ChoiceRow(
        VerticalPosition.entries.map { Choice(it, it.label, it.icon) },
        look.position,
        { position -> onChange { sign -> sign.withLook { it.copy(position = position) } } },
    )
}

@Composable
internal fun MotionTool(sign: Sign, highIntensity: Boolean, onChange: SignChange) {
    val look = sign.page.look.limited(highIntensity)
    if (rememberReducedMotion()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Symbol(R.drawable.ic_info)
            Text("Animations are turned off in Android, so signs stay still on this phone.")
        }
    }
    val styles = AnimationStyle.entries.filter { highIntensity || it != AnimationStyle.STROBE }
    CardGrid(
        styles,
        look.animation,
        { style -> onChange { s -> s.withLook { it.copy(animation = style) } } },
    ) { style ->
        Row(Modifier, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Icon(painterResource(style.icon), null, Modifier.size(22.dp))
            Column {
                Text(style.label, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Text(style.description, fontSize = 13.sp, lineHeight = 16.sp)
            }
        }
    }
    when (look.animation) {
        AnimationStyle.STATIC -> Unit
        AnimationStyle.SCROLL,
        AnimationStyle.INVERT ->
            LabelledSlider(
                "Speed",
                "${(look.speed * 100).roundToInt()}%",
                look.speed,
                MIN_SPEED..maxSpeed(highIntensity),
            ) { value ->
                onChange { s -> s.withLook { it.copy(speed = value) } }
            }
        AnimationStyle.BLINK,
        AnimationStyle.BLINK_BACKGROUND,
        AnimationStyle.STROBE -> {
            LabelledSlider(
                "Blinks",
                "%.1f per second".format(look.blinkRateHz),
                look.blinkRateHz,
                MIN_BLINK_RATE..maxBlinkRate(highIntensity),
            ) { value ->
                onChange { s -> s.withLook { it.copy(blinkRateHz = value) } }
            }
            if (look.animation != AnimationStyle.BLINK_BACKGROUND) {
                LabelledSlider(
                    "Strength",
                    "${(look.blinkIntensity * 100).roundToInt()}%",
                    look.blinkIntensity,
                    MIN_BLINK_INTENSITY..1f,
                ) { value ->
                    onChange { s -> s.withLook { it.copy(blinkIntensity = value) } }
                }
            }
        }
    }
    MenuRow(
        R.drawable.ic_tap,
        "When you tap the sign",
        TapAction.entries,
        sign.tapAction,
        { it.label },
        { it.description },
        { it.icon },
    ) { action ->
        onChange { it.copy(tapAction = action) }
    }
    if (sign.pages.size > 1) {
        MenuRow(
            R.drawable.ic_pages,
            "Between pages",
            TransitionStyle.entries,
            sign.transition,
            { it.label },
            { it.description },
            { it.icon },
        ) { transition ->
            onChange { it.copy(transition = transition) }
        }
        if (sign.transition != TransitionStyle.NONE) {
            val speed = sign.limited(highIntensity).transitionSpeed
            LabelledSlider(
                "Page speed",
                "${(speed * 100).roundToInt()}%",
                speed,
                MIN_SPEED..maxSpeed(highIntensity),
            ) { value ->
                onChange { it.copy(transitionSpeed = value) }
            }
        }
    }
}

@Composable
private fun <T> CardGrid(
    values: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    content: @Composable (T) -> Unit,
) {
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) {
        // Side by side, very large letters would be broken in the middle of a word
        val columns = if (LocalDensity.current.fontScale > 1.6f) 1 else 2
        values.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { value ->
                    val on = value == selected
                    val colors = MaterialTheme.colorScheme
                    Surface(
                        Modifier.weight(1f).clip(CardShape).selectable(
                            on,
                            role = Role.RadioButton,
                        ) {
                            onSelect(value)
                        },
                        CardShape,
                        if (on) colors.primaryContainer else colors.surfaceContainerHigh,
                        if (on) colors.onPrimaryContainer else colors.onSurface,
                    ) {
                        Box(
                            Modifier.heightIn(min = 58.dp)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            Alignment.CenterStart,
                        ) {
                            content(value)
                        }
                    }
                }
                if (row.size < columns) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LabelledSlider(
    label: String,
    shown: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(label, fontWeight = FontWeight.Bold)
            Text(shown, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value,
            onChange,
            Modifier.semantics {
                contentDescription = label
                stateDescription = shown
            },
            valueRange = range,
        )
    }
}

@Composable
private fun <T> MenuRow(
    icon: Int,
    title: String,
    values: List<T>,
    selected: T,
    label: (T) -> String,
    description: (T) -> String,
    symbol: (T) -> Int,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth()
                .clip(CardShape)
                .clickable(role = Role.DropdownList) { open = true }
                .heightIn(min = 50.dp),
            Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically,
        ) {
            Symbol(icon)
            Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Text(label(selected))
            Symbol(R.drawable.ic_chevron)
        }
        DropdownMenu(open, { open = false }) {
            values.forEach { value ->
                MenuItem(
                    if (value == selected) R.drawable.ic_check else symbol(value),
                    label(value),
                    description = description(value),
                ) {
                    open = false
                    onSelect(value)
                }
            }
        }
    }
}
