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

import com.mindsictrakcer.app.data.db.*
import com.mindsictrakcer.app.data.settings.*
import com.mindsictrakcer.app.data.yandex.YandexConnectionState
import kotlinx.coroutines.launch

internal fun connectionTitle(state: YandexConnectionState): String = when (state) {
    YandexConnectionState.NotConfigured -> "Нет подключения"
    YandexConnectionState.NeedsAuthorization -> "Нужен новый токен"
    is YandexConnectionState.Ready -> state.accountLabel ?: "Подключена"
    is YandexConnectionState.Unavailable -> if (state.reason.startsWith("Проверяем")) "Проверяем доступ…" else "Проверка недоступна"
}

@Composable
internal fun Home(entries: List<MoodEntryEntity>, count: Int, batch: ImportBatchEntity?,
                  connection: YandexConnectionState, sync: SyncHistoryEntity?,
                  settings: SettingsRepository, pick: () -> Unit) {
    val nav = LocalNav.current
    val widgets by settings.dashboardWidgets.collectAsState(initial = DashboardWidgetConfig.DEFAULTS)
    val latest = entries.firstOrNull()
    val today = LocalDate.now()
    val ready = connection is YandexConnectionState.Ready
    Feed {
        items(widgets, key = { it.id }) { widget ->
            when (widget) {
                DashboardWidget.WELCOME -> {
                    val first = latest == null && count == 0
                    val prompt = when {
                        latest == null -> if (first) "Музыка и настроение" else "Добавьте оценки"
                        count == 0 -> "Добавьте музыку"
                        else -> "Ваш день"
                    }
                    val label = when {
                        latest == null -> "Выбрать CSV"
                        count == 0 -> if (ready) "Открыть музыку" else "Подключить музыку"
                        else -> "Открыть день"
                    }
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(
                        Brush.linearGradient(listOf(Color(0xFF19383D), Color(0xFF25554F))))) {
                        RecordArtwork(Modifier.align(Alignment.TopEnd).size(128.dp))
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", ru)).uppercase(ru),
                                style = MaterialTheme.typography.labelSmall, color = Color(0xFFBFEDDB),
                                letterSpacing = 1.3.sp, modifier = Modifier.padding(end = 54.dp))
                            Text(prompt, color = Color.White, style = MaterialTheme.typography.headlineMedium,
                                modifier = Modifier.padding(end = 48.dp))
                            if (first) Text("Соберите историю треков и оценки из Mind Tracker в одном журнале.",
                                color = Color(0xFFD7EDE5), style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = {
                                when {
                                    latest == null -> pick()
                                    count == 0 -> nav.open(if (ready) Page.MUSIC else Page.ACCOUNT)
                                    else -> nav.open(Page.DAY, today.toString())
                                }
                            }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC5F0DD),
                                contentColor = Color(0xFF123934)), modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(label)
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(20.dp))
                            }
                            if (first) TextButton(onClick = { nav.open(if (ready) Page.MUSIC else Page.ACCOUNT) }) {
                                Icon(Icons.Outlined.Headphones, null, tint = Color.White)
                                Spacer(Modifier.width(8.dp))
                                Text(if (ready) "Открыть музыку" else "Подключить музыку", color = Color.White)
                            }
                        }
                    }
                }
                DashboardWidget.SUMMARY -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(Triple(Page.JOURNAL, "Оценок", entries.size),
                            Triple(Page.MUSIC, "Событий музыки", count)).forEach { (page, title, n) ->
                            Panel(Modifier.weight(1f), action = { nav.open(page) }) {
                                Glyph(page.icon, page == Page.MUSIC)
                                Text(n.toString(), style = MaterialTheme.typography.headlineLarge)
                                Hint(title)
                            }
                        }
                    }
                }
                DashboardWidget.LATEST_ENTRY -> {
                    if (latest != null) Panel(action = { nav.open(Page.DAY, latest.occurredAtLocal.take(10)) }) {
                        Subhead("Последняя запись")
                        Hint(humanDate(latest.occurredAtLocal.take(10)) + "  ·  " + timeLabel(latest.occurredAtLocal))
                        Metrics(latest.mood, latest.energy, latest.stress)
                    } else if (DashboardWidget.WELCOME !in widgets) EmptyState("Пока нет оценок",
                        "Выберите экспорт Mind Tracker, чтобы увидеть первую запись.", Page.IMPORT.icon, "Выбрать CSV", pick)
                }
                DashboardWidget.SOURCES -> Panel {
                    Subhead("Источники")
                    Jump(Page.IMPORT, if (latest == null) "Ожидает импорта" else "Записи на устройстве", "Mind Tracker")
                    HorizontalDivider()
                    Jump(Page.ACCOUNT, connectionTitle(connection), blue = true)
                    if (sync != null) {
                        Hint("Последняя попытка · " + formatSavedReportTime(sync.finishedAtEpochMs ?: sync.startedAtEpochMs))
                        Hint(if (sync.status == "SUCCESS") "Добавлено ${sync.newRecords} · дубликатов ${sync.duplicateRecords}"
                            else "Не удалось обновить историю")
                    }
                }
                DashboardWidget.LAST_IMPORT -> if (batch != null) Panel {
                    Subhead("Последний импорт")
                    Hint(batch.sourceFileName + " · " + formatSavedReportTime(batch.importedAtEpochMs))
                    Stats("Новые" to batch.insertedRows.toString(), "Повторы" to batch.duplicateRows.toString(),
                        "Пропущено" to batch.skippedRows.toString())
                    Action("Выбрать другой CSV", secondary = true, onClick = pick)
                } else if (DashboardWidget.WELCOME !in widgets && DashboardWidget.LATEST_ENTRY !in widgets) {
                    EmptyState("История импорта пуста", "Здесь появится результат последнего импорта.", Page.IMPORT.icon, "Выбрать CSV", pick)
                }
            }
        }
        item { Action("Настроить главную", Icons.Outlined.Tune, secondary = true) { nav.open(Page.DASHBOARD) } }
    }
}

