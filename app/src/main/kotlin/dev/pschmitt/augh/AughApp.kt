package dev.pschmitt.augh

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

private enum class Place {
    HOME,
    EDITOR,
    SETTINGS,
    ABOUT,
}

/** The sign held up right now, on top of whatever place the app is at. */
private data class Showing(
    /** Null for the one another app asked for. */
    val signId: Long?,
    val page: Int,
    /** Turning the phone showed it, so turning it back ends it. */
    val byTurning: Boolean = false,
    val session: Int,
)

private val ShowingSaver =
    listSaver<Showing?, Any>(
        save = { it?.run { listOf(signId ?: -1L, page, byTurning, session) } ?: emptyList() },
        restore = {
            if (it.isEmpty()) null
            else
                Showing(
                    (it[0] as Long).takeIf { id -> id >= 0 },
                    it[1] as Int,
                    it[2] as Boolean,
                    it[3] as Int,
                )
        },
    )

@Composable
internal fun AughApp(activity: Activity, incomingIntent: Intent?, onIntentHandled: () -> Unit) {
    val store = remember { LibraryStore.get(activity) }
    val library = store.library
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val homeList = rememberLazyListState()
    val taps = remember { Channel<Unit>(Channel.BUFFERED) }
    val tapFlow = remember { taps.receiveAsFlow() }
    var places by rememberSaveable { mutableStateOf(arrayListOf(Place.HOME)) }
    var editedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var typing by rememberSaveable { mutableStateOf(false) }
    // Keeps a search or an open tool while a sign is held up
    val placeStates = rememberSaveableStateHolder()
    var showing by rememberSaveable(stateSaver = ShowingSaver) { mutableStateOf(null) }
    val reports =
        remember(activity) {
            activity.getSharedPreferences(LibraryStore.OLD_PREFERENCES, Context.MODE_PRIVATE)
        }
    var sendErrorReports by remember {
        mutableStateOf(reports.getBoolean(SentryReporting.PREFERENCE_KEY, true))
    }

    val shownSign = showing?.let {
        if (it.signId == null) store.borrowed else library.sign(it.signId)
    }
    val edited = library.sign(editedId)
    // A sign can be deleted in a second window
    val place = places.last().let { if (it == Place.EDITOR && edited == null) Place.HOME else it }

    fun goTo(next: Place) {
        places = ArrayList(places + next)
    }

    fun goBack() {
        places = ArrayList(places.dropLast(1).ifEmpty { listOf(Place.HOME) })
    }

    fun show(sign: Sign, page: Int, byTurning: Boolean = false) {
        store.update {
            it.copy(currentId = sign.id)
                .rememberText(sign.pages[page.coerceIn(sign.pages.indices)].text)
        }
        showing = Showing(sign.id, page, byTurning, (showing?.session ?: 0) + 1)
    }

    fun edit(sign: Sign, isNew: Boolean = false) {
        store.update { it.copy(currentId = sign.id) }
        editedId = sign.id
        typing = isNew
        placeStates.removeState(Place.EDITOR)
        goTo(Place.EDITOR)
    }

    fun create(start: Page?) {
        val library = store.library
        val page = start ?: Page("", Look().with(library.freshPair()))
        val sign = Sign(library.nextId, listOf(page))
        snackbar.currentSnackbarData?.dismiss()
        store.update { it.add(sign) }
        homeList.requestScrollToItem(0)
        edit(sign, isNew = start == null)
    }

    fun leaveEditor() {
        // Nothing was ever written on it
        editedId?.let { id ->
            store.update { if (it.sign(id)?.isBlank == true) it.remove(id) else it }
        }
        goBack()
    }

    LaunchedEffect(incomingIntent) {
        val command = incomingIntent ?: return@LaunchedEffect
        val current = store.library.current
        when (command.action) {
            AughIntents.ACTION_PRESENT -> {
                store.borrow(command.presentRequest().applyTo(current))
                showing = Showing(null, 0, session = (showing?.session ?: 0) + 1)
            }
            AughIntents.ACTION_NEXT_PAGE,
            AughIntents.ACTION_PREVIOUS_PAGE,
            AughIntents.ACTION_TRIGGER_ACTION -> {
                var now = showing.takeIf { shownSign != null }
                if (now == null) {
                    if (current == null) store.borrow(PresentRequest().applyTo(null))
                    now = Showing(current?.id, current?.selected ?: 0, session = 1)
                }
                val sign =
                    if (now.signId == null) store.borrowed else store.library.sign(now.signId)
                if (command.action == AughIntents.ACTION_TRIGGER_ACTION) taps.trySend(Unit)
                else {
                    val delta = if (command.action == AughIntents.ACTION_NEXT_PAGE) 1 else -1
                    now =
                        now.copy(
                            page =
                                pageIndexAfterMove(
                                    now.page,
                                    delta,
                                    sign?.pages?.size ?: 1,
                                    store.library.settings.loopPages,
                                )
                        )
                }
                showing = now
            }
        }
        onIntentHandled()
    }

    // A sign needs width, and a phone in the hand is upright while it is being written: only the
    // editor and the sign itself hold on to an orientation
    val isPhone = LocalConfiguration.current.smallestScreenWidthDp < 600
    val isShown = showing != null && shownSign != null
    val editing = !isShown && place == Place.EDITOR
    DisposableEffect(isShown, editing, isPhone) {
        activity.requestedOrientation =
            when {
                isShown -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                editing && isPhone -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        onDispose {}
    }
    val dark = isSystemInDarkTheme()
    DisposableEffect(isShown, editing, edited?.page?.look?.background, dark) {
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isShown) hide(WindowInsetsCompat.Type.systemBars())
            else show(WindowInsetsCompat.Type.systemBars())
            isAppearanceLightStatusBars =
                if (editing) edited?.page?.look?.background?.isLight == true else !dark
            isAppearanceLightNavigationBars = !dark
        }
        onDispose {}
    }
    TurnEffect(isPhone && (editing || showing?.byTurning == true)) { sideways, turned ->
        val now = showing
        val sign = store.library.sign(editedId)
        if (now == null) {
            if (sideways && turned && editing && sign != null) {
                show(sign, sign.selected, byTurning = true)
            }
        } else if (now.byTurning && !sideways) showing = null
    }

    val now = showing
    if (now != null && shownSign != null) {
        androidx.compose.runtime.key(now.session) {
            ShowScreen(
                sign = shownSign.limited(library.settings.highIntensity),
                page = now.page,
                settings = library.settings,
                window = activity.window,
                taps = tapFlow,
                turnBackHint = now.byTurning,
                onPage = { page ->
                    showing = showing?.copy(page = page)
                    // The editor goes on where the showing ended
                    if (place == Place.EDITOR && now.signId == editedId) {
                        store.update {
                            it.update(now.signId ?: -1) { s -> s.copy(selected = page) }
                        }
                    }
                },
                onClose = { showing = null },
            )
        }
        return
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground
        ) {
            placeStates.SaveableStateProvider(place) {
                when (place) {
                    Place.HOME ->
                        HomeScreen(
                            library.signs,
                            homeList,
                            HomeActions(
                                show = { show(it, 0) },
                                edit = { edit(it) },
                                create = { create(it) },
                                move = { sign, delta -> store.update { it.move(sign.id, delta) } },
                                duplicate = { sign ->
                                    store.update {
                                        it.add(
                                            sign.copy(id = it.nextId),
                                            it.signs.indexOf(sign) + 1,
                                        )
                                    }
                                },
                                delete = { sign ->
                                    val at = store.library.signs.indexOfFirst { it.id == sign.id }
                                    store.update { it.remove(sign.id) }
                                    scope.launch {
                                        snackbar.offerUndo("Sign deleted") {
                                            store.update { it.add(sign, at) }
                                        }
                                    }
                                },
                                settings = { goTo(Place.SETTINGS) },
                            ),
                        )
                    Place.EDITOR ->
                        if (edited != null) {
                            val id = edited.id
                            fun change(how: (Sign) -> Sign) = store.update { it.update(id, how) }
                            EditorScreen(
                                sign = edited,
                                highIntensity = library.settings.highIntensity,
                                recentTexts = library.recentTexts,
                                turnHint = isPhone && autoRotates(activity),
                                typing = typing,
                                onTyping = { typing = it },
                                onChange = { change(it) },
                                pageActions =
                                    PageActions(
                                        select = { page -> change { it.copy(selected = page) } },
                                        add = {
                                            change { sign ->
                                                val at = sign.selected + 1
                                                val pages = sign.pages.toMutableList()
                                                pages.add(at, Page("", sign.page.look))
                                                sign.copy(pages = pages, selected = at)
                                            }
                                        },
                                        duplicate = {
                                            change { sign ->
                                                sign.withDeck(
                                                    sign.deck.restore(sign.selected + 1, sign.page)
                                                )
                                            }
                                        },
                                        move = { from, to ->
                                            change { it.withDeck(it.deck.move(from, to)) }
                                        },
                                        delete = {
                                            val at = edited.selected
                                            val page = edited.page
                                            change { it.withDeck(it.deck.delete(at)) }
                                            scope.launch {
                                                snackbar.offerUndo("Page deleted") {
                                                    change {
                                                        it.withDeck(it.deck.restore(at, page))
                                                    }
                                                }
                                            }
                                        },
                                        lookForAll = {
                                            val before = edited.pages.map { it.look }
                                            val look = edited.page.look
                                            change { sign ->
                                                sign.copy(
                                                    pages = sign.pages.map { it.copy(look = look) }
                                                )
                                            }
                                            scope.launch {
                                                snackbar.offerUndo("All pages look the same now") {
                                                    change { sign ->
                                                        sign.copy(
                                                            pages =
                                                                sign.pages.mapIndexed { index, page
                                                                    ->
                                                                    page.copy(
                                                                        look =
                                                                            before.getOrElse(
                                                                                index
                                                                            ) {
                                                                                page.look
                                                                            }
                                                                    )
                                                                }
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                    ),
                                onShow = { show(edited, edited.selected) },
                                onBack = { leaveEditor() },
                                onSettings = { goTo(Place.SETTINGS) },
                            )
                        }
                    Place.SETTINGS ->
                        SettingsScreen(
                            library.settings,
                            { how -> store.update { it.copy(settings = how(it.settings)) } },
                            sendErrorReports,
                            { on ->
                                sendErrorReports = on
                                reports
                                    .edit()
                                    .putBoolean(SentryReporting.PREFERENCE_KEY, on)
                                    .apply()
                                SentryReporting.apply(activity, on)
                            },
                            { goBack() },
                            { goTo(Place.ABOUT) },
                        )
                    Place.ABOUT -> AboutScreen { goBack() }
                }
            }
        }
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 84.dp),
        )
    }
}
