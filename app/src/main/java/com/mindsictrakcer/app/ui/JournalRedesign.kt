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
import com.mindsictrakcer.app.domain.calendar.RecordsCalendarEngine
import com.mindsictrakcer.app.domain.calendar.InsightCalendarOverlayEngine
import com.mindsictrakcer.app.domain.markers.MarkerInputValidator
import kotlinx.coroutines.launch
import java.time.LocalTime

@Composable
internal fun RedesignedJournal(
    entries: List<MoodEntryEntity>, markers: List<MarkerEntity>, insights: List<InsightEntity>,
    onLoadMusicEvents: suspend (YearMonth) -> List<ListeningEventEntity>,
    onSaveMarker: suspend (MarkerEntity) -> Unit, onDeleteMarker: suspend (String) -> Unit
) {
    val nav = LocalNav.current
    val today = LocalDate.now()
    val page = nav.page
    if (page == Page.MARKER) {
        val id = nav.argument
        val existing = markers.find { it.id == id }
        if (!id.startsWith("new/") && existing == null) {
            BusyLine("Открываем метку…")
            return
        }
        MarkerEditor(existing, id.substringAfter("new/", today.toString()), onSaveMarker)
        return
    }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var monthText by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(monthText)
    var pick by rememberSaveable { mutableStateOf(if (page == Page.DAY) nav.argument else today.toString()) }
    val day = LocalDate.parse(pick)
    val query = if (page == Page.DAY) YearMonth.from(day) else month
    val load = mode == 1 || page == Page.DAY
    var retry by remember { mutableIntStateOf(0) }
    var loading by remember(query) { mutableStateOf(load) }
    var error by remember(query) { mutableStateOf<String?>(null) }
    var music by remember(query) { mutableStateOf(emptyList<ListeningEventEntity>()) }
    LaunchedEffect(load, query, retry) {
        if (load) {
            loading = true
            error = null
            try { music = onLoadMusicEvents(query) }
            catch (e: Exception) { error = e.message ?: "Не удалось прочитать историю" }
            finally { loading = false }
        }
    }
    val byDay = remember(entries) { entries.groupBy { it.occurredAtLocal.take(10) } }
    val marks = remember(markers) { markers.groupBy { it.occurredAtLocal.take(10) } }
    val insightCountByDate = remember(query, insights) { InsightCalendarOverlayEngine.countsByDate(insights, query) }
    val dayInsights = remember(insights, day) { InsightCalendarOverlayEngine.forDate(insights, day) }
    val summary = remember(load, query, entries, markers, music) {
        if (load) RecordsCalendarEngine.buildMonth(query, entries, markers, music) else emptyList()
    }
    val scope = rememberCoroutineScope()
    var removing by remember { mutableStateOf<MarkerEntity?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    removing?.let { marker ->
        Confirm("Удалить метку?", deleteError ?: "Метка «${marker.title}» будет удалена из журнала.",
            if (deleting) "Удаляем…" else "Удалить", { if (!deleting) removing = null }) {
            if (!deleting) scope.launch {
                deleting = true
                try { onDeleteMarker(marker.id); removing = null }
                catch (e: Exception) { deleteError = e.message ?: "Не удалось удалить метку" }
                finally { deleting = false }
            }
        }
    }

    fun LazyListScope.rows(date: String, all: Boolean) {
        if (all || filter != 1) items(marks[date].orEmpty(), key = { "mark-" + it.id }) { mark ->
            Panel(tint = MaterialTheme.colorScheme.primaryContainer) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Page.MARKER.icon, "Метка", tint = LocalTones.current.rose)
                    Text(mark.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Hint(timeLabel(mark.occurredAtLocal))
                }
                mark.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                Row(Modifier.fillMaxWidth()) {
                    TextButton(onClick = { nav.open(Page.MARKER, mark.id) }, modifier = Modifier.weight(1f)) { Text("Изменить") }
                    TextButton(onClick = { deleteError = null; removing = mark }, modifier = Modifier.weight(1f)) {
                        Text("Удалить", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        if (all || filter != 2) items(byDay[date].orEmpty(), key = { "entry-" + it.id }) { entry ->
            Panel {
                Hint("Mind Tracker   ·   " + timeLabel(entry.occurredAtLocal))
                Metrics(entry.mood, entry.energy, entry.stress)
            }
        }
    }
    @Composable fun detail(modifier: Modifier) {
        val date = day.toString()
        val data = summary.firstOrNull { it.date == day }
        val tracks = music.filter { it.occurredDate == date }
        key(date) {
            Feed(modifier) {
                item {
                    Panel(tint = MaterialTheme.colorScheme.primaryContainer) {
                        Text(day.fullDay(), style = MaterialTheme.typography.headlineSmall)
                        Stats("Оценок" to byDay[date].orEmpty().size.toString(), "Меток" to marks[date].orEmpty().size.toString(),
                            "Музыка" to if (loading || error != null) "—" else tracks.size.toString())
                        if (data != null && data.moodEntryCount > 0) {
                            HorizontalDivider()
                            Hint("Средние за день")
                            Metrics(data.averageMood, data.averageEnergy, data.averageStress)
                        }
                        Action("Добавить метку", Icons.Outlined.Add) { nav.open(Page.MARKER, "new/$date") }
                    }
                }
                if (dayInsights.isNotEmpty()) {
                    item { Label("Сохранённые наблюдения") }
                    items(dayInsights, key = { "journal-insight-" + it.id }) { insight ->
                        Panel {
                            Subhead(insight.title)
                            Hint("Период: ${insight.periodStart ?: "—"} — ${insight.periodEnd ?: "—"} · n=${insight.sampleSize}")
                            Text(insight.description, style = MaterialTheme.typography.bodyMedium)
                            insight.limitations?.takeIf { it.isNotBlank() }?.let { Hint(it) }
                        }
                    }
                }
                rows(date, true)
                when {
                    loading -> item { BusyLine("Загружаем музыку…") }
                    error != null -> item { EmptyState("Музыка недоступна", error.orEmpty(), action = "Повторить") { retry++ } }
                    tracks.isNotEmpty() -> {
                        item { Label("Музыка за день"); Hint("Источник указал дату без точного времени.") }
                        items(tracks, key = { "track-" + it.id }) { JournalTrackRow(it) }
                    }
                    date !in byDay && date !in marks -> item { EmptyState("Здесь пока пусто", "За выбранную дату нет записей, меток и событий музыки с известной датой.") }
                    else -> item { Hint("За эту дату в сохранённой истории музыки нет событий.") }
                }
            }
        }
    }
    if (page == Page.DAY) { detail(Modifier.fillMaxSize()); return }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val split = maxWidth >= 808.dp && mode == 1
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f)) {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    Segments(listOf("Лента", "Календарь"), mode) { mode = it }
                }
                if (mode == 0) {
                    val dates = ((if (filter == 2) emptySet() else byDay.keys) +
                        (if (filter == 1) emptySet() else marks.keys)).sortedDescending()
                    Feed {
                        item { Action("Добавить метку", Icons.Outlined.Add) { nav.open(Page.MARKER, "new/$today") } }
                        item { Jump(Page.IMPORT, "Оценки из Mind Tracker", "Импорт CSV") }
                        item { Segments(listOf("Все", "Оценки", "Метки"), filter) { filter = it } }
                        val activeInsights = insights.filter { it.status == "NEW" }.take(3)
                        if (activeInsights.isNotEmpty()) item {
                            Panel(tint = MaterialTheme.colorScheme.tertiaryContainer) {
                                Subhead("Наблюдения")
                                activeInsights.forEach { insight ->
                                    Text(insight.title, style = MaterialTheme.typography.titleSmall)
                                    Hint("${insight.periodStart ?: "—"} — ${insight.periodEnd ?: "—"} · n=${insight.sampleSize}")
                                }
                                TextButton(onClick = { nav.open(Page.ANALYSIS) }) { Text("Открыть анализ") }
                            }
                        }
                        if (dates.isEmpty()) item {
                            EmptyState("Пока нет записей", when (filter) {
                                2 -> "Добавьте метку, чтобы отметить событие в календаре."
                                else -> "Выберите файл CSV для импорта оценок. Изменять вручную можно только свои метки."
                            }, Page.JOURNAL.icon)
                        }
                        dates.forEach { date ->
                            item("date-$date") { DayHeader(date, false, date in byDay, date in marks) }
                            rows(date, false)
                        }
                    }
                } else Feed {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { monthText = month.minusMonths(1).toString(); pick = month.minusMonths(1).atDay(1).toString() }) {
                                Icon(Icons.Outlined.KeyboardArrowLeft, "Предыдущий месяц")
                            }
                            Text(month.format(DateTimeFormatter.ofPattern("LLLL yyyy", ru)).replaceFirstChar { it.titlecase(ru) },
                                Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { monthText = month.plusMonths(1).toString(); pick = month.plusMonths(1).atDay(1).toString() }) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Следующий месяц")
                            }
                        }
                        Action("Сегодня", Page.DAY.icon, secondary = true) {
                            monthText = YearMonth.now().toString()
                            pick = today.toString()
                            if (!split) nav.open(Page.DAY, pick)
                        }
                    }
                    item {
                        if (loading) BusyLine("Загружаем месяц…")
                        if (error != null) { Hint("Не удалось загрузить музыку", MaterialTheme.colorScheme.error)
                            TextButton(onClick = { retry++ }) { Text("Повторить") } }
                        Hint("Под датой — число оценок, меток и событий музыки. Выберите день, чтобы увидеть подробности.")
                    }
                    item {
                        BoxWithConstraints {
                            val tiny = maxWidth < 336.dp || LocalDensity.current.fontScale > 1.3f
                            val offset = month.atDay(1).dayOfWeek.value - 1
                            val c = MaterialTheme.colorScheme
                            Column(Modifier.fillMaxWidth()) {
                                if (!tiny) Row {
                                    listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach {
                                        Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                val width = if (tiny) 1 else 7
                                val start = if (tiny) 0 else offset
                                repeat((summary.size + start + width - 1) / width) { row ->
                                    Row(Modifier.fillMaxWidth()) {
                                        repeat(width) { col ->
                                            val d = summary.getOrNull(row * width + col - start)
                                            if (d == null) Spacer(Modifier.weight(1f))
                                            else {
                                                val selected = d.date == day
                                                val amount = if (loading || error != null) "…" else d.totalItems.takeIf { it > 0 }?.toString().orEmpty()
                                                val insightCount = insightCountByDate[d.date] ?: 0
                                                val marker = if (insightCount > 0) "✦ $insightCount" else amount
                                                Column(Modifier.weight(1f).heightIn(min = 60.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(if (selected) c.primary else if (d.date == today) c.primaryContainer else c.surface)
                                                    .selectable(selected, role = Role.Button) {
                                                        pick = d.date.toString()
                                                        if (!split) nav.open(Page.DAY, pick)
                                                    }.semantics(mergeDescendants = true) { contentDescription = d.date.fullDay() }
                                                    .padding(vertical = 7.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(if (tiny) d.date.fullDay() else d.date.dayOfMonth.toString(),
                                                        color = if (selected) c.onPrimary else c.onSurface, style = MaterialTheme.typography.titleSmall)
                                                    Text(if (tiny && marker.isNotBlank()) "Всего · $marker" else marker,
                                                        color = if (selected) c.onPrimary else c.secondary, style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (split) detail(Modifier.weight(1f))
        }
    }
}

@Composable
private fun MarkerEditor(existing: MarkerEntity?, day: String, onSaveMarker: suspend (MarkerEntity) -> Unit) {
    val nav = LocalNav.current
    val context = LocalContext.current
    val editingMarkerId = existing?.id
    val scope = rememberCoroutineScope()
    val startTime = rememberSaveable { existing?.occurredAtLocal?.substringAfter("T") ?: LocalTime.now().withNano(0).toString() }
    val startDay = existing?.occurredAtLocal?.take(10) ?: day
    var date by rememberSaveable { mutableStateOf(startDay) }
    var time by rememberSaveable { mutableStateOf(startTime) }
    var markerTitle by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var markerDescription by rememberSaveable { mutableStateOf(existing?.description.orEmpty()) }
    var markerSaving by remember { mutableStateOf(false) }
    var markerActionError by remember { mutableStateOf<String?>(null) }
    var markerValidationError by remember { mutableStateOf<String?>(null) }
    var discard by remember { mutableStateOf(false) }
    GuardBack(markerSaving || markerTitle != existing?.title.orEmpty() || markerDescription != existing?.description.orEmpty()
        || date != startDay || time != startTime) { if (!markerSaving) discard = true }
    if (discard) Confirm("Выйти без сохранения?", "Изменения метки будут потеряны.", "Выйти", { discard = false }, nav::pop)
    val markerDateTime = date.trim() + "T" + time.trim()
    Feed {
        item {
            Panel {
                Subhead(if (existing == null) "Новое событие" else "Изменить метку")
                OutlinedTextField(markerTitle, { markerTitle = it; markerValidationError = null },
                    Modifier.fillMaxWidth(), label = { Text("Название события") })
                DateField("Дата", date) { date = it; markerValidationError = null }
                OutlinedTextField(time, { time = it; markerValidationError = null }, Modifier.fillMaxWidth(),
                    label = { Text("Местное время") }, singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = {
                            val v = runCatching { LocalTime.parse(time) }.getOrDefault(LocalTime.now())
                            android.app.TimePickerDialog(context, { _, h, m ->
                                time = v.withHour(h).withMinute(m).toString()
                            }, v.hour, v.minute, true).show()
                        }) { Icon(Icons.Outlined.Schedule, "Выбрать время") }
                    })
                OutlinedTextField(markerDescription, { markerDescription = it }, Modifier.fillMaxWidth(),
                    minLines = 3, label = { Text("Описание, если нужно") })
                    markerValidationError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
                    markerActionError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
                    Button(
                        onClick = {
                            val validation = MarkerInputValidator.validate(markerTitle, markerDateTime)
                            if (validation != null) {
                                markerValidationError = validation
                            } else if (!markerSaving) {
                                val marker = MarkerEntity(
                                    id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                                    occurredAtLocal = LocalDateTime.parse(markerDateTime.trim()).toString(),
                                    title = markerTitle.trim(),
                                    description = markerDescription.trim().ifBlank { null },
                                    createdAtEpochMs = existing?.createdAtEpochMs ?: System.currentTimeMillis()
                                )
                                scope.launch {
                                    markerSaving = true
                                    markerActionError = null
                                    try {
                                        onSaveMarker(marker)
                                        nav.pop()
                                    } catch (error: Exception) {
                                        markerActionError = "Не удалось сохранить метку: ${error.message ?: "ошибка базы данных"}"
                                    } finally {
                                        markerSaving = false
                                    }
                                }
                            }
                        },
                        enabled = !markerSaving,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            when {
                                markerSaving -> "Сохранение…"
                                editingMarkerId == null -> "Сохранить метку"
                                else -> "Сохранить изменения"
                            }
                        )
                    }
            }
        }
    }
}


@Composable
private fun JournalTrackRow(track: ListeningEventEntity) {
    val details = listOfNotNull(track.album?.takeIf { it.isNotBlank() }, track.genre?.takeIf { it.isNotBlank() })
        .joinToString(" · ")
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Glyph(Page.MUSIC.icon, blue = true)
            Column(Modifier.weight(1f)) {
                Text(track.trackTitle, style = MaterialTheme.typography.titleSmall)
                Hint(track.artist.ifBlank { "Исполнитель не указан" })
            }
        }
        if (details.isNotBlank()) Hint(details)
    }
}
