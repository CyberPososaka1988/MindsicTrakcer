package com.mindsictrakcer.app.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.mindsictrakcer.app.ui.theme.LocalTones
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveableStateHolder

internal enum class Page(val title: String, val icon: ImageVector) {
    HOME("Главная", Icons.Outlined.Home),
    MUSIC("Музыка", Icons.Outlined.MusicNote),
    JOURNAL("Журнал", Icons.Outlined.Book),
    ANALYSIS("Анализ", Icons.Outlined.BarChart),
    SETTINGS("Настройки", Icons.Outlined.Settings),
    INBOX("Уведомления", Icons.Outlined.Notifications),
    DASHBOARD("Блоки главной", Icons.Outlined.Dashboard),
    ACCOUNT("Яндекс Музыка", Icons.Outlined.Headphones),
    INTERVAL("Синхронизация", Icons.Outlined.Sync),
    IMPORT("Импорт CSV", Icons.Outlined.FileOpen),
    BACKUP("Резервные копии", Icons.Outlined.Folder),
    ABOUT("О приложении", Icons.Outlined.Info),
    DIAGNOSTIC("Сообщить об ошибке", Icons.Outlined.BugReport),
    AUTOMATION("Расписание", Icons.Outlined.Schedule),
    DAY("День", Icons.Outlined.Today),
    MARKER("Метка", Icons.Outlined.BookmarkBorder),
    ERAS("Музыкальные эпохи", Icons.Outlined.Album),
    LINKS("Музыка и состояние", Icons.Outlined.Timeline),
    BASELINE("Личный уровень", Icons.Outlined.Insights),
    REPORTS("Отчёты", Icons.Outlined.Description),
    RULES("Правила", Icons.Outlined.Tune),
    EXPERIMENTS("Эксперименты", Icons.Outlined.Science)
}

private val roots = listOf(Page.HOME, Page.MUSIC, Page.JOURNAL, Page.ANALYSIS)

@Stable
internal class Navigator(private val path: MutableState<ArrayList<String>>) {
    val key get() = path.value.last()
    val page get() = Page.valueOf(key.substringBefore('|'))
    val argument get() = key.substringAfter('|', "")
    val atRoot get() = path.value.size == 1
    var intercept: (() -> Unit)? = null
    var removed: (String) -> Unit = {}
    var reselect by mutableIntStateOf(0)
        private set

    fun open(next: Page, id: String = "") {
        if (next in roots) {
            if (page == next) reselect++
            path.value = arrayListOf(next.name)
        } else if (next != page) {
            path.value = ArrayList(path.value).apply { add(next.name + "|" + id) }
        }
    }
    fun back() {
        intercept?.let { it(); return }
        pop()
    }
    fun pop() {
        if (atRoot) open(Page.HOME) else {
            removed(key)
            path.value = ArrayList(path.value.dropLast(1))
        }
    }
}
internal val LocalNav = staticCompositionLocalOf<Navigator> { error("Missing navigation") }

@Composable
internal fun rememberNavigator(): Navigator {
    val path = rememberSaveable { mutableStateOf(arrayListOf(Page.HOME.name)) }
    return remember(path) { Navigator(path) }
}

@Composable
internal fun GuardBack(active: Boolean, onBack: () -> Unit) {
    val nav = LocalNav.current
    val latest by rememberUpdatedState(onBack)
    DisposableEffect(active, nav) {
        val handler = { latest() }
        if (active) nav.intercept = handler
        onDispose { if (nav.intercept === handler) nav.intercept = null }
    }
}

@Composable
internal fun AppShell(nav: Navigator, unread: Int, body: @Composable (Page) -> Unit) {
    val state = rememberSaveableStateHolder()
    SideEffect { nav.removed = { state.removeState(it) } }
    val current = nav.page
    BackHandler(current != Page.HOME) { nav.back() }
    val colors = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalNav provides nav) {
        Surface(color = colors.background, modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
                val wide = maxWidth >= 600.dp
                Row(Modifier.fillMaxSize()) {
                    if (wide && nav.atRoot) {
                        Column(Modifier.fillMaxHeight().width(112.dp).padding(horizontal = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
                            roots.forEach { TabIcon(it, current, Modifier.fillMaxWidth()) }
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(Modifier.widthIn(max = 940.dp).fillMaxWidth().heightIn(min = 72.dp)
                            .padding(start = if (nav.atRoot) 20.dp else 4.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (!nav.atRoot) IconButton(onClick = nav::back) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Назад")
                            }
                            Text(current.title, modifier = Modifier.weight(1f).semantics { heading() },
                                style = if (nav.atRoot) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall)
                            if (nav.atRoot) {
                                IconButton(onClick = { nav.open(Page.INBOX) }) {
                                    Box {
                                        Icon(Icons.Outlined.Notifications, if (unread > 0) "Уведомления, новых $unread" else "Уведомления")
                                        if (unread > 0) Box(Modifier.align(Alignment.TopEnd).size(10.dp)
                                            .background(LocalTones.current.rose, CircleShape).border(2.dp, colors.background, CircleShape))
                                    }
                                }
                                IconButton(onClick = { nav.open(Page.SETTINGS) }) {
                                    Icon(Icons.Outlined.Settings, "Настройки")
                                }
                            }
                        }
                        val enter = remember { Animatable(1f) }
                        LaunchedEffect(nav.key) {
                            enter.snapTo(0f)
                            enter.animateTo(1f, tween(if (nav.atRoot) 120 else 180))
                        }
                        val max = when (current) {
                            Page.IMPORT, Page.ACCOUNT, Page.INTERVAL, Page.AUTOMATION, Page.DIAGNOSTIC, Page.MARKER -> 560.dp
                            Page.JOURNAL, Page.SETTINGS, Page.DAY -> 940.dp
                            else -> 720.dp
                        }
                        Box(Modifier.weight(1f).widthIn(max = max).fillMaxSize().graphicsLayer {
                            alpha = 0.6f + 0.4f * enter.value
                            translationY = (1f - enter.value) * 12.dp.toPx()
                        }) {
                            state.SaveableStateProvider(nav.key) { body(current) }
                        }
                        if (!wide && nav.atRoot) Surface(color = colors.surface, shadowElevation = 4.dp) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 7.dp)) {
                                roots.forEach { TabIcon(it, current, Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIcon(item: Page, current: Page, modifier: Modifier) {
    val nav = LocalNav.current
    val selected = current == item
    val colors = MaterialTheme.colorScheme
    val tint by animateColorAsState(if (selected) colors.secondary else colors.onSurfaceVariant, label = "tabTint")
    val bg by animateColorAsState(if (selected) colors.secondaryContainer else Color.Transparent, label = "tabBg")
    Column(modifier.clip(RoundedCornerShape(18.dp)).selectable(selected, role = Role.Tab, onClick = { nav.open(item) })
        .padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp, 32.dp).background(bg, CircleShape), contentAlignment = Alignment.Center) {
            Icon(item.icon, null, tint = tint, modifier = Modifier.size(23.dp))
        }
        Text(item.title, color = tint, style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, textAlign = TextAlign.Center)
    }
}
