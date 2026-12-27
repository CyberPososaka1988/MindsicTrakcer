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
import com.mindsictrakcer.app.domain.analytics.*

@Composable
internal fun AnalyticsScreen(
    entries: List<MoodEntryEntity>, moodMusicDays: List<MoodMusicDay>, insights: List<InsightEntity>,
    onDismissInsight: (String) -> Unit
) {
    val nav = LocalNav.current
    val today = LocalDate.now()
    when (nav.page) {
        Page.BASELINE -> Feed {
            item { PersonalBaselineCard(remember(entries, today) { PersonalBaselineEngine.analyze(entries, today) }) }
            item { BaselineInsightsCard(insights.filter { it.status == "NEW" }.take(8), onDismissInsight) }
        }
        Page.LINKS -> {
            val moodAssociation = remember(moodMusicDays) { StatisticalAnalysis.assess(moodMusicDays.mapNotNull { day -> day.averageMood?.let { day.eventCount.toDouble() to it } }) }
            val energyAssociation = remember(moodMusicDays) { StatisticalAnalysis.assess(moodMusicDays.mapNotNull { day -> day.averageEnergy?.let { day.eventCount.toDouble() to it } }) }
            val stressAssociation = remember(moodMusicDays) { StatisticalAnalysis.assess(moodMusicDays.mapNotNull { day -> day.averageStress?.let { day.eventCount.toDouble() to it } }) }
            Feed {
                item { Panel(tint = MaterialTheme.colorScheme.tertiaryContainer) {
                    Subhead("Что сравниваем")
                    Hint("Число событий музыки и среднюю оценку за тот же календарный день. Такая связь не доказывает причину.")
                } }
                if (moodMusicDays.isEmpty()) item { EmptyState("Нет общих дат",
                    "Для сравнения нужны дни, когда есть и оценки, и события музыки.", Page.LINKS.icon) }
                else {
                    items(listOf("Настроение" to moodAssociation, "Энергия" to energyAssociation,
                        "Стресс" to stressAssociation)) { (label, result) ->
                        Panel {
                            Subhead(label)
                            Hint("Дней · ${result.sampleSize}   /   " + when (result.evidenceLevel) {
                                EvidenceLevel.INSUFFICIENT -> "недостаточно наблюдений"
                                EvidenceLevel.PRELIMINARY -> "предварительная оценка"
                                EvidenceLevel.EXPLORATORY -> "исследовательский анализ"
                                EvidenceLevel.STABILITY_REVIEW -> "можно оценивать устойчивость"
                            })
                            when {
                                result.sampleSize < 8 -> Hint("Для коэффициентов нужно от 8 общих дней.")
                                result.pearson == null || result.spearman == null -> Hint("Нет разброса значений для расчёта.")
                                else -> Stats("Pearson" to formatNumber(result.pearson), "Spearman" to formatNumber(result.spearman))
                            }
                        }
                    }
                    item { Hint("8–19 дней дают предварительную оценку. С 20 дней доступен исследовательский анализ, с 30 можно проверять устойчивость.") }
                    item { Label("Последние совпавшие даты") }
                    items(moodMusicDays.take(10), key = { it.day }) { d ->
                        Panel {
                            DayHeader(d.day, true, true)
                            Hint("Событий музыки · ${d.eventCount}")
                            Metrics(d.averageMood, d.averageEnergy, d.averageStress)
                        }
                    }
                }
            }
        }
        else -> {
            val summary = remember(entries) { DescriptiveAnalytics.summarize(entries) }
            Feed {
                item {
                    Segments(listOf("Сводка", "Отчёты"), 0) { if (it == 1) nav.open(Page.REPORTS) }
                }
                item {
                    Panel {
                        Jump(Page.RULES, "Условия и проверки")
                        HorizontalDivider()
                        Jump(Page.EXPERIMENTS, "Проверка гипотез", blue = true)
                    }
                }
                item {
                    Panel(tint = MaterialTheme.colorScheme.primaryContainer) {
                        Jump(Page.BASELINE, "7 дней и предыдущие 30", trailing = insights.count { it.status == "NEW" }.takeIf { it > 0 }?.toString().orEmpty())
                        HorizontalDivider()
                        Jump(Page.LINKS, "Сопоставление по дням", blue = true)
                    }
                }
                item { Label("Оценки · ${summary.totalEntries} записей") }
                if (entries.isEmpty()) item {
                    EmptyState("Пока нет оценок", "После импорта появятся средние, медианы и динамика.", Page.IMPORT.icon, "Импорт CSV") { nav.open(Page.IMPORT) }
                } else {
                    item { MetricPanel(summary.mood, entries, MaterialTheme.colorScheme.secondary) { it.mood } }
                    item { MetricPanel(summary.energy, entries, MaterialTheme.colorScheme.tertiary) { it.energy } }
                    item { MetricPanel(summary.stress, entries, LocalTones.current.rose) { it.stress } }
                }
            }
        }
    }
}

