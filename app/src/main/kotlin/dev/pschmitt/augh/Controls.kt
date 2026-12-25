package dev.pschmitt.augh

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun Symbol(icon: Int, modifier: Modifier = Modifier, description: String? = null) {
    Icon(painterResource(icon), description, modifier.size(24.dp))
}

@Composable
internal fun SymbolButton(
    icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(onClick, modifier.size(48.dp), enabled = enabled) {
        Symbol(icon, description = description)
    }
}

/** The one big thing to do on a screen. */
@Composable
internal fun BigButton(
    icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Surface(
        onClick,
        modifier.fillMaxWidth().heightIn(min = 60.dp),
        shape = CircleShape,
        color = color,
        contentColor = contentColor,
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            Alignment.CenterVertically,
        ) {
            Symbol(icon)
            Text(label, fontFamily = WideFont, fontWeight = FontWeight.Black, fontSize = 19.sp)
        }
    }
}

internal data class Choice<T>(val value: T, val label: String, val icon: Int)

/** A row of choices of which one is on. */
@Composable
internal fun <T> ChoiceRow(
    choices: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.RadioButton,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Large type, or a small phone: the icon goes above the label to leave it the whole width
        val stacked = maxWidth / choices.size < 40.dp + 72.dp * LocalDensity.current.fontScale
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            choices.forEach { choice ->
                val on = choice.value == selected
                Surface(
                    modifier =
                        Modifier.weight(1f).clip(ChoiceShape).selectable(on, role = role) {
                            onSelect(choice.value)
                        },
                    shape = ChoiceShape,
                    color =
                        if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    contentColor =
                        if (on) MaterialTheme.colorScheme.onPrimaryContainer
                        else LocalContentColor.current,
                ) {
                    if (stacked) {
                        Column(
                            Modifier.padding(horizontal = 2.dp, vertical = 8.dp),
                            Arrangement.spacedBy(2.dp),
                            Alignment.CenterHorizontally,
                        ) {
                            ChoiceContent(choice)
                        }
                    } else {
                        Row(
                            Modifier.heightIn(min = 50.dp).padding(horizontal = 6.dp),
                            Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                            Alignment.CenterVertically,
                        ) {
                            ChoiceContent(choice)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceContent(choice: Choice<*>) {
    Icon(painterResource(choice.icon), null, Modifier.size(20.dp))
    Text(
        choice.label,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(9.sp, 15.sp, 0.5.sp),
    )
}

private val ChoiceShape = RoundedCornerShape(26.dp)

internal val CardShape = RoundedCornerShape(14.dp)

@Composable
internal fun MenuItem(
    icon: Int,
    label: String,
    enabled: Boolean = true,
    description: String? = null,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            if (description == null) Text(label)
            else
                Column {
                    Text(label, fontWeight = FontWeight.Bold)
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
        },
        onClick = onClick,
        leadingIcon = { Symbol(icon) },
        enabled = enabled,
    )
}

/** Says what is gone, and brings it back when asked to. */
internal suspend fun SnackbarHostState.offerUndo(message: String, undo: () -> Unit) {
    currentSnackbarData?.dismiss()
    val result = showSnackbar(message, "Undo", duration = SnackbarDuration.Long)
    if (result == SnackbarResult.ActionPerformed) undo()
}
