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
import com.mindsictrakcer.app.data.yandex.YandexConnectionState
import com.mindsictrakcer.app.domain.music.*
import java.time.format.TextStyle
import kotlinx.coroutines.*

internal data class HistoryPage(val rows: List<ListeningEventEntity>, val more: Boolean, val previousDate: String?)

internal suspend fun findHistory(
    phrase: String, mode: Int, from: String, to: String, offset: Int,
    read: suspend (Int, Int) -> List<ListeningEventEntity>
): HistoryPage {
    val found = mutableListOf<ListeningEventEntity>()
    var position = 0
    var matches = 0
    var preceding: String? = null
    val term = phrase.trim()
    while (true) {
        currentCoroutineContext().ensureActive()
        val rows = read(250, position)
        for (event in rows) {
            val date = event.occurredDate
            if (mode == 1 && (date == null || date !in from..to)) continue
            if (mode == 2 && date != null) continue
            if (term.isNotEmpty() && !event.artist.contains(term, true) && !event.trackTitle.contains(term, true)) continue
            if (matches++ < offset) preceding = date
            else if (found.size == 50) return HistoryPage(found, true, preceding)
            else found.add(event)
        }
        if (rows.size < 250) return HistoryPage(found, false, preceding)
        position += rows.size
    }
}