@Composable
private fun MetricPanel(metric: MetricSummary, entries: List<MoodEntryEntity>, color: Color,
                        value: (MoodEntryEntity) -> Double?) {
    val recent = entries.take(30).asReversed()
    var expanded by rememberSaveable { mutableStateOf(false) }
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp, 22.dp).background(color, CircleShape))
            Subhead(metric.label)
        }
        if (metric.count == 0) Hint("В записях нет значений этого показателя.")
        else {
            Stats("Среднее" to (metric.average?.let(::formatNumber) ?: "—"), "Медиана" to (metric.median?.let(::formatNumber) ?: "—"),
                "Оценок" to metric.count.toString())
            val series = recent.map(value)
            val valid = series.filterNotNull()
            if (valid.isNotEmpty()) {
                val min = valid.min()
                val max = valid.max()
                Canvas(Modifier.fillMaxWidth().height(76.dp).semantics {
                    contentDescription = "График по записям. Подробные значения в таблице"
                }) {
                    val margin = 5.dp.toPx()
                    val height = size.height - 2 * margin
                    for (i in 0..2) {
                        val y = margin + i * height / 2
                        drawLine(color.copy(alpha = .13f), Offset(0f,y), Offset(size.width,y), 1.dp.toPx())
                    }
                    var prior: Offset? = null
                    series.forEachIndexed { index, v ->
                        if (v == null) prior = null
                        else {
                            val x = if (series.size == 1) size.width / 2 else margin + index * (size.width - 2 * margin) / series.lastIndex
                            val y = if (max == min) size.height / 2 else margin + height * ((max - v)/(max - min)).toFloat()
                            val pos = Offset(x, y)
                            prior?.let { drawLine(color, it, pos, 2.dp.toPx(), StrokeCap.Round) }
                            drawCircle(color, 2.8.dp.toPx(), pos)
                            prior = pos
                        }
                    }
                }
            }
            Hint("График по последним записям · ${recent.size}. Пропуски оставлены пустыми.")
            Hint("Наблюдаемый диапазон за всё время · ${metric.minimum?.let(::formatNumber)}–${metric.maximum?.let(::formatNumber)}")
            Hint(metric.changeFromPreviousSeven?.let { "Изменение среднего последних 7 записей к предыдущим 7 · " + signed(it) }
                ?: "Для сравнения последних двух групп записей пока мало значений.")
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Скрыть значения" else "Значения графика") }
            if (expanded) recent.forEach { row ->
                Row {
                    Text(formatDateTime(row.occurredAtLocal), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(value(row)?.let(::formatNumber) ?: "—")
                }
            }
        }
    }
}

@Composable
private fun PersonalBaselineCard(summary: PersonalBaselineSummary) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("Личный базовый уровень", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text(
                "База: ${summary.baselineStart} — ${summary.baselineEnd}. " +
                    "Текущее окно: ${summary.recentStart} — ${summary.recentEnd}.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            BaselineMetricRow(summary.mood)
            HorizontalDivider()
            BaselineMetricRow(summary.energy)
            HorizontalDivider()
            BaselineMetricRow(summary.stress)
            Text(
                "Каждый календарный день имеет одинаковый вес. Для сравнения нужны не менее 14 дней в базовом окне и 3 дней в текущем. Границы отклонения вынесены на 1,5 межквартильного размаха за Q1 и Q3. Это личный ориентир, без клинической интерпретации.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BaselineMetricRow(metric: MetricBaselineResult) {
    val signalText = when (metric.signal) {
        BaselineSignal.INSUFFICIENT_BASELINE_DATA ->
            "Недостаточно данных для личной базы (нужно минимум ${PersonalBaselineEngine.MIN_BASELINE_DAYS} разных дней)."
        BaselineSignal.INSUFFICIENT_RECENT_DATA ->
            "Недостаточно недавних наблюдений (нужно минимум ${PersonalBaselineEngine.MIN_RECENT_DAYS} разных дней)."
        BaselineSignal.NO_BASELINE_VARIABILITY ->
            "В базовом периоде нет межквартильного разброса; отклонение не классифицируется."
        BaselineSignal.WITHIN_TYPICAL_RANGE ->
            "Среднее последних дней находится в типичном диапазоне личной базы."
        BaselineSignal.ABOVE_TYPICAL_RANGE ->
            "Среднее последних дней выше типичного диапазона личной базы."
        BaselineSignal.BELOW_TYPICAL_RANGE ->
            "Среднее последних дней ниже типичного диапазона личной базы."
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(metric.label, fontWeight = FontWeight.Medium, fontSize = 14.sp)
        Text(
            "База: ${metric.baselineDays} дней · медиана ${metric.baselineMedian?.let(::formatNumber) ?: "—"} " +
                "(Q1–Q3: ${metric.lowerQuartile?.let(::formatNumber) ?: "—"}–${metric.upperQuartile?.let(::formatNumber) ?: "—"})",
            fontSize = 14.sp
        )
        Text(
            "Текущее среднее: ${metric.recentAverage?.let(::formatNumber) ?: "—"} · " +
                "изменение к медиане: ${metric.differenceFromMedian?.let(::signed) ?: "—"} · дней: ${metric.recentDays}",
            fontSize = 14.sp
        )
        Text(signalText, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BaselineInsightsCard(
    insights: List<InsightEntity>,
    onDismiss: (String) -> Unit
) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Наблюдения по личной базе", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text(
                "Показываются только отклонения за пределами квартильных границ при достаточном числе наблюдаемых дней. Это описательные сигналы, не диагнозы и не причинные выводы.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (insights.isEmpty()) {
                Text(
                    "Пока нет наблюдений, прошедших критерии выборки и устойчивости. При недостатке данных вывод не создаётся.",
                    fontSize = 14.sp
                )
            } else {
                insights.forEach { insight ->
                    HorizontalDivider()
                    Text(insight.title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    Text(insight.description, fontSize = 14.sp)
                    Text(
                        "${insight.periodStart} — ${insight.periodEnd} · дней наблюдений: ${insight.sampleSize}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    insight.limitations?.let {
                        Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { onDismiss(insight.id) }) { Text("Скрыть") }
                    }
                }
            }
        }
    }
}

