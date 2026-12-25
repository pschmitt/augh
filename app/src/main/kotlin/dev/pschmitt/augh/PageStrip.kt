package dev.pschmitt.augh

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

internal class PageActions(
    val select: (Int) -> Unit,
    val add: () -> Unit,
    val duplicate: () -> Unit,
    val move: (Int, Int) -> Unit,
    val delete: () -> Unit,
    val lookForAll: () -> Unit,
)

private val THUMB_WIDTH = 88.dp
private val THUMB_HEIGHT = 52.dp
private val THUMB_GAP = 6.dp

/** The pages as they look. Long-press drags one; the menu does the same without dragging. */
@Composable
internal fun PageStrip(sign: Sign, actions: PageActions, modifier: Modifier = Modifier) {
    var dragged by remember { mutableIntStateOf(-1) }
    var distance by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val width = with(density) { (THUMB_WIDTH + 8.dp).roundToPx() }
    val gap = with(density) { THUMB_GAP.toPx() }
    val count by rememberUpdatedState(sign.pages.size)
    val move by rememberUpdatedState(actions.move)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            Arrangement.spacedBy(THUMB_GAP),
            Alignment.CenterVertically,
        ) {
            sign.pages.forEachIndexed { index, page ->
                val on = index == sign.selected
                Box(
                    Modifier.zIndex(if (dragged == index) 1f else 0f)
                        .graphicsLayer { translationX = if (dragged == index) distance else 0f }
                        .pointerInput(index) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    dragged = index
                                    distance = 0f
                                },
                                onDragCancel = { dragged = -1 },
                                onDragEnd = { dragged = -1 },
                                onDrag = { change, amount ->
                                    change.consume()
                                    // The page may have left this place already: the drag goes on
                                    // wherever it is now
                                    val from = dragged
                                    if (from >= 0) {
                                        val drag =
                                            settleDrag(
                                                from,
                                                distance + amount.x,
                                                List(count) { width },
                                                gap,
                                            )
                                        dragged = drag.index
                                        distance = drag.distance
                                        if (drag.index != from) move(from, drag.index)
                                    }
                                },
                            )
                        }
                        .clip(RoundedCornerShape(11.dp))
                        .selectable(on, role = Role.Tab) { actions.select(index) }
                        .semantics {
                            contentDescription =
                                "Page ${index + 1}, ${page.text.ifBlank { "empty" }}"
                        }
                        .then(
                            if (on)
                                Modifier.border(
                                    3.dp,
                                    MaterialTheme.colorScheme.onSurface,
                                    RoundedCornerShape(11.dp),
                                )
                            else Modifier
                        )
                        .padding(4.dp)
                ) {
                    Box(
                        Modifier.size(THUMB_WIDTH, THUMB_HEIGHT)
                            .clip(RoundedCornerShape(7.dp))
                            .background(page.look.background.color)
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(7.dp),
                            )
                            .padding(6.dp)
                            .clearAndSetSemantics {}
                    ) {
                        if (page.text.isNotBlank()) {
                            Poster(
                                page.text.trim(),
                                page.look.font,
                                page.look.foreground.color,
                                Modifier.fillMaxSize(),
                                position = page.look.position,
                            )
                        }
                    }
                }
            }
            Box(
                Modifier.padding(4.dp)
                    .size(THUMB_HEIGHT)
                    .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(7.dp)),
                Alignment.Center,
            ) {
                SymbolButton(R.drawable.ic_add, "Add a page", actions.add)
            }
        }
        var menu by remember { mutableStateOf(false) }
        Box {
            SymbolButton(R.drawable.ic_more, "Page options", { menu = true })
            DropdownMenu(menu, { menu = false }) {
                val at = sign.selected
                @Composable
                fun item(icon: Int, label: String, enabled: Boolean = true, act: () -> Unit) =
                    MenuItem(icon, label, enabled) {
                        menu = false
                        act()
                    }
                item(R.drawable.ic_copy, "Duplicate page", act = actions.duplicate)
                if (sign.pages.size > 1) {
                    item(R.drawable.ic_left, "Move left", at > 0) { actions.move(at, at - 1) }
                    item(R.drawable.ic_right, "Move right", at < sign.pages.lastIndex) {
                        actions.move(at, at + 1)
                    }
                    item(
                        R.drawable.ic_pages_all,
                        "Use this look on all pages",
                        act = actions.lookForAll,
                    )
                    item(R.drawable.ic_delete, "Delete page", act = actions.delete)
                }
            }
        }
    }
}
