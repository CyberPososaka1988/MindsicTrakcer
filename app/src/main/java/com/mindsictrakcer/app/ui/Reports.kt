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
import com.mindsictrakcer.app.domain.reports.*
import kotlinx.coroutines.launch

private fun reportFormatNumber(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.2f", value)

private fun formatReportSnapshotTime(epochMs: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(epochMs).atZone(java.time.ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.getDefault()))
}.getOrDefault("—")
@Composable
internal fun ReportsScreen(
    savedReports: List<SavedReportEntity>,
    onBuildReport: suspend (LocalDate, LocalDate) -> PeriodReport,
    onExportReport: (PeriodReport) -> Unit,
    onSaveReport: suspend (PeriodReport) -> Unit,
    onDeleteSavedReport: suspend (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var savingSnapshot by remember { mutableStateOf(false) }
    var deletingSnapshotId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteSnapshot by remember { mutableStateOf<SavedReportEntity?>(null) }
    var snapshotActionError by remember { mutableStateOf<String?>(null) }
    var startDateInput by rememberSaveable { mutableStateOf(LocalDate.now().minusDays(29).toString()) }
    var endDateInput by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var report by remember { mutableStateOf<PeriodReport?>(null) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var saved by rememberSaveable { mutableStateOf(false) }
    var origin by remember { mutableStateOf<String?>(null) }
    var savedNow by remember { mutableStateOf(false) }

    val reportList = rememberLazyListState()

    fun setPreset(preset: ReportPeriodPreset) {
        val range = preset.resolve(LocalDate.now())
        startDateInput = range.startDate.toString()
        endDateInput = range.endDate.toString()
        errorMessage = null
    }

    fun requestReport() {
        val start = try {
            LocalDate.parse(startDateInput.trim())
        } catch (_: Exception) {
            errorMessage = "Начальная дата должна быть в формате ГГГГ-ММ-ДД."
            return
        }
        val end = try {
            LocalDate.parse(endDateInput.trim())
        } catch (_: Exception) {
            errorMessage = "Конечная дата должна быть в формате ГГГГ-ММ-ДД."
            return
        }
        if (end.isBefore(start)) {
            errorMessage = "Конечная дата не может быть раньше начальной."
            return
        }
        scope.launch {
            loading = true
            errorMessage = null
            try {
                report = onBuildReport(start, end)
                origin = null
                savedNow = false
                reportList.animateScrollToItem(2)
            } catch (error: Exception) {
                errorMessage = "Не удалось сформировать отчёт: ${error.message ?: "ошибка чтения базы"}"
            } finally {
                loading = false
            }
        }
    }

    Feed(state = reportList) {
        item { Segments(listOf("Новый", "Сохранённые"), if (saved) 1 else 0) { if (!loading) { saved = it == 1; snapshotActionError = null } } }
        if (!saved) {
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text("Период отчёта", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    DateField("Начало", startDateInput) { startDateInput = it; errorMessage = null }
                    DateField("Конец", endDateInput) { endDateInput = it; errorMessage = null }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReportPeriodPreset.values().take(4).forEach { preset ->
                            OutlinedButton(
                                onClick = { setPreset(preset) },
                                enabled = !loading,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 3.dp)
                            ) { Text(preset.label, fontSize = 12.sp, maxLines = 1) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReportPeriodPreset.values().drop(4).forEach { preset ->
                            OutlinedButton(
                                onClick = { setPreset(preset) },
                                enabled = !loading,
                                modifier = Modifier.weight(1f)
                            ) { Text(preset.label, fontSize = 12.sp, maxLines = 1) }
                        }
                        Spacer(Modifier.weight(1f))
                    }
                    errorMessage?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                    }
                    Button(
                        onClick = ::requestReport,
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (loading) "Формирование…" else "Сформировать отчёт")
                    }
                }
            }
        }
        val currentReport = report
        if (currentReport != null) {
            item {
                Card(shape = RoundedCornerShape(20.dp)) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        origin?.let { Label("Снимок · $it") }
                        if (startDateInput != currentReport.startDate.toString() || endDateInput != currentReport.endDate.toString())
                            Hint("Период изменён. На экране остался предыдущий результат.", LocalTones.current.warning)
                        Text(
                            "${currentReport.startDate} — ${currentReport.endDate}",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Календарных дней: ${currentReport.calendarDays}",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Stats("Событий" to currentReport.historyEvents.toString(), "Треков" to currentReport.uniqueTracks.toString(),
                            "Исполнителей" to currentReport.uniqueArtists.toString())
                        Text(
                            "Музыкальные события считаются по импортированной истории API. Это не подтверждённое число завершённых прослушиваний и не длительность прослушивания.",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { onExportReport(currentReport) },
                            enabled = !loading,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Экспортировать CSV") }
                        Button(
                            onClick = {
                                if (!savingSnapshot) scope.launch {
                                    savingSnapshot = true
                                    snapshotActionError = null
                                    try {
                                        onSaveReport(currentReport)
                                        savedNow = true
                                    } catch (error: Exception) {
                                        snapshotActionError = "Не удалось сохранить снимок отчёта: ${error.message ?: "ошибка базы данных"}"
                                    } finally {
                                        savingSnapshot = false
                                    }
                                }
                            },
                            enabled = !loading && !savingSnapshot,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (savingSnapshot) "Сохранение…" else "Сохранить снимок отчёта") }
                        if (savedNow) Hint("Снимок сохранён", LocalTones.current.positive)
                        snapshotActionError?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                        }
                    }
                }
            }
            if (currentReport.historyEvents == 0 &&
                currentReport.dailyRows.none { it.averageMood != null || it.averageEnergy != null || it.averageStress != null }
            ) {
                item {
                    EmptyState(
                        "За этот период данных нет",
                        "В выбранном интервале не найдено музыкальных событий или эмоциональных оценок."
                    )
                }
            }
            if (currentReport.topArtists.isNotEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(20.dp)) {
                        Column(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Топ исполнителей", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                            currentReport.topArtists.forEachIndexed { index, item ->
                                Text("${index + 1}. ${item.first} · ${item.second}")
                            }
                        }
                    }
                }
            }
            if (currentReport.topTracks.isNotEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(20.dp)) {
                        Column(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Топ треков", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                            currentReport.topTracks.forEachIndexed { index, item ->
                                Text("${index + 1}. ${item.first} · ${item.second}")
                            }
                        }
                    }
                }
            }
            item {
                Text("Динамика по дням", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Дни без значений сохраняются в отчёте. Прочерк означает отсутствие наблюдений, а не нулевую оценку.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(currentReport.dailyRows.asReversed(), key = { it.date.toString() }) { day ->
                Card(shape = RoundedCornerShape(20.dp)) {
                    Column(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(day.date.toString(), fontWeight = FontWeight.Medium)
                            Text("Событий: ${day.historyEvents}", fontSize = 14.sp)
                        }
                        Text(
                            "Настроение: ${day.averageMood?.let(::reportFormatNumber) ?: "—"} · " +
                                "Энергия: ${day.averageEnergy?.let(::reportFormatNumber) ?: "—"} · " +
                                "Стресс: ${day.averageStress?.let(::reportFormatNumber) ?: "—"}",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (!loading) {
            item {
                EmptyState(
                    "Отчёт ещё не сформирован",
                    "Выбери период и нажми «Сформировать отчёт». Источники данных остаются в локальной базе."
                )
            }
        }
        } else {
        item {
            Text("Сохранённые отчёты · ${savedReports.size}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Снимки сохраняют результат и дневные пропуски на момент формирования. Открытие не пересчитывает историю.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            snapshotActionError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
            }
        }
        if (savedReports.isEmpty()) {
            item { EmptyState("Снимков пока нет", "Сформируй отчёт и выбери «Сохранить снимок отчёта».") }
        } else {
            items(savedReports, key = { it.id }) { snapshot ->
                Card(shape = RoundedCornerShape(20.dp)) {
                    Column(
                        Modifier.fillMaxWidth().padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(snapshot.title, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${snapshot.periodStart} — ${snapshot.periodEnd} · сохранён ${formatReportSnapshotTime(snapshot.createdAtEpochMs)}",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    try {
                                        report = PeriodReportSnapshotCodec.decode(snapshot.reportJson)
                                        startDateInput = snapshot.periodStart
                                        endDateInput = snapshot.periodEnd
                                        origin = formatReportSnapshotTime(snapshot.createdAtEpochMs)
                                        savedNow = false
                                        saved = false
                                        scope.launch { reportList.scrollToItem(2) }
                                        errorMessage = null
                                        snapshotActionError = null
                                    } catch (error: Exception) {
                                        snapshotActionError = "Не удалось открыть сохранённый снимок: ${error.message ?: "формат неизвестен"}"
                                    }
                                },
                                enabled = deletingSnapshotId == null,
                                modifier = Modifier.weight(1f)
                            ) { Text("Открыть") }
                            TextButton(
                                onClick = { pendingDeleteSnapshot = snapshot },
                                enabled = deletingSnapshotId == null
                            ) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        }
    }

    pendingDeleteSnapshot?.let { saved ->
        AlertDialog(
            onDismissRequest = {
                if (deletingSnapshotId != saved.id) pendingDeleteSnapshot = null
            },
            title = { Text("Удалить сохранённый отчёт?") },
            text = { Text("«${saved.title}» будет удалён из локальной базы. Исходные записи не изменятся.") },
            confirmButton = {
                TextButton(
                    enabled = deletingSnapshotId != saved.id,
                    onClick = {
                        scope.launch {
                            deletingSnapshotId = saved.id
                            snapshotActionError = null
                            try {
                                onDeleteSavedReport(saved.id)
                                pendingDeleteSnapshot = null
                            } catch (error: Exception) {
                                snapshotActionError = "Не удалось удалить снимок: ${error.message ?: "ошибка базы данных"}"
                            } finally {
                                deletingSnapshotId = null
                            }
                        }
                    }
                ) { Text(if (deletingSnapshotId == saved.id) "Удаление…" else "Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(
                    enabled = deletingSnapshotId != saved.id,
                    onClick = { pendingDeleteSnapshot = null }
                ) { Text("Отмена") }
            }
        )
    }
}