@Composable
internal fun MusicScreen(
    overview: ListeningOverview, events: List<ListeningEventEntity>, totalCount: Int,
    topArtists: List<MusicRank>, topTracks: List<MusicRank>, dailyActivity: List<DailyListeningCount>,
    latestSync: SyncHistoryEntity?, connectionState: YandexConnectionState, pageOffset: Int,
    onPage: (Int) -> Unit, onSync: () -> Unit,
    read: suspend (Int, Int) -> List<ListeningEventEntity>
) {
    val nav = LocalNav.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var from by rememberSaveable { mutableStateOf(LocalDate.now().minusDays(29).toString()) }
    var to by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val filter = mode != 0 || query.isNotBlank()
    val start = if (filter) offset else pageOffset
    val valid = mode != 1 || runCatching { !LocalDate.parse(from).isAfter(LocalDate.parse(to)) }.getOrDefault(false)
    var result by remember { mutableStateOf<HistoryPage?>(null) }
    var fault by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val overviewList = rememberLazyListState()
    val ready = connectionState is YandexConnectionState.Ready
    LaunchedEffect(mode, query, from, to, start, totalCount, latestSync, retry) {
        result = null
        fault = null
        if (!valid) return@LaunchedEffect
        try {
            if (filter) {
                delay(220)
                result = withContext(Dispatchers.IO) { findHistory(query, mode, from, to, start, read) }
            } else if (start > 0) {
                val previous = withContext(Dispatchers.IO) { read(1, start - 1).firstOrNull()?.occurredDate }
                result = HistoryPage(emptyList(), false, previous)
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { fault = "Не удалось прочитать историю" }
    }

    Column {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Segments(listOf("История", "Обзор"), tab) { tab = it }
        }
        if (tab == 1) {
            Feed(state = overviewList) {
                item {
                    Panel(tint = MaterialTheme.colorScheme.tertiaryContainer) {
                        Subhead("Вся история")
                        Stats("Событий" to overview.totalEvents.toString(), "Треков" to overview.uniqueTracks.toString(),
                            "Исполнителей" to overview.uniqueArtists.toString())
                        Hint("Треки и исполнители посчитаны без повторов. События истории могут включать неполные прослушивания.")
                    }
                }
                item { Panel {
                    Jump(Page.ERAS, "Как менялся круг исполнителей", blue = true)
                    HorizontalDivider()
                    Jump(Page.LINKS, "Сравнить события и оценки")
                } }
                item {
                    Panel {
                        Subhead("Активность")
                        if (dailyActivity.isEmpty()) Hint("Нет событий с известной датой.")
                        else {
                            Hint("До 30 последних дат с событиями. Между датами возможны пропуски.")
                            DailyBars(dailyActivity.reversed())
                            var expand by rememberSaveable { mutableStateOf(false) }
                            dailyActivity.take(if (expand) 30 else 7).forEach { d ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(humanDate(d.day), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    Text(d.eventCount.toString(), style = MaterialTheme.typography.titleSmall)
                                }
                            }
                            if (dailyActivity.size > 7) TextButton(onClick = { expand = !expand }) {
                                Text(if (expand) "Свернуть" else "Все даты графика")
                            }
                        }
                    }
                }
                item { Ranking("Исполнители", topArtists) }
                item { Ranking("Частые треки", topTracks) }
            }
        } else {
            val matches = if (filter) result?.rows.orEmpty() else events
            val nextPage = if (filter) result?.more == true else start + matches.size < totalCount
            Feed(state = list) {
                item {
                    Panel {
                        Jump(Page.ACCOUNT, connectionTitle(connectionState), blue = true)
                        latestSync?.let {
                            Hint(formatSyncDate(it.finishedAtEpochMs ?: it.startedAtEpochMs) + " · " +
                                if (it.status == "SUCCESS") "добавлено ${it.newRecords}, повторов ${it.duplicateRecords}" else "ошибка обновления")
                        }
                        if (ready) Action("Обновить историю", Icons.Outlined.Sync, onClick = onSync)
                        else if (totalCount == 0) Action(if (connectionState is YandexConnectionState.NotConfigured) "Подключить" else "Проверить подключение") { nav.open(Page.ACCOUNT) }
                    }
                }
                item {
                    OutlinedTextField(query, { query = it; offset = 0 }, Modifier.fillMaxWidth(), singleLine = true,
                        placeholder = { Text("Трек или исполнитель") },
                        leadingIcon = { Icon(Icons.Outlined.Search, "Поиск по истории") },
                        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = ""; offset = 0 }) {
                            Icon(Icons.Outlined.Close, "Очистить")
                        } })
                }
                item { Segments(listOf("Все даты", "Период", "Без даты"), mode) { mode = it; offset = 0 } }
                if (mode == 1) item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateField("Начало", from) { from = it; offset = 0 }
                        DateField("Конец", to) { to = it; offset = 0 }
                        if (!valid) Hint("Проверьте формат и порядок дат", MaterialTheme.colorScheme.error)
                    }
                }
                when {
                    !valid -> Unit
                    fault != null -> item { EmptyState("Проблема с историей", fault.orEmpty(), action = "Повторить") { retry++ } }
                    filter && result == null -> item { BusyLine("Ищем в локальной истории…") }
                    matches.isEmpty() && filter -> item { EmptyState("Совпадений нет", "Измените запрос или даты.", Icons.Outlined.Search,
                        "Сбросить фильтры") { mode = 0; query = ""; offset = 0 } }
                    matches.isEmpty() && totalCount == 0 -> item { EmptyState("Здесь появятся треки",
                        "История сохраняется на устройстве. После синхронизации её можно читать без интернета.", Page.MUSIC.icon) }
                    matches.isEmpty() -> item { BusyLine("Загружаем историю…") }
                    else -> {
                        item { Hint("История по дням. Источник не гарантирует полноту, время и порядок воспроизведения.") }
                        matches.groupBy { it.occurredDate }.forEach { (date, tracks) ->
                            item("group-$date") {
                                if (date == null) Label("Без даты") else {
                                    DayHeader(date, true, false)
                                    if (date == result?.previousDate) Hint("Продолжение дня")
                                }
                            }
                            items(tracks, key = { "song-" + it.id }) { TrackRow(it) }
                        }
                        if (start > 0 || nextPage) item {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                fun turn(step: Int) {
                                    val next = (start + step).coerceAtLeast(0)
                                    if (filter) offset = next else onPage(next)
                                    scope.launch { list.scrollToItem(2) }
                                }
                                IconButton(onClick = { turn(-50) }, enabled = start > 0) { Icon(Icons.Outlined.KeyboardArrowLeft, "Предыдущая страница") }
                                Text("${start + 1}–${start + matches.size}" + if (filter) "" else " из $totalCount",
                                    Modifier.weight(1f), textAlign = TextAlign.Center)
                                IconButton(onClick = { turn(50) }, enabled = nextPage) { Icon(Icons.Outlined.KeyboardArrowRight, "Следующая страница") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TrackRow(track: ListeningEventEntity) {
    val extra = listOfNotNull(track.album, track.genre).filter(String::isNotBlank).joinToString(" · ")
    var more by rememberSaveable { mutableStateOf(false) }
    val toggle: (() -> Unit)? = if (extra.isEmpty()) null else ({ more = !more })
    Panel(action = toggle) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Glyph(Icons.Outlined.Album, blue = true)
            Column(Modifier.weight(1f)) {
                Text(track.trackTitle, style = MaterialTheme.typography.titleSmall)
                Hint(track.artist.ifBlank { "Исполнитель не указан" })
            }
            if (toggle != null) Icon(if (more) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                if (more) "Скрыть сведения" else "Альбом и жанр")
        }
        AnimatedVisibility(more) { Hint(extra) }
    }
}

@Composable
private fun Ranking(title: String, rows: List<MusicRank>) {
    var all by rememberSaveable { mutableStateOf(false) }
    Panel {
        Subhead(title)
        if (rows.isEmpty()) Hint("Недостаточно данных")
        rows.take(if (all) rows.size else 3).forEachIndexed { index, row ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text((index + 1).toString().padStart(2,'0'), color = MaterialTheme.colorScheme.tertiary)
                Column(Modifier.weight(1f)) {
                    Text(row.label, style = MaterialTheme.typography.titleSmall)
                    row.artist?.let { Hint(it) }
                }
                Text(row.eventCount.toString(), style = MaterialTheme.typography.titleMedium)
            }
        }
        if (rows.size > 3) TextButton(onClick = { all = !all }) { Text(if (all) "Свернуть" else "Показать все · ${rows.size}") }
    }
}

@Composable
internal fun MusicErasCard(
    analysis: MusicEraAnalysis,
    loading: Boolean,
    error: String?
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Музыкальные эпохи", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text(
            "Смена профиля исполнителей за последние 36 календарных месяцев. Сегментация основана на устойчивом изменении распределения, а не на жанрах или длительности воспроизведения.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!loading && error == null) when (analysis.readiness) {
            MusicEraReadiness.NO_DATED_HISTORY ->
                MusicEmpty("Нет музыкальных событий с известной календарной датой.")
            MusicEraReadiness.INSUFFICIENT_HISTORY ->
                MusicEmpty("Пока недостаточно данных для устойчивого сравнения. Для анализа нужны несколько месяцев с достаточным числом событий, активных дней и известных исполнителей.")
            MusicEraReadiness.PROFILE_AVAILABLE ->
                Text(
                    "Профиль истории описан, но подтверждённая смена эпохи не обнаружена.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            MusicEraReadiness.PROFILE_CHANGES_DETECTED ->
                Text(
                    "Обнаружено устойчивое изменение профиля исполнителей.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.primary
                )
        }
        if (loading) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            }
        }
        error?.let {
            Text("Не удалось обновить анализ: $it", color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
        }
        analysis.eras.forEachIndexed { index, era ->
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("Период ${index + 1}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(
                        formatEraMonth(era.startMonth) + " — " + formatEraMonth(era.endMonth),
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(era.label, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    Text(
                        "${era.eventCount} событий истории · ${era.activeDays} активных дней · " +
                            "${era.uniqueTracks} треков · ${era.uniqueArtists} исполнителей",
                        fontSize = 14.sp
                    )
                    Text(
                        "Покрытие исполнителей: ${era.artistCoverage?.let { String.format(Locale.getDefault(), "%.0f%%", it * 100.0) } ?: "—"}" +
                            " · разнообразие: ${era.artistEntropyBits?.let { String.format(Locale.getDefault(), "%.2f бит", it) } ?: "—"}",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (era.topArtists.isNotEmpty()) {
                        Text(
                            "Чаще встречались: " + era.topArtists.take(3).joinToString(" · ") { "${it.first} (${it.second})" },
                            fontSize = 14.sp
                        )
                    }
                    if (!era.sufficientEvidence) {
                        Text(
                            "Этот отрезок показан как период данных, но выборка мала для устойчивой классификации музыкальной эпохи.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
        }
        analysis.transitions.forEach { transition ->
            val label = when (transition.status) {
                MusicEraTransitionStatus.CONFIRMED -> "Подтверждённая смена профиля"
                MusicEraTransitionStatus.PROVISIONAL -> "Предварительный сдвиг, не подтверждённый следующим месяцем"
            }
            Text(
                "${label}: ${formatEraMonth(transition.previousMonth)} → ${formatEraMonth(transition.currentMonth)} " +
                    "(расстояние профилей ${String.format(Locale.getDefault(), "%.2f", transition.profileDistance)}).",
                fontSize = 14.sp,
                color = if (transition.status == MusicEraTransitionStatus.CONFIRMED) {
                    MaterialTheme.colorScheme.primary
                } else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "Используются только события с известной датой. Неполная история API и отсутствие жанров ограничивают выводы; отсутствие событий в месяце не доказывает отсутствие прослушивания. Дистанция Jensen–Shannon сравнивает распределения исполнителей; это описательное изменение, не причинность.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatEraMonth(month: YearMonth): String {
    val name = month.month.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("ru"))
    return name.replaceFirstChar { it.titlecase(Locale.forLanguageTag("ru")) } + " " + month.year
}

@Composable
private fun DailyBars(rows: List<DailyListeningCount>) {
    val color = MaterialTheme.colorScheme.tertiary
    Canvas(Modifier.fillMaxWidth().height(92.dp).semantics { contentDescription = "События по датам. Значения в списке ниже" }) {
        if (rows.isEmpty()) return@Canvas
        val max = rows.maxOf { it.eventCount }.coerceAtLeast(1)
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (rows.size - 1)) / rows.size).coerceAtLeast(1f)
        rows.forEachIndexed { index, row ->
            val barHeight = size.height * row.eventCount / max.toFloat()
            drawRoundRect(color, topLeft = androidx.compose.ui.geometry.Offset(index * (barWidth + gap), size.height - barHeight), size = androidx.compose.ui.geometry.Size(barWidth, barHeight), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
        }
    }
}

@Composable
private fun MusicEmpty(message: String) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Text(message, Modifier.fillMaxWidth().padding(15.dp), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatSyncDate(epochMs: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(epochMs).atZone(java.time.ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru")))
}.getOrDefault("—")
