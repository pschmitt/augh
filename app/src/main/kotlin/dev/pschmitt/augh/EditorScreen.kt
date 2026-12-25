@file:OptIn(ExperimentalLayoutApi::class)

package dev.pschmitt.augh

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class Tool(val label: String, val icon: Int) {
    COLOR("Colour", R.drawable.ic_color),
    LETTERS("Letters", R.drawable.ic_letters),
    MOTION("Motion", R.drawable.ic_move),
}

private val WORDS_PADDING = PaddingValues(horizontal = 16.dp, vertical = 10.dp)

/** The sign itself, with everything to change it below. */
@Composable
internal fun EditorScreen(
    sign: Sign,
    highIntensity: Boolean,
    recentTexts: List<String>,
    turnHint: Boolean,
    typing: Boolean,
    onTyping: (Boolean) -> Unit,
    onChange: ((Sign) -> Sign) -> Unit,
    pageActions: PageActions,
    onShow: () -> Unit,
    onBack: () -> Unit,
    onSettings: () -> Unit,
) {
    var tool by rememberSaveable { mutableStateOf(Tool.COLOR) }
    BackHandler { if (typing) onTyping(false) else onBack() }

    // Hiding the keyboard ends the typing
    val keyboard = WindowInsets.isImeVisible
    var hadKeyboard by remember { mutableStateOf(false) }
    LaunchedEffect(keyboard, typing) {
        if (!typing) hadKeyboard = false
        else if (keyboard) hadKeyboard = true else if (hadKeyboard) onTyping(false)
    }

    val actions =
        PageActions(
            select = pageActions.select,
            add = {
                pageActions.add()
                onTyping(true)
            },
            duplicate = pageActions.duplicate,
            move = pageActions.move,
            delete = pageActions.delete,
            lookForAll = pageActions.lookForAll,
        )
    val look = sign.page.look.limited(highIntensity)
    val face: @Composable (Modifier, WindowInsetsSides) -> Unit = { modifier, sides ->
        SignStage(
            sign.page.copy(look = look),
            typing,
            turnHint,
            modifier,
            sides,
            { onTyping(true) },
            onBack,
            onSettings,
        ) { text ->
            onChange { it.withPage { page -> page.copy(text = text) } }
        }
    }
    val panel: @Composable ColumnScope.() -> Unit = {
        if (typing) {
            TypingPanel(sign, recentTexts, onChange) { onTyping(false) }
        } else {
            PageStrip(sign, actions, Modifier.fillMaxWidth())
            ChoiceRow(
                Tool.entries.map { Choice(it, it.label, it.icon) },
                tool,
                { tool = it },
                role = Role.Tab,
            )
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                Arrangement.spacedBy(12.dp),
            ) {
                when (tool) {
                    Tool.COLOR -> ColorTool(sign.page.look, onChange)
                    Tool.LETTERS -> LettersTool(sign.page.look, onChange)
                    Tool.MOTION -> MotionTool(sign, highIntensity, onChange)
                }
            }
            BigButton(R.drawable.ic_show, "Show it", onShow)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(look.background.color)) {
        val height = maxHeight
        if (maxWidth > maxHeight && maxWidth >= 600.dp) {
            Row(Modifier.fillMaxSize()) {
                face(
                    Modifier.weight(1f).fillMaxHeight(),
                    WindowInsetsSides.Start + WindowInsetsSides.Vertical,
                )
                Drawer(
                    Modifier.width(400.dp).fillMaxHeight(),
                    RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp),
                    WindowInsetsSides.End + WindowInsetsSides.Vertical,
                    panel,
                )
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                face(
                    Modifier.weight(1f).fillMaxWidth(),
                    WindowInsetsSides.Horizontal + WindowInsetsSides.Top,
                )
                Drawer(
                    Modifier.fillMaxWidth().heightIn(max = height * 0.66f),
                    RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                    panel,
                )
            }
        }
    }
}

@Composable
private fun Drawer(
    modifier: Modifier,
    shape: RoundedCornerShape,
    sides: WindowInsetsSides,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier, shape, MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(sides))
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
            Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun SignStage(
    page: Page,
    typing: Boolean,
    turnHint: Boolean,
    modifier: Modifier,
    sides: WindowInsetsSides,
    onType: () -> Unit,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onText: (String) -> Unit,
) {
    val look = page.look
    val still = rememberReducedMotion()
    val colors = rememberMovingColors(look, false, !typing && !still)
    // Behind the bars as well
    Box(modifier.background(colors.background)) {
        CompositionLocalProvider(LocalContentColor provides colors.controls(look, false)) {
            Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(sides))) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onBack,
                        Modifier.heightIn(min = 48.dp),
                        colors =
                            ButtonDefaults.textButtonColors(
                                contentColor = LocalContentColor.current
                            ),
                    ) {
                        Symbol(R.drawable.ic_left, Modifier.padding(end = 6.dp))
                        Text("My signs", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    SymbolButton(R.drawable.ic_settings, "Settings", onSettings)
                }
                val words = Modifier.weight(1f).fillMaxWidth()
                if (typing) WordsField(page, words, onText)
                else
                    SignFace(
                        page,
                        WORDS_PADDING,
                        words.clickable(
                            remember { MutableInteractionSource() },
                            null,
                            onClickLabel = "Change the words",
                            role = Role.Button,
                            onClick = onType,
                        ),
                        moves = !still,
                    )
                if (turnHint) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 10.dp),
                        Arrangement.spacedBy(8.dp),
                        Alignment.CenterVertically,
                    ) {
                        Symbol(R.drawable.ic_turn)
                        Text(
                            "Turn the phone to show it",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WordsField(page: Page, modifier: Modifier, onText: (String) -> Unit) {
    var value by remember {
        mutableStateOf(TextFieldValue(page.text, TextRange(page.text.length)))
    }
    // The words can also come from a suggestion, or the page from an undo
    if (value.text != page.text) {
        value = TextFieldValue(page.text, TextRange(page.text.length))
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    PosterField(
        value = value,
        onValueChange = {
            val changed = it.text != value.text
            value = it
            if (changed) onText(it.text)
        },
        font = page.look.font,
        color = page.look.foreground.color,
        placeholder = "Say it",
        position = page.look.position,
        interactionSource = remember { MutableInteractionSource() },
        modifier = modifier.padding(WORDS_PADDING),
        fieldModifier = Modifier.focusRequester(focus),
    )
}

@Composable
private fun TypingPanel(
    sign: Sign,
    recentTexts: List<String>,
    onChange: ((Sign) -> Sign) -> Unit,
    onDone: () -> Unit,
) {
    if (sign.page.text.isEmpty()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            Arrangement.spacedBy(8.dp),
        ) {
            val suggestions =
                recentTexts.map { it to R.drawable.ic_history } +
                    IDEAS.map { it.text }
                        .filterNot { it in recentTexts }
                        .map { it to R.drawable.ic_add }
            suggestions.forEach { (text, icon) ->
                Surface(
                    { onChange { it.withPage { page -> page.copy(text = text) } } },
                    Modifier.heightIn(min = 48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp),
                        Arrangement.spacedBy(6.dp),
                        Alignment.CenterVertically,
                    ) {
                        Symbol(icon)
                        Text(
                            text.replace('\n', ' '),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 200.dp),
                        )
                    }
                }
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        PairDots(sign.page.look, onChange, Modifier.weight(1f))
        TextButton(onDone, Modifier.heightIn(min = 48.dp)) {
            Symbol(R.drawable.ic_check, Modifier.padding(end = 6.dp))
            Text("Done", fontWeight = FontWeight.Bold)
        }
    }
}
