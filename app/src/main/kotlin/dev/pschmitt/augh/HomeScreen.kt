package dev.pschmitt.augh

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Signs to start with when there are none yet. */
internal val IDEAS =
    listOf(
        Page("PLEASE WAIT", Look(background = Palette.RED, foreground = Palette.CREAM)),
        Page("one sec…", Look(background = Palette.MINT, foreground = Palette.INK)),
        Page("TAXI!", Look(background = Palette.PLUM, foreground = Palette.LEMON)),
        Page("👏👏👏", Look(background = Palette.LEMON, foreground = Palette.INK)),
    )

internal class HomeActions(
    val show: (Sign) -> Unit,
    val edit: (Sign) -> Unit,
    val create: (Page?) -> Unit,
    val move: (Sign, Int) -> Unit,
    val duplicate: (Sign) -> Unit,
    val delete: (Sign) -> Unit,
    val settings: () -> Unit,
)

/** The pile: every sign as a stripe of its own colours. */
@Composable
internal fun HomeScreen(signs: List<Sign>, listState: LazyListState, actions: HomeActions) {
    var search by rememberSaveable { mutableStateOf<String?>(null) }
    val query = search?.trim().orEmpty()
    val found =
        if (query.isEmpty()) signs
        else signs.filter { sign -> sign.pages.any { it.text.contains(query, ignoreCase = true) } }
    BackHandler(search != null) { search = null }
    val sides =
        WindowInsets.navigationBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal)

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        Row(
            Modifier.fillMaxWidth()
                .statusBarsPadding()
                .windowInsetsPadding(sides)
                .heightIn(min = 68.dp)
                .padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val text = search
            if (text == null) {
                Text(
                    "AUGH!",
                    Modifier.weight(1f).semantics { heading() },
                    fontFamily = WideFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 30.sp,
                    letterSpacing = (-0.6).sp,
                )
                if (signs.size > 1) {
                    SymbolButton(R.drawable.ic_search, "Search signs", { search = "" })
                }
            } else {
                SearchField(text, { search = it }, Modifier.weight(1f))
                SymbolButton(R.drawable.ic_close, "Close search", { search = null })
            }
            SymbolButton(R.drawable.ic_settings, "Settings", actions.settings)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), listState) {
            if (signs.isEmpty()) {
                item { EmptyPile() }
                items(IDEAS) { idea ->
                    Stripe(
                        page = idea,
                        pageCount = 1,
                        clickLabel = "Start with this",
                        onClick = { actions.create(idea) },
                    ) {
                        SymbolButton(
                            R.drawable.ic_add,
                            "Start with ${idea.text}",
                            { actions.create(idea) },
                        )
                    }
                }
            } else if (found.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 40.dp)) {
                        Text("Nothing says “$query”", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Search looks at the words on every page.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(found, key = { it.id }) { sign ->
                val place = signs.indexOf(sign)
                SignStripe(
                    sign,
                    isFirst = place == 0,
                    isLast = place == signs.lastIndex,
                    actions,
                    Modifier.animateItem(),
                )
            }
        }
        BigButton(
            R.drawable.ic_add,
            "New sign",
            { actions.create(null) },
            Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                    )
                )
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 560.dp),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun SearchField(text: String, onChange: (String) -> Unit, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    TextField(
        text,
        onChange,
        modifier.focusRequester(focus),
        placeholder = { Text("Search signs") },
        leadingIcon = { Symbol(R.drawable.ic_search) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions { focusManager.clearFocus() },
        colors =
            TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
            ),
    )
}

@Composable
private fun EmptyPile() {
    Column(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 22.dp)
    ) {
        Poster(
            "SAY IT\nBIG.",
            FontChoice.SANS,
            MaterialTheme.colorScheme.onBackground,
            Modifier.fillMaxWidth().height(170.dp),
            TextAlign.Start,
        )
        Text(
            "Your signs pile up here. Start with one of these, or make your own.",
            Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SignStripe(
    sign: Sign,
    isFirst: Boolean,
    isLast: Boolean,
    actions: HomeActions,
    modifier: Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    val page = sign.pages.first()
    val name = page.text.ifBlank { BLANK_SIGN }
    Stripe(
        page = page,
        pageCount = sign.pages.size,
        clickLabel = "Show it",
        onClick = { actions.show(sign) },
        onLongClick = { menu = true },
        modifier = modifier,
    ) {
        SymbolButton(R.drawable.ic_edit, "Edit $name", { actions.edit(sign) })
        Box {
            SymbolButton(R.drawable.ic_more, "More for $name", { menu = true })
            DropdownMenu(menu, { menu = false }) {
                @Composable
                fun item(icon: Int, label: String, enabled: Boolean = true, act: () -> Unit) =
                    MenuItem(icon, label, enabled) {
                        menu = false
                        act()
                    }
                item(R.drawable.ic_up, "Move up", !isFirst) { actions.move(sign, -1) }
                item(R.drawable.ic_down, "Move down", !isLast) { actions.move(sign, 1) }
                item(R.drawable.ic_copy, "Duplicate") { actions.duplicate(sign) }
                item(R.drawable.ic_delete, "Delete") { actions.delete(sign) }
            }
        }
    }
}

@Composable
private fun Stripe(
    page: Page,
    pageCount: Int,
    clickLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    buttons: @Composable () -> Unit,
) {
    val text = page.text.ifBlank { BLANK_SIGN }.trim()
    val tall = text.any { it.isWhitespace() }
    val color = page.look.foreground.color
    val sides =
        WindowInsets.navigationBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal)
    Row(
        modifier
            .fillMaxWidth()
            .background(page.look.background.color)
            .combinedClickable(
                onClickLabel = clickLabel,
                role = Role.Button,
                onLongClickLabel = if (onLongClick == null) null else "More",
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .windowInsetsPadding(sides)
            .padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides color) {
            Column(Modifier.weight(1f)) {
                Poster(
                    text,
                    page.look.font,
                    color,
                    Modifier.fillMaxWidth().height(if (tall) 128.dp else 96.dp),
                    TextAlign.Start,
                )
                if (pageCount > 1) {
                    Text(
                        "$pageCount pages",
                        Modifier.padding(top = 6.dp),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.Center) { buttons() }
        }
    }
}
