package com.mindsictrakcer.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindsictrakcer.app.data.db.*
import com.mindsictrakcer.app.data.yandex.YandexConnectionState
import com.mindsictrakcer.app.domain.analytics.StatisticalAnalysis
import com.mindsictrakcer.app.domain.analytics.ArtistMoodInsight
import com.mindsictrakcer.app.domain.music.MusicEraAnalysis
import com.mindsictrakcer.app.domain.music.MusicEraReadiness
import com.mindsictrakcer.app.domain.music.MusicEraTransitionStatus
import com.mindsictrakcer.app.domain.music.MusicFingerprintAnalysis
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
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
    overview: ListeningOverview,
    events: List<ListeningEventEntity>,
    totalCount: Int,
    topArtists: List<MusicRank>,
    topTracks: List<MusicRank>,
    topAlbums: List<MusicRank>,
    topGenres: List<MusicRank>,
    dailyActivity: List<DailyListeningCount>,
    fingerprintAnalysis: MusicFingerprintAnalysis,
    moodMusicDays: List<MoodMusicDay>,
    artistMoodInsights: List<ArtistMoodInsight>,
    latestSync: SyncHistoryEntity?,
    connectionState: YandexConnectionState,
    musicEraAnalysis: MusicEraAnalysis,
    musicEraLoading: Boolean,
    musicEraError: String?,
    pageOffset: Int,
    periodDays: Int,
    onPeriodChange: (Int) -> Unit,
    onPage: (Int) -> Unit,
    onSync: () -> Unit,
    onOpenSettings: () -> Unit,
    read: suspend (Int, Int) -> List<ListeningEventEntity>
) {
    val offset = pageOffset
    var historyQuery by rememberSaveable { mutableStateOf("") }
    var historyMode by rememberSaveable { mutableIntStateOf(0) }
    var historyOffset by rememberSaveable { mutableIntStateOf(0) }
    var historyFrom by rememberSaveable { mutableStateOf(LocalDate.now().minusDays(29).toString()) }
    var historyTo by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val historyFilter = historyMode != 0 || historyQuery.isNotBlank()
    val historyStart = if (historyFilter) historyOffset else pageOffset
    val historyDatesValid = historyMode != 1 ||
        runCatching { !LocalDate.parse(historyFrom).isAfter(LocalDate.parse(historyTo)) }.getOrDefault(false)
    var historyResult by remember { mutableStateOf<HistoryPage?>(null) }
    var historyError by remember { mutableStateOf<String?>(null) }
    var historyRetry by remember { mutableIntStateOf(0) }
    LaunchedEffect(historyMode, historyQuery, historyFrom, historyTo, historyStart, totalCount, historyRetry) {
        historyResult = null
        historyError = null
        if (!historyDatesValid) return@LaunchedEffect
        try {
            if (historyFilter) {
                delay(220)
                historyResult = withContext(Dispatchers.IO) {
                    findHistory(historyQuery, historyMode, historyFrom, historyTo, historyStart, read)
                }
            } else if (historyStart > 0) {
                val previous = withContext(Dispatchers.IO) {
                    read(1, historyStart - 1).firstOrNull()?.occurredDate
                }
                historyResult = HistoryPage(emptyList(), false, previous)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            historyError = "Не удалось прочитать историю"
        }
    }
    val correlations = remember(moodMusicDays) {
        listOf(
            "Настроение" to StatisticalAnalysis.assess(moodMusicDays.mapNotNull { row -> row.averageMood?.let { row.eventCount.toDouble() to it } }),
            "Энергия" to StatisticalAnalysis.assess(moodMusicDays.mapNotNull { row -> row.averageEnergy?.let { row.eventCount.toDouble() to it } }),
            "Стресс" to StatisticalAnalysis.assess(moodMusicDays.mapNotNull { row -> row.averageStress?.let { row.eventCount.toDouble() to it } })
        )
    }
    Feed {
        item {
            Subhead("Музыка")
            Hint("Фактическая история, импортированная в локальную базу")
        }
        item {
            Panel {
                Jump(Page.ERAS, "Музыкальные эпохи", blue = true)
                HorizontalDivider()
                Jump(Page.LINKS, "Связи музыки и оценок")
                HorizontalDivider()
                Jump(Page.ACCOUNT, "Управление Яндекс Музыкой")
            }
        }
        item {
            Panel {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val status = when (connectionState) {
                        YandexConnectionState.NotConfigured -> if (latestSync?.status == "SUCCESS") "Токен не сохранён · импортированная история доступна" else "Не подключена"
                        YandexConnectionState.NeedsAuthorization -> "Требуется повторная авторизация"
                        is YandexConnectionState.Ready -> "Подключена" + (connectionState.accountLabel?.let { ": $it" } ?: "")
                        is YandexConnectionState.Unavailable -> if (latestSync?.status == "SUCCESS") "Подключение не проверено · импортированная история доступна" else "Состояние не подтверждено"
                    }
                    Subhead("Яндекс Музыка")
                    Hint(status, if (connectionState is YandexConnectionState.Ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    if (latestSync != null) {
                        Text("Последняя синхронизация: " + formatSyncDate(latestSync.finishedAtEpochMs ?: latestSync.startedAtEpochMs), fontSize = 12.sp)
                        Text("Новых: " + latestSync.newRecords + " · дубликатов: " + latestSync.duplicateRecords + " · " + if (latestSync.status == "SUCCESS") "успешно" else "ошибка", fontSize = 12.sp)
                    } else Text("Синхронизация ещё не выполнялась.", fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = if (connectionState is YandexConnectionState.Ready) onSync else onOpenSettings) {
                            Text(if (connectionState is YandexConnectionState.Ready) "Синхронизировать" else "Подключить")
                        }
                        OutlinedButton(onClick = onOpenSettings) { Text("Настройки") }
                    }
                }
            }
        }
        item {
            Text("Период музыкальной аналитики", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(7, 30, 90, 0).forEach { days ->
                    FilterChip(
                        selected = periodDays == days,
                        onClick = { onPeriodChange(days) },
                        label = { Text(if (days == 0) "Всё" else "$days дн.") }
                    )
                }
            }
            Text(
                if (periodDays == 0) {
                    "Обзор и топы включают весь архив. График показывает последние 90 датированных дней; сопоставление с оценками использует только даты, известные источнику."
                } else {
                    "Показатели ограничены последними $periodDays календарными днями. События без подтверждённой даты в периодную аналитику не включаются."
                },
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Text("Обзор", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Panel {
                Stats(
                    "События" to overview.totalEvents.toString(),
                    "Уникальные треки" to overview.uniqueTracks.toString(),
                    "Исполнители" to overview.uniqueArtists.toString()
                )
            }
            Text("Это записи истории API, а не подтверждённые полные прослушивания.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Text("Активность по дням", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            if (dailyActivity.isEmpty()) MusicEmpty("Пока нет музыкальных событий.")
            else Panel {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DailyBars(dailyActivity.reversed())
                    dailyActivity.take(7).forEach { day ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(day.day, fontSize = 12.sp)
                            Text(day.eventCount.toString() + " событий", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
        item { MusicRankCard("Исполнители", topArtists) }
        item { MusicRankCard("Часто встречающиеся треки", topTracks) }
        item { MusicRankCard("Альбомы", topAlbums) }
        item { MusicRankCard("Жанры", topGenres) }
        item { MusicFingerprintCard(fingerprintAnalysis, periodDays) }
        item {
            MusicErasCard(
                analysis = musicEraAnalysis,
                loading = musicEraLoading,
                error = musicEraError
            )
        }
        item { ArtistMoodCorrelationCard(artistMoodInsights) }
        item {
            Text("Музыка и эмоциональные оценки", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Panel(tint = MaterialTheme.colorScheme.secondaryContainer) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    correlations.forEach { (metric, result) ->
                        if (result.pearson != null && result.spearman != null) {
                            val label = when (result.evidenceLevel) {
                                com.mindsictrakcer.app.domain.analytics.EvidenceLevel.INSUFFICIENT -> "предварительно · нестабильно"
                                com.mindsictrakcer.app.domain.analytics.EvidenceLevel.PRELIMINARY -> "предварительно"
                                com.mindsictrakcer.app.domain.analytics.EvidenceLevel.EXPLORATORY -> "исследовательский анализ"
                                com.mindsictrakcer.app.domain.analytics.EvidenceLevel.STABILITY_REVIEW -> "можно оценивать устойчивость"
                            }
                            Text("$metric · Pearson ${String.format(Locale.US, "%.2f", result.pearson)} · Spearman ${String.format(Locale.US, "%.2f", result.spearman)} · n=${result.sampleSize} · $label", fontWeight = FontWeight.Medium, fontSize = 12.sp)
                            if (result.evidenceLevel == com.mindsictrakcer.app.domain.analytics.EvidenceLevel.INSUFFICIENT) {
                                Text("Недостаточно наблюдений для обычной интерпретации (n=${result.sampleSize}; требуется ≥8). Коэффициент предварительный и может быть крайне нестабильным.", fontSize = 11.sp, color = MaterialTheme.colorScheme.tertiary)
                            }
                        } else if (result.evidenceLevel == com.mindsictrakcer.app.domain.analytics.EvidenceLevel.INSUFFICIENT) {
                            Text("$metric: коэффициент пока не рассчитывается (n=${result.sampleSize}; для расчёта нужно ≥2, для обычной интерпретации — ≥8).", fontSize = 12.sp)
                        } else {
                            Text("$metric: коэффициент не рассчитывается из-за отсутствия вариации.", fontSize = 12.sp)
                        }
                    }
                    Text("Сопоставлены число музыкальных событий за календарный день и средняя оценка показателя за тот же день. Коэффициенты показываются при n≥2; при 2–7 совпавших датах они предварительные и сопровождаются предупреждением о недостаточной выборке. При 8–19 наблюдениях вывод предварительный, от 20 — исследовательский анализ, от 30 можно дополнительно оценивать устойчивость. Это описательные ассоциации, не причинно-следственные связи.", fontSize = 12.sp)
                }
            }
            moodMusicDays.take(10).forEach { day ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(day.day, fontSize = 12.sp)
                    Text(day.eventCount.toString() + " событий · Н " + (day.averageMood?.let { String.format(Locale.US, "%.1f", it) } ?: "—") + " · Э " + (day.averageEnergy?.let { String.format(Locale.US, "%.1f", it) } ?: "—") + " · С " + (day.averageStress?.let { String.format(Locale.US, "%.1f", it) } ?: "—"), fontSize = 11.sp)
                }
            }
        }
        item {
            Text("История прослушиваний", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Text("Даты сгруппированы по дням. Точное время и факт полного прослушивания не предполагаются.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            OutlinedTextField(
                value = historyQuery,
                onValueChange = { historyQuery = it; historyOffset = 0 },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Трек или исполнитель") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Поиск по истории") },
                trailingIcon = {
                    if (historyQuery.isNotEmpty()) IconButton(onClick = { historyQuery = ""; historyOffset = 0 }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Очистить")
                    }
                }
            )
        }
        item {
            Segments(listOf("Все даты", "Период", "Без даты"), historyMode) {
                historyMode = it
                historyOffset = 0
            }
        }
        if (historyMode == 1) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DateField("Начало", historyFrom) { historyFrom = it; historyOffset = 0 }
                DateField("Конец", historyTo) { historyTo = it; historyOffset = 0 }
                if (!historyDatesValid) Hint("Проверьте формат и порядок дат", MaterialTheme.colorScheme.error)
            }
        }
        val visibleEvents = if (historyFilter) historyResult?.rows.orEmpty() else events
        val hasMoreHistory = if (historyFilter) historyResult?.more == true
            else historyStart + visibleEvents.size < totalCount
        when {
            !historyDatesValid -> Unit
            historyError != null -> item {
                EmptyState("Проблема с историей", historyError.orEmpty(), action = "Повторить") { historyRetry++ }
            }
            historyFilter && historyResult == null -> item { BusyLine("Ищем в локальной истории…") }
            visibleEvents.isEmpty() && historyFilter -> item {
                EmptyState("Совпадений нет", "Измените запрос или даты.", Icons.Outlined.Search,
                    "Сбросить фильтры") {
                    historyMode = 0
                    historyQuery = ""
                    historyOffset = 0
                }
            }
            visibleEvents.isEmpty() && totalCount == 0 -> item {
                MusicEmpty("История пока пуста. Подключи Яндекс Музыку и запусти синхронизацию выше.")
            }
            visibleEvents.isEmpty() -> item { BusyLine("Загружаем историю…") }
            else -> {
                visibleEvents.groupBy { it.occurredDate }.forEach { (day, dayEvents) ->
                    item(key = "music-day-${day ?: "unknown"}") {
                        if (day == null) {
                            Text("Дата не указана", fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                                modifier = Modifier.padding(top = 5.dp))
                        } else {
                            Text(day, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                                modifier = Modifier.padding(top = 5.dp))
                            if (day == historyResult?.previousDate) Hint("Продолжение дня")
                        }
                    }
                    items(dayEvents, key = { it.id }) { event ->
                        Panel {
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(event.trackTitle, fontWeight = FontWeight.SemiBold)
                                Text(event.artist.ifBlank { "Исполнитель не указан" }, fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val details = listOfNotNull(
                                    event.album?.takeIf { it.isNotBlank() },
                                    event.genre?.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                if (details.isNotBlank()) Text(details, fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        if (historyStart > 0 || hasMoreHistory) item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                OutlinedButton(
                    onClick = {
                        val next = (historyStart - 50).coerceAtLeast(0)
                        if (historyFilter) historyOffset = next else onPage(next)
                    },
                    enabled = historyStart > 0
                ) { Text("Назад") }
                Text(
                    "${historyStart + 1}–${historyStart + visibleEvents.size}" +
                        if (historyFilter) "" else " из $totalCount",
                    modifier = Modifier.padding(top = 14.dp),
                    fontSize = 12.sp
                )
                OutlinedButton(
                    onClick = {
                        val next = historyStart + 50
                        if (historyFilter) historyOffset = next else onPage(next)
                    },
                    enabled = hasMoreHistory
                ) { Text("Далее") }
            }
        }
    }
}

@Composable
internal fun ArtistMoodCorrelationCard(insights: List<ArtistMoodInsight>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Исполнители и настроение", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text("Исследовательское сопоставление дней с записью исполнителя и эмоциональными оценками за те же дни.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (insights.isEmpty()) {
            MusicEmpty("Пока нет датированных исполнителей и совпадающих эмоциональных оценок.")
        } else {
            insights.forEach { insight ->
                Panel {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(insight.artist, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text("${insight.eventCount} событий истории · ${insight.activeDays} дней с записью · n=${insight.matchedMoodDays} дней с оценками", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ArtistMetricLine("Настроение", insight.mood)
                        ArtistMetricLine("Энергия", insight.energy)
                        ArtistMetricLine("Стресс", insight.stress)
                    }
                }
            }
        }
        Text("Важно: отсутствие исполнителя в импортированной истории не доказывает, что его не слушали. История может быть неполной; дни без записи — только условная группа сравнения. Корреляция не означает причинность, малые выборки нестабильны.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ArtistMetricLine(label: String, metric: com.mindsictrakcer.app.domain.analytics.ArtistMoodMetric) {
    val result = metric.association
    val present = metric.averageWhenRecorded
    val absent = metric.averageWhenNotRecorded
    val comparison = when {
        present == null || absent == null -> "Недостаточно данных для сравнения средних значений."
        present > absent -> "Среднее значение выше в дни с записью исполнителя."
        present < absent -> "Среднее значение ниже в дни с записью исполнителя."
        else -> "Средние значения в двух группах совпадают."
    }
    val evidence = when {
        result.pearson == null || result.spearman == null -> if (result.sampleSize < 2) {
            "Недостаточно совпавших дней (n=${result.sampleSize}); для расчёта коэффициента нужно ≥2."
        } else {
            "Коэффициент не рассчитывается: один из показателей не имеет вариации."
        }
        result.evidenceLevel == com.mindsictrakcer.app.domain.analytics.EvidenceLevel.INSUFFICIENT ->
            "Недостаточно наблюдений для обычной интерпретации (n=${result.sampleSize}; требуется ≥8); коэффициент предварительный и нестабильный"
        result.evidenceLevel == com.mindsictrakcer.app.domain.analytics.EvidenceLevel.PRELIMINARY -> "Предварительное наблюдение"
        result.evidenceLevel == com.mindsictrakcer.app.domain.analytics.EvidenceLevel.EXPLORATORY -> "Исследовательское наблюдение"
        else -> "Выборка допускает проверку устойчивости"
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, fontWeight = FontWeight.Medium, fontSize = 12.sp)
        Text(comparison, fontSize = 11.sp)
        Text(
            "Среднее: с записью ${present?.let { String.format(Locale.US, "%.1f", it) } ?: "—"} (${metric.daysWhenRecorded} дн.) · без записи ${absent?.let { String.format(Locale.US, "%.1f", it) } ?: "—"} (${metric.daysWhenNotRecorded} дн.)",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Pearson r = ${result.pearson?.let { String.format(Locale.US, "%.2f", it) } ?: "—"} · Spearman ρ = ${result.spearman?.let { String.format(Locale.US, "%.2f", it) } ?: "—"} · n = ${result.sampleSize}",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(evidence, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable
private fun MusicErasCard(
    analysis: MusicEraAnalysis,
    loading: Boolean,
    error: String?
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Музыкальные эпохи", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text(
            "Смена профиля исполнителей за последние 36 календарных месяцев. Сегментация основана на устойчивом изменении распределения, а не на жанрах или длительности воспроизведения.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        when (analysis.readiness) {
            MusicEraReadiness.NO_DATED_HISTORY ->
                MusicEmpty("Нет музыкальных событий с известной календарной датой.")
            MusicEraReadiness.INSUFFICIENT_HISTORY ->
                MusicEmpty("Пока недостаточно данных для устойчивого сравнения. Для анализа нужны несколько месяцев с достаточным числом событий, активных дней и известных исполнителей.")
            MusicEraReadiness.PROFILE_AVAILABLE ->
                Text(
                    "Профиль истории описан, но подтверждённая смена эпохи не обнаружена.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            MusicEraReadiness.PROFILE_CHANGES_DETECTED ->
                Text(
                    "Обнаружено устойчивое изменение профиля исполнителей.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
        }
        if (loading) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            }
        }
        error?.let {
            Text("Не удалось обновить анализ: $it", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
        }
        analysis.eras.forEachIndexed { index, era ->
            Panel {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("Период ${index + 1}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(
                        formatEraMonth(era.startMonth) + " — " + formatEraMonth(era.endMonth),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(era.label, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    Text(
                        "${era.eventCount} событий истории · ${era.activeDays} активных дней · " +
                            "${era.uniqueTracks} треков · ${era.uniqueArtists} исполнителей",
                        fontSize = 11.sp
                    )
                    Text(
                        "Покрытие исполнителей: ${era.artistCoverage?.let { String.format(Locale.getDefault(), "%.0f%%", it * 100.0) } ?: "—"}" +
                            " · разнообразие: ${era.artistEntropyBits?.let { String.format(Locale.getDefault(), "%.2f бит", it) } ?: "—"}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (era.topArtists.isNotEmpty()) {
                        Text(
                            "Чаще встречались: " + era.topArtists.take(3).joinToString(" · ") { "${it.first} (${it.second})" },
                            fontSize = 11.sp
                        )
                    }
                    if (!era.sufficientEvidence) {
                        Text(
                            "Этот отрезок показан как период данных, но выборка мала для устойчивой классификации музыкальной эпохи.",
                            fontSize = 10.sp,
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
                fontSize = 11.sp,
                color = if (transition.status == MusicEraTransitionStatus.CONFIRMED) {
                    MaterialTheme.colorScheme.primary
                } else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "Используются только события с известной датой. Неполная история API и отсутствие жанров ограничивают выводы; отсутствие событий в месяце не доказывает отсутствие прослушивания. Дистанция Jensen–Shannon сравнивает распределения исполнителей; это описательное изменение, не причинность.",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatEraMonth(month: YearMonth): String {
    val name = month.month.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("ru"))
    return name.replaceFirstChar { it.titlecase(Locale.forLanguageTag("ru")) } + " " + month.year
}

@Composable
private fun MusicStat(label: String, value: String, modifier: Modifier) {
    Card(modifier, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MusicFingerprintCard(analysis: MusicFingerprintAnalysis, periodDays: Int) {
    Text("Музыкальный профиль и разнообразие", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
    if (analysis.datedEventCount == 0) {
        MusicEmpty("Для музыкального профиля пока нет событий с подтверждённой календарной датой.")
        return
    }
    Panel {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Жанровый профиль", fontWeight = FontWeight.SemiBold)
            Text(
                "Доли рассчитаны от всех " + analysis.datedEventCount + " датированных событий выбранного периода. Неизвестный жанр остаётся отдельной категорией.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val visibleGenres = analysis.genres.take(8)
            visibleGenres.forEach { genre ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(genre.name, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text(
                            genre.eventCount.toString() + " · " + (genre.share * 100.0).toInt() + "%",
                            fontSize = 12.sp
                        )
                    }
                    Canvas(Modifier.fillMaxWidth().height(7.dp)) {
                        drawRoundRect(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
                        )
                        drawRoundRect(
                            color = MaterialTheme.colorScheme.tertiary,
                            size = androidx.compose.ui.geometry.Size(size.width * genre.share.toFloat(), size.height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
                        )
                    }
                }
            }
            val otherGenreEvents = analysis.genres.drop(8).sumOf { it.eventCount }
            if (otherGenreEvents > 0) {
                Text(
                    "Другие известные жанры: " + otherGenreEvents + " · " +
                        (otherGenreEvents * 100.0 / analysis.datedEventCount).toInt() + "%",
                    fontSize = 12.sp
                )
            }
            if (analysis.unknownGenreEventCount > 0) {
                Text(
                    "Жанр не указан: " + analysis.unknownGenreEventCount + " · " +
                        (analysis.unknownGenreShare * 100.0).toInt() + "%",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (analysis.unknownGenreTrackCount > 0) {
                Text("Композиции без жанра (" + analysis.unknownGenreTrackCount + "):", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                analysis.unknownGenreTracks.take(5).forEach { track ->
                    Text(track.label + " · " + track.eventCount + " событий", fontSize = 11.sp)
                }
                if (analysis.unknownGenreTrackCount > 5) {
                    Text("Ещё " + (analysis.unknownGenreTrackCount - 5) + " композиций без жанра", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (analysis.unknownGenreArtistCount > 0) {
                Text("Исполнители без жанровых данных (" + analysis.unknownGenreArtistCount + "):", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                analysis.unknownGenreArtists.take(5).forEach { artist ->
                    Text(artist.label + " · " + artist.eventCount + " событий", fontSize = 11.sp)
                }
                if (analysis.unknownGenreArtistCount > 5) {
                    Text("Ещё " + (analysis.unknownGenreArtistCount - 5) + " исполнителей без жанра", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (analysis.genres.isEmpty()) {
                Hint("Источник не передал жанры для этих датированных событий. Жанры не выводятся из названий или исполнителей.")
            }
            HorizontalDivider()
            Text("Музыкальное разнообразие", fontWeight = FontWeight.SemiBold)
            Stats(
                "Исполнители" to analysis.diversity.uniqueArtists.toString(),
                "Композиции" to analysis.diversity.uniqueTracks.toString(),
                "Активные дни" to analysis.diversity.activeDays.toString()
            )
            Text(
                "События сверх первого для каждого трека: " + analysis.diversity.repeatEventCount +
                    " (" + (analysis.diversity.repeatEventShare * 100.0).toInt() + "%).",
                fontSize = 12.sp
            )
            analysis.diversity.topFiveArtistShare?.let { share ->
                Text(
                    "Доля топ-5 исполнителей среди всех записей исполнителей: " +
                        (share * 100.0).toInt() + "%.",
                    fontSize = 12.sp
                )
            }
            analysis.diversity.normalizedArtistEvenness?.let { evenness ->
                Text(
                    "Равномерность распределения между исполнителями: " +
                        String.format(Locale.US, "%.2f", evenness) + " из 1.",
                    fontSize = 12.sp
                )
            }
            Text(
                "Исполнитель указан в " + analysis.diversity.artistEventCount + " из " +
                    analysis.datedEventCount + " событий (" +
                    (analysis.diversity.artistCoverage * 100.0).toInt() + "%). Индекс равномерности описывает распределение записей, а не качество или предпочтительность музыки.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider()
            Text("Изменение относительно предыдущего окна", fontWeight = FontWeight.SemiBold)
            val comparison = analysis.comparison
            if (comparison != null) {
                val evennessDelta = comparison.evennessDelta
                val concentrationDelta = comparison.topFiveShareDelta
                Text(
                    "Равномерность: " + signedPercentagePoints(evennessDelta) +
                        " п.п.; доля топ-5: " + signedPercentagePoints(concentrationDelta) +
                        " п.п.",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    "Текущее окно: " + comparison.currentEventCount + " событий, " +
                        comparison.currentActiveDays + " активных дней. Предыдущее окно той же длины: " +
                        comparison.previousEventCount + " событий, " +
                        comparison.previousActiveDays + " активных дней.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Это описательное сравнение состава событий, не статистический тест и не оценка причин.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (periodDays <= 0) {
                Hint("Для режима «Всё» сравнение с предыдущим равным окном не применяется.")
            } else {
                Hint(analysis.comparisonUnavailableReason ?: "Недостаточно данных для сравнения периодов.")
            }
            Text(
                "События без даты не включены в жанровый профиль и сравнение периодов. Записи истории не означают подтверждённое полное прослушивание.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun signedPercentagePoints(value: Double): String {
    val points = value * 100.0
    val rounded = String.format(Locale.US, "%.1f", kotlin.math.abs(points))
    return (if (points > 0.0) "+" else if (points < 0.0) "−" else "") + rounded
}

@Composable
private fun MusicRankCard(title: String, rows: List<MusicRank>) {
    Text(title, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
    if (rows.isEmpty()) MusicEmpty("Недостаточно данных.")
    else Panel {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEachIndexed { index, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text((index + 1).toString() + ". " + row.label, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        row.artist?.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    Text(row.eventCount.toString(), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun DailyBars(rows: List<DailyListeningCount>) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(76.dp)) {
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
    Panel {
        Hint(message)
    }
}

private fun formatSyncDate(epochMs: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(epochMs).atZone(java.time.ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru")))
}.getOrDefault("—")


@Composable
internal fun MusicErasScreen(
    analysis: MusicEraAnalysis,
    loading: Boolean,
    error: String?
) {
    Feed {
        item { MusicErasCard(analysis = analysis, loading = loading, error = error) }
    }
}