// A record sleeve illustration. Its rings are decorative, separate from the data graphics.
@Composable
private fun RecordArtwork(modifier: Modifier) {
    Canvas(modifier) {
        val hub = Offset(size.width * .93f, size.height * .24f)
        val unit = size.minDimension / 100
        drawCircle(Color(0xFFB5F6D9).copy(alpha = .08f), 62*unit, hub)
        repeat(9) { i ->
            drawCircle(Color(0xFFC7EDD9).copy(alpha = .26f), (22 + 5*i)*unit, hub,
                style = Stroke(width = unit * .8f))
        }
        drawCircle(Color(0xFFF2B5AE), 17*unit, hub)
        drawCircle(Color(0xFF244443), 4*unit, hub)
    }
}

@Composable
internal fun DashboardEditor(settings: SettingsRepository) {
    val nav = LocalNav.current
    val current by settings.dashboardWidgets.collectAsState(initial = emptyList())
    if (current.isEmpty()) { BusyLine("Загружаем настройки"); return }
    var encoded by rememberSaveable { mutableStateOf(DashboardWidgetConfig.encode(current)) }
    val draft = DashboardWidgetConfig.decode(encoded)
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    GuardBack(draft != current) { if (!saving) discard = true }
    if (discard) Confirm("Выйти без сохранения?", "Прежний порядок останется на главной.",
        "Выйти", { discard = false }, nav::pop)
    Feed {
        item { Hint("Выберите хотя бы один блок. Стрелками можно изменить порядок на главной.") }
        items(draft + DashboardWidget.entries.filterNot { it in draft }, key = { it.id }) { widget ->
            val index = draft.indexOf(widget)
            Panel(Modifier.animateItem()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(index >= 0, {
                        encoded = DashboardWidgetConfig.encode(DashboardWidgetConfig.toggle(draft, widget, it))
                    }, enabled = !saving && (index < 0 || draft.size > 1),
                        modifier = Modifier.semantics { contentDescription = widget.title })
                    Text(widget.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    if (index >= 0) {
                        listOf(-1, 1).forEach { step ->
                            IconButton(enabled = !saving && index + step in draft.indices,
                                onClick = { encoded = DashboardWidgetConfig.encode(DashboardWidgetConfig.move(draft, widget, step)) }) {
                                Icon(if (step < 0) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                                    (if (step < 0) "Выше · " else "Ниже · ") + widget.title)
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                error?.let { Hint(it, MaterialTheme.colorScheme.error) }
                Action("Сохранить", enabled = !saving) {
                    saving = true
                    scope.launch {
                        runCatching { settings.setDashboardWidgets(draft) }
                            .onSuccess { nav.pop() }
                            .onFailure { error = "Не удалось сохранить настройки"; saving = false }
                    }
                }
                Action("По умолчанию", enabled = !saving, secondary = true) {
                    encoded = DashboardWidgetConfig.encode(DashboardWidgetConfig.DEFAULTS)
                }
            }
        }
    }
}
