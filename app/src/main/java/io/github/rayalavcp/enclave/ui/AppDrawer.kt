package io.github.rayalavcp.enclave.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import io.github.rayalavcp.enclave.search.AppSearch
import io.github.rayalavcp.enclave.search.Calculator
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.data.DrawerLayout
import io.github.rayalavcp.enclave.data.Profile
import io.github.rayalavcp.enclave.data.ProfileKind
import io.github.rayalavcp.enclave.data.Settings
import io.github.rayalavcp.enclave.ui.theme.LocalPalette
import kotlinx.coroutines.launch
import kotlin.math.abs

internal enum class Tab(val label: String) { PERSONAL("Personal"), WORK("Work") }

/** The letter an app is filed under in the A–Z scrubber ("#" for numbers and symbols). */
internal fun indexLetter(label: String): Char = label.trim().firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() } ?: '#'

/** All apps: search, recent apps, Personal / Work tabs, and the full list or grid with an A–Z scrubber. */
@Composable
internal fun DrawerContent(
    state: LauncherState,
    settings: Settings,
    tab: Tab,
    workUnlocked: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onSelectTab: (Tab) -> Unit,
    onSetWorkPaused: (Profile, Boolean) -> Unit,
    actions: AppActions,
    onClose: () -> Unit,
    focusSearch: Boolean = false,
    onWebSearch: (String) -> Unit = {},
    onStoreSearch: (String) -> Unit = {},
    onCopy: (String) -> Unit = {},
) {
    val palette = LocalPalette.current
    val workProfile = state.profiles.firstOrNull { it.kind == ProfileKind.WORK }
    val inTab: List<AppEntry> = state.apps
        .filter { if (tab == Tab.WORK) it.profileKind == ProfileKind.WORK else it.profileKind != ProfileKind.WORK }
    val searching = query.isNotBlank()
    // Search ranks the best matches first, and finds hidden apps too.
    val visible = remember(inTab, query, settings.hiddenApps) {
        if (!searching) inTab.filter { it.key !in settings.hiddenApps } else AppSearch.rank(inTab, query) { it.label }
    }
    val sum = remember(query) { if (searching) Calculator.evaluate(query)?.let(Calculator::format) else null }

    // Optional: open the app straight away when only one matches.
    LaunchedEffect(visible, query) {
        if (settings.searchAutoOpen && searching && query.trim().length >= 2 && visible.size == 1 && sum == null) {
            kotlinx.coroutines.delay(250) // let the last letter land
            actions.launch(visible.first())
        }
    }
    val recents = if (settings.showRecents && query.isBlank()) state.resolve(settings.recentApps).filter { it in inTab }.take(5) else emptyList()

    // Swipe left → Work (asks for the fingerprint), swipe right → Personal.
    val threshold = with(LocalDensity.current) { 80.dp.toPx() }
    val swipe = if (workProfile == null) Modifier else Modifier.pointerInput(tab) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = {
                if (total < -threshold && tab == Tab.PERSONAL) onSelectTab(Tab.WORK)
                if (total > threshold && tab == Tab.WORK) onSelectTab(Tab.PERSONAL)
            },
        ) { _, dx -> total += dx }
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(focusSearch) { if (focusSearch) runCatching { focus.requestFocus() } }

    Column(
        Modifier.fillMaxSize().background(palette.panel).then(swipe)
            .systemBarsPadding().imePadding().padding(start = 20.dp, end = 8.dp)
    ) {
        Row(Modifier.padding(top = 16.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search apps") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { visible.firstOrNull()?.let(actions.launch); onQueryChange("") }),
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = "Close", tint = palette.dim) }
        }

        if (workProfile != null) {
            Row(Modifier.padding(top = 8.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Tab.entries.forEach { t ->
                    TextButton(onClick = { onSelectTab(t) }) {
                        if (t == Tab.WORK && !workUnlocked) {
                            Icon(Icons.Outlined.Lock, contentDescription = "Locked", tint = palette.faint, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(t.label, color = if (tab == t) palette.text else palette.faint,
                            fontWeight = if (tab == t) FontWeight.Medium else FontWeight.Normal)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (tab == Tab.WORK) {
                    Text("Work apps", color = palette.dim, fontSize = 13.sp)
                    Spacer(Modifier.width(8.dp))
                    Switch(checked = !workProfile.paused, onCheckedChange = { on -> onSetWorkPaused(workProfile, !on) })
                }
            }
        }

        if (tab == Tab.WORK && workProfile?.paused == true) {
            Text("Work apps are paused. Turn them on with the switch above.", color = palette.dim, modifier = Modifier.padding(vertical = 16.dp))
        }

        if (recents.isNotEmpty()) {
            Text("Recent", color = palette.dim, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
            LazyRow(Modifier.fillMaxWidth().padding(end = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                items(recents, key = { "r_" + it.key }) { app -> AppTile(app, actions, onHome = false, modifier = Modifier.width(72.dp)) }
            }
            HorizontalDivider(Modifier.padding(top = 4.dp, end = 12.dp), thickness = 0.5.dp, color = palette.faint)
        }

        if (sum != null) {
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp, end = 12.dp).clip(RoundedCornerShape(16.dp))
                    .background(palette.text.copy(alpha = 0.06f)).clickable { onCopy(sum) }.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("= $sum", fontSize = 26.sp, fontWeight = FontWeight.Light, modifier = Modifier.weight(1f))
                Text("Tap to copy", color = palette.dim, fontSize = 12.sp)
            }
        }

        Row(Modifier.weight(1f).padding(top = 4.dp)) {
            val letters = remember(visible) { visible.map { indexLetter(it.label) }.distinct() }
            val scope = rememberCoroutineScope()
            val showScrubber = settings.drawerScrubber && !searching && letters.size > 4
            when (settings.drawerLayout) {
                DrawerLayout.LIST -> {
                    val list = rememberLazyListState()
                    LazyColumn(Modifier.weight(1f), state = list) {
                        items(visible, key = { it.key }) { app ->
                            AppRow(app, actions, settings.iconPosition, settings.alignment, onHome = false, fontSize = 20)
                        }
                        if (searching && settings.searchWeb) item { SearchElsewhere(query.trim(), visible.isEmpty() && sum == null, onWebSearch, onStoreSearch) }
                        item { Spacer(Modifier.height(24.dp)) }
                    }
                    if (showScrubber) Scrubber(letters) { ch ->
                        val i = visible.indexOfFirst { indexLetter(it.label) == ch }
                        if (i >= 0) scope.launch { list.scrollToItem(i) }
                    }
                }
                DrawerLayout.GRID -> {
                    val grid = rememberLazyGridState()
                    LazyVerticalGrid(GridCells.Fixed(4), Modifier.weight(1f), state = grid) {
                        items(visible.size, key = { visible[it].key }) { i -> AppTile(visible[i], actions, onHome = false) }
                        if (searching && settings.searchWeb) item(span = { GridItemSpan(maxLineSpan) }) {
                            SearchElsewhere(query.trim(), visible.isEmpty() && sum == null, onWebSearch, onStoreSearch)
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(24.dp)) }
                    }
                    if (showScrubber) Scrubber(letters) { ch ->
                        val i = visible.indexOfFirst { indexLetter(it.label) == ch }
                        if (i >= 0) scope.launch { grid.scrollToItem(i) }
                    }
                }
            }
        }
    }
}

/** "Search the web" and "Search Play Store" under the results. */
@Composable
private fun SearchElsewhere(q: String, nothingFound: Boolean, onWeb: (String) -> Unit, onStore: (String) -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        if (nothingFound) Text("No apps match “$q”", color = palette.dim, fontSize = 14.sp, modifier = Modifier.padding(vertical = 8.dp))
        Text("Search the web for “$q”", color = palette.accent, fontSize = 16.sp,
            modifier = Modifier.fillMaxWidth().clickable { onWeb(q) }.padding(vertical = 10.dp))
        Text("Search Play Store", color = palette.accent, fontSize = 16.sp,
            modifier = Modifier.fillMaxWidth().clickable { onStore(q) }.padding(vertical = 10.dp))
    }
}

/**
 * A–Z strip down the right edge. Slide a finger along it: letters near the finger
 * swell and lean out, a big bubble shows the current letter, and the list jumps there.
 */
@Composable
private fun Scrubber(letters: List<Char>, onLetter: (Char) -> Unit) {
    val palette = LocalPalette.current
    val haptic = LocalHapticFeedback.current
    val feel = LocalFeel.current
    var height by remember { mutableIntStateOf(1) }
    var active by remember { mutableStateOf<Int?>(null) }
    var touchY by remember { mutableFloatStateOf(0f) }

    fun pick(y: Float) {
        touchY = y
        val i = ((y / height) * letters.size).toInt().coerceIn(0, letters.size - 1)
        if (i != active) {
            active = i
            if (feel.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onLetter(letters[i])
        }
    }

    Box(Modifier.fillMaxHeight().width(40.dp)) {
        Column(
            Modifier.fillMaxSize().onSizeChanged { height = it.height.coerceAtLeast(1) }
                .pointerInput(letters) {
                    detectVerticalDragGestures(
                        onDragStart = { pick(it.y) },
                        onDragEnd = { active = null },
                        onDragCancel = { active = null },
                    ) { change, _ -> pick(change.position.y) }
                }
                .pointerInput(letters) { detectTapGestures(onPress = { pick(it.y); tryAwaitRelease(); active = null }) },
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEachIndexed { i, ch ->
                val near = active?.let { (1f - abs(i - it) / 3f).coerceAtLeast(0f) } ?: 0f
                val grow by animateFloatAsState(near, label = "letter")
                Text(
                    ch.toString(), fontSize = 11.sp,
                    color = if (i == active) palette.accent else palette.dim,
                    fontWeight = if (i == active) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.graphicsLayer {
                        val sc = 1f + 0.9f * grow
                        scaleX = sc; scaleY = sc
                        translationX = -26.dp.toPx() * grow
                    },
                )
            }
        }
        active?.let { i ->
            val bubbleY = with(LocalDensity.current) { (touchY - 32.dp.toPx()).coerceAtLeast(0f).toDp() }
            Box(
                Modifier.offset(x = (-84).dp, y = bubbleY).size(64.dp).clip(CircleShape).background(palette.accent),
                contentAlignment = Alignment.Center,
            ) { Text(letters[i].toString(), fontSize = 30.sp, color = palette.panel, fontWeight = FontWeight.Medium) }
        }
    }
}
