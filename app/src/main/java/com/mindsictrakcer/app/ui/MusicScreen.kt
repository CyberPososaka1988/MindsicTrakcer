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
import com.mindsictrakcer.app.domain.analytics.presentDailyAssociation
import com.mindsictrakcer.app.domain.analytics.describeGroupComparison
import com.mindsictrakcer.app.domain.analytics.describeGroupMeanDifference
import com.mindsictrakcer.app.domain.music.MusicEraAnalysis
import com.mindsictrakcer.app.domain.music.MusicEraReadiness
import com.mindsictrakcer.app.domain.music.MusicEraTransitionStatus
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
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        "${moodMusicDays.sumOf { it.eventCount }} музыкальных событий на ${moodMusicDays.size} совпавших календарных днях",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    correlations.forEach { (metric, result) ->
                        val presentation = presentDailyAssociation(
                            pearson = result.pearson,
                            sampleSize = result.sampleSize,
                            metric = metric.lowercase(Locale.forLanguageTag("ru")),
                        )
                        HorizontalDivider()
                        Text(metric, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        Text(presentation.headline, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(presentation.explanation, fontSize = 12.sp)
                        Text(
                            "Для этой оценки использовано ${result.sampleSize} совпавших календарных дней.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (presentation.coefficientsVisible) {
                            Text(
                                "Технические детали: Pearson r = ${result.pearson?.let { String.format(Locale.US, "%.2f", it) } ?: "—"} · Spearman ρ = ${result.spearman?.let { String.format(Locale.US, "%.2f", it) } ?: "—"}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(presentation.evidenceLabel, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        "Одна точка — один календарный день; несколько событий в этот день не увеличивают число независимых наблюдений. Отсутствующие и недатированные дни не считаются нулём. p-value и доверительный интервал не рассчитываются. Это описательное совпадение, не доказательство влияния музыки.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
        Text("Исполнители и эмоциональные оценки", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text(
            "Сравниваются календарные дни, когда исполнитель есть в импортированной истории, с другими днями, где есть эмоциональная оценка.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (insights.isEmpty()) {
            MusicEmpty("Пока нет датированных исполнителей и совпадающих эмоциональных оценок.")
        } else {
            insights.forEach { insight ->
                Panel {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(insight.artist, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            "${insight.eventCount} событий истории · ${insight.activeDays} дней с записью · ${insight.matchedMoodDays} дней хотя бы с одной эмоциональной оценкой",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ArtistMetricLine(insight.artist, "Настроение", insight.mood)
                        ArtistMetricLine(insight.artist, "Энергия", insight.energy)
                        ArtistMetricLine(insight.artist, "Стресс", insight.stress)
                    }
                }
            }
        }
        Text(
            "Важно: отсутствие исполнителя в импортированной истории не доказывает, что его не слушали. Дни без записи — только дни без записи в архиве, а не подтверждённые дни без прослушивания. Это описательное сравнение, не причинный вывод; p-value и доверительные интервалы не рассчитываются.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ArtistMetricLine(
    artistName: String,
    label: String,
    metric: com.mindsictrakcer.app.domain.analytics.ArtistMoodMetric
) {
    val result = metric.association
    val presentation = presentDailyAssociation(
        pearson = result.pearson,
        sampleSize = result.sampleSize,
        metric = label.lowercase(Locale.forLanguageTag("ru"))
    )
    val enoughDays = result.sampleSize >= StatisticalAnalysis.MINIMUM_ASSOCIATION_DAYS
    var technicalDetailsExpanded by remember(artistName, label, result.sampleSize) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, fontWeight = FontWeight.Medium, fontSize = 12.sp)
        if (result.sampleSize <= 0) {
            Text(
                presentation.explanation,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (!enoughDays) {
            Text(
                "Недостаточно наблюдений: ${result.sampleSize} совпавших дней из 8 необходимых. Численные коэффициенты скрыты.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                describeGroupComparison(
                    meanWhenPresent = metric.averageWhenRecorded,
                    meanWhenAbsent = metric.averageWhenNotRecorded,
                    metric = label.lowercase(Locale.forLanguageTag("ru"))
                ),
                fontSize = 12.sp
            )
            Text(
                "С записью исполнителя: ${metric.averageWhenRecorded?.let { String.format(Locale.US, "%.1f", it) } ?: "—"} (${metric.daysWhenRecorded} дн.) · без записи в архиве: ${metric.averageWhenNotRecorded?.let { String.format(Locale.US, "%.1f", it) } ?: "—"} (${metric.daysWhenNotRecorded} дн.)",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                describeGroupMeanDifference(metric.averageWhenRecorded, metric.averageWhenNotRecorded),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "Дни с записью: ${metric.daysWhenRecorded} · дни без записи в архиве: ${metric.daysWhenNotRecorded}",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = { technicalDetailsExpanded = !technicalDetailsExpanded }) {
            Text(if (technicalDetailsExpanded) "Скрыть технические детали" else "Технические детали")
        }
        if (technicalDetailsExpanded) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (presentation.coefficientsVisible && result.pearson != null && result.spearman != null) {
                    Text(
                        "Pearson r = ${String.format(Locale.US, "%.2f", result.pearson)} · Spearman ρ = ${String.format(Locale.US, "%.2f", result.spearman)}",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (enoughDays) {
                    Text(
                        "Коэффициент не рассчитывается: один из показателей не имеет вариации.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        "Численные коэффициенты скрыты до накопления 8 совпавших календарных дней.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("Совпавших календарных дней: ${result.sampleSize}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Уровень данных: ${presentation.evidenceLabel}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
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
