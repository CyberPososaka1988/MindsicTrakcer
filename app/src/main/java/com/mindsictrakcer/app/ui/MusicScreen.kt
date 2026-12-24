package com.mindsictrakcer.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun MusicScreen(
    overview: ListeningOverview,
    events: List<ListeningEventEntity>,
    totalCount: Int,
    topArtists: List<MusicRank>,
    topTracks: List<MusicRank>,
    dailyActivity: List<DailyListeningCount>,
    moodMusicDays: List<MoodMusicDay>,
    latestSync: SyncHistoryEntity?,
    connectionState: YandexConnectionState,
    pageOffset: Int,
    onPage: (Int) -> Unit,
    onSync: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val offset = pageOffset
    val correlation = remember(moodMusicDays) {
        moodMusicDays.mapNotNull { row -> row.averageMood?.let { row.eventCount.toDouble() to it } }.let(::pearson)
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Музыка", fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
            Text("Фактическая история, импортированная в локальную базу", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val status = when (connectionState) {
                        YandexConnectionState.NotConfigured -> "Не подключена"
                        YandexConnectionState.NeedsAuthorization -> "Требуется повторная авторизация"
                        is YandexConnectionState.Ready -> "Подключена" + (connectionState.accountLabel?.let { ": $it" } ?: "")
                        is YandexConnectionState.Unavailable -> if (latestSync?.status == "SUCCESS") "Подключена · последняя проверка API недоступна" else "Состояние не подтверждено"
                    }
                    Text("Яндекс Музыка", fontWeight = FontWeight.SemiBold)
                    Text(status, color = if (connectionState is YandexConnectionState.Ready || latestSync?.status == "SUCCESS") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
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
            Text("Обзор", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MusicStat("События", overview.totalEvents.toString(), Modifier.weight(1f))
                MusicStat("Уникальные треки", overview.uniqueTracks.toString(), Modifier.weight(1f))
                MusicStat("Исполнители", overview.uniqueArtists.toString(), Modifier.weight(1f))
            }
            Text("Это записи истории API, а не подтверждённые полные прослушивания.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Text("Активность по дням", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            if (dailyActivity.isEmpty()) MusicEmpty("Пока нет музыкальных событий.")
            else Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        item {
            Text("Музыка и эмоциональные оценки", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (correlation == null) {
                        Text("Недостаточно совпадающих дат", fontWeight = FontWeight.Medium)
                        Text("Нужны минимум три даты с музыкальной историей и оценкой настроения. Сопоставление выполняется по календарным дням; точное время прослушивания неизвестно.", fontSize = 12.sp)
                    } else {
                        Text("Корреляция Пирсона: " + String.format(Locale.US, "%.2f", correlation.first), fontWeight = FontWeight.Medium)
                        Text("Совпадающих дат: " + correlation.second + ". Сопоставлены число музыкальных событий за день и средняя оценка настроения за тот же день. Это описательная ассоциация, не причинно-следственная связь.", fontSize = 12.sp)
                    }
                }
            }
            moodMusicDays.take(10).forEach { day ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(day.day, fontSize = 12.sp)
                    Text(day.eventCount.toString() + " событий · настроение " + (day.averageMood?.let { String.format(Locale.US, "%.2f", it) } ?: "—"), fontSize = 12.sp)
                }
            }
        }
        item {
            Text("История прослушиваний", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Text("Даты сгруппированы по дням. Точное время и факт полного прослушивания не предполагаются.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (events.isEmpty()) item { MusicEmpty("История пока пуста. Подключи Яндекс Музыку и запусти синхронизацию выше.") }
        events.groupBy { it.occurredDate ?: "Дата не указана" }.forEach { (day, dayEvents) ->
            item(key = "music-day-$day") {
                Text(day, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(top = 5.dp))
            }
            items(dayEvents, key = { it.id }) { event ->
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(event.trackTitle, fontWeight = FontWeight.SemiBold)
                        Text(event.artist.ifBlank { "Исполнитель не указан" }, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val details = listOfNotNull(event.album?.takeIf { it.isNotBlank() }, event.genre?.takeIf { it.isNotBlank() }).joinToString(" · ")
                        if (details.isNotBlank()) Text(details, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (totalCount > 50) item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                OutlinedButton(onClick = { onPage((offset - 50).coerceAtLeast(0)) }, enabled = offset > 0) { Text("Назад") }
                Text((offset + 1).toString() + "–" + (offset + events.size).coerceAtMost(totalCount) + " из " + totalCount, modifier = Modifier.padding(top = 14.dp), fontSize = 12.sp)
                OutlinedButton(onClick = { onPage(offset + 50) }, enabled = offset + events.size < totalCount) { Text("Далее") }
            }
        }
    }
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
    else Card(shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    Card(shape = RoundedCornerShape(16.dp)) {
        Text(message, Modifier.fillMaxWidth().padding(15.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun pearson(points: List<Pair<Double, Double>>): Pair<Double, Int>? {
    if (points.size < 3) return null
    val xMean = points.map { it.first }.average()
    val yMean = points.map { it.second }.average()
    val numerator = points.sumOf { (x, y) -> (x - xMean) * (y - yMean) }
    val xSquares = points.sumOf { (x, _) -> (x - xMean) * (x - xMean) }
    val ySquares = points.sumOf { (_, y) -> (y - yMean) * (y - yMean) }
    val denominator = kotlin.math.sqrt(xSquares * ySquares)
    if (denominator == 0.0) return null
    return (numerator / denominator).coerceIn(-1.0, 1.0) to points.size
}

private fun formatSyncDate(epochMs: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(epochMs).atZone(java.time.ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru")))
}.getOrDefault("—")
