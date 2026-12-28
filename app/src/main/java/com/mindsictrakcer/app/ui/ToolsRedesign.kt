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

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.mindsictrakcer.app.data.db.*
import com.mindsictrakcer.app.data.importer.*
import com.mindsictrakcer.app.data.yandex.YandexConnectionState
import com.mindsictrakcer.app.domain.analytics.PersonalBaselineEngine
import com.mindsictrakcer.app.domain.rules.*
import com.mindsictrakcer.app.domain.notifications.LocalNotificationPolicy
import com.mindsictrakcer.app.domain.experiments.*
import kotlinx.coroutines.launch

private fun toolFormatNumber(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.2f", value)

private fun toolFormatSavedReportTime(epochMs: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(epochMs).atZone(java.time.ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.getDefault()))
}.getOrDefault("—")
import java.time.LocalTime

private data class RuleConditionDraft(
    val metric: String = RuleMetric.MOOD.name,
    val kind: String = "COMPARE",
    val operator: String = NumericOperator.GREATER_THAN.name,
    val threshold: String = "5"
) : java.io.Serializable
@Composable
internal fun RedesignedRulesManagerCard(
    rules: List<CustomRuleEntity>,
    onSaveRule: suspend (RuleDefinition) -> Unit,
    onDeleteRule: suspend (String) -> Unit,
    onSetRuleEnabled: suspend (String, Boolean) -> Unit,
    onRunRules: suspend () -> List<RuleExecutionResult>
) {
    val scope = rememberCoroutineScope()
    var ruleName by rememberSaveable { mutableStateOf("") }
    var drafts by rememberSaveable { mutableStateOf(listOf(RuleConditionDraft())) }
    var groupOperator by rememberSaveable { mutableStateOf("AND") }
    var negateGroup by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<CustomRuleEntity?>(null) }
    var mutatingId by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<RuleExecutionResult>>(emptyList()) }
    var resultDate by remember { mutableStateOf<LocalDate?>(null) }

    fun buildDefinition(): RuleDefinition? {
        val conditions = drafts.mapIndexed { index, draft ->
            val metric = runCatching { RuleMetric.valueOf(draft.metric) }.getOrNull()
                ?: run {
                    errorMessage = "Условие ${index + 1}: неизвестная метрика."
                    return null
                }
            val operator = runCatching { NumericOperator.valueOf(draft.operator) }.getOrNull()
                ?: NumericOperator.GREATER_THAN
            when (draft.kind) {
                "COMPARE" -> {
                    val value = draft.threshold.trim().toDoubleOrNull()
                    if (value == null) {
                        errorMessage = "Условие ${index + 1}: укажи числовой порог."
                        return null
                    }
                    RuleCondition.Compare(metric, operator, value)
                }
                "PERCENT_CHANGE" -> {
                    val value = draft.threshold.trim().toDoubleOrNull()
                    if (value == null) {
                        errorMessage = "Условие ${index + 1}: укажи процент изменения."
                        return null
                    }
                    RuleCondition.PercentChange(metric, operator, value)
                }
                "ABOVE_BASELINE" -> RuleCondition.AbovePersonalBaseline(metric)
                "BELOW_BASELINE" -> RuleCondition.BelowPersonalBaseline(metric)
                else -> {
                    errorMessage = "Условие ${index + 1}: неизвестный тип."
                    return null
                }
            }
        }
        val grouped = if (groupOperator == "OR") RuleCondition.Or(conditions) else RuleCondition.And(conditions)
        val root = if (negateGroup) RuleCondition.Not(grouped) else grouped
        val definition = RuleDefinition(ruleName.trim(), root)
        val validation = RuleDefinitionValidator.validate(definition)
        if (validation != null) {
            errorMessage = validation
            return null
        }
        return definition
    }


    var composing by rememberSaveable { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    val scroll = rememberLazyListState()
    GuardBack(composing) { if (!saving) discard = true }
    if (discard) Confirm("Закрыть конструктор?", "Введённые условия не сохранятся.", "Выйти", { discard = false }) {
        composing = false
        ruleName = ""
        drafts = listOf(RuleConditionDraft())
        groupOperator = "AND"
        negateGroup = false
        errorMessage = null
        discard = false
    }
    Feed(state = scroll) {
        if (composing) item { Panel {
            Subhead("Новое правило")
            Hint("Окно проверки — 7 дней. Для сравнения берутся предыдущие 7 дней. Личная база рассчитывается для эмоциональных оценок.")
            OutlinedTextField(
                value = ruleName,
                onValueChange = { ruleName = it; errorMessage = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Название правила") }
            )
            drafts.forEachIndexed { index, draft ->
                RuleConditionDraftEditor(
                    index = index,
                    draft = draft,
                    canRemove = drafts.size > 1,
                    onChange = { updated ->
                        drafts = drafts.toMutableList().also { it[index] = updated }
                        errorMessage = null
                    },
                    onRemove = {
                        drafts = drafts.filterIndexed { i, _ -> i != index }
                        errorMessage = null
                    }
                )
            }
            if (drafts.size < RuleDefinitionValidator.MAX_CHILDREN_PER_GROUP) {
                OutlinedButton(
                    onClick = {
                        drafts = drafts + RuleConditionDraft(metric = drafts.lastOrNull()?.metric ?: RuleMetric.MOOD.name)
                    },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Добавить условие") }
            }
            RuleDropdown(
                label = "Связь условий",
                selected = groupOperator,
                options = listOf("AND" to "Все условия (AND)", "OR" to "Любое условие (OR)")
            ) {
                groupOperator = it
                errorMessage = null
            }
            OutlinedButton(
                onClick = { negateGroup = !negateGroup },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (negateGroup) "NOT включён · отменить" else "Добавить NOT ко всей группе")
            }
            errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
            Button(
                onClick = {
                    errorMessage = null
                    val definition = buildDefinition()
                    if (definition != null && !saving) {
                        scope.launch {
                            saving = true
                            try {
                                onSaveRule(definition)
                                composing = false
                                ruleName = ""
                                drafts = listOf(RuleConditionDraft())
                                groupOperator = "AND"
                                negateGroup = false
                                results = emptyList()
                            } catch (error: Exception) {
                                errorMessage = "Не удалось сохранить правило: ${error.message ?: "ошибка базы данных"}"
                            } finally {
                                saving = false
                            }
                        }
                    }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (saving) "Сохранение…" else "Сохранить правило") }

        } } else {
            item {
                Action("Создать правило", Icons.Outlined.Add) { composing = true; errorMessage = null }
                Jump(Page.AUTOMATION, "Автопроверка и тихие часы")
                errorMessage?.let { Hint(it, MaterialTheme.colorScheme.error) }
            }
            if (rules.isEmpty()) item {
                EmptyState("Пока нет правил", "Выберите показатель и условие. Совпадения появятся в центре уведомлений.", Page.RULES.icon)
            } else {
                item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (!running) scope.launch {
                        running = true
                        errorMessage = null
                        try {
                            results = onRunRules()
                            resultDate = LocalDate.now()
                        } catch (error: Exception) {
                            errorMessage = "Не удалось выполнить правила: ${error.message ?: "ошибка чтения базы"}"
                        } finally {
                            running = false
                        }
                    }
                },
                enabled = !running && rules.any { it.enabled },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (running) "Проверяем…" else "Запустить активные правила") }
            if (results.isNotEmpty()) {
                Text("Результат проверки · ${resultDate ?: "—"}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                results.forEach { result ->
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = when {
                                !result.requiredMetricsAvailable -> MaterialTheme.colorScheme.surfaceVariant
                                result.matched -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surface
                            }
                        )
                    ) {
                        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(result.ruleName, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                            Text(
                                when {
                                    !result.requiredMetricsAvailable -> "Недостаточно данных"
                                    result.matched -> "Условие выполнено"
                                    else -> "Условие не выполнено"
                                },
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = if (result.matched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(result.explanation, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

                } }
                item { Label("Сохранённые · ${rules.size}") }
                items(rules, key = { it.id }) { rule ->
                    Panel {
                        Hint(if (rule.enabled) "Активно" else "Отключено")
                        Text(rule.name, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        val summary = runCatching {
                            describeRuleCondition(RuleDefinitionCodec.decode(rule.conditionJson).condition)
                        }.getOrDefault("Некорректное сохранённое условие")
                        Text(
                            summary,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                enabled = mutatingId == null,
                                onClick = {
                                    scope.launch {
                                        mutatingId = rule.id
                                        errorMessage = null
                                        try {
                                            onSetRuleEnabled(rule.id, !rule.enabled)
                                        } catch (error: Exception) {
                                            errorMessage = error.message ?: "Не удалось изменить состояние правила."
                                        } finally {
                                            mutatingId = null
                                        }
                                    }
                                }
                            ) { Text(if (rule.enabled) "Отключить" else "Включить") }
                            TextButton(
                                enabled = mutatingId == null,
                                onClick = { pendingDelete = rule }
                            ) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                        }

                    }
                }
            }
        }
    }

    pendingDelete?.let { rule ->
        AlertDialog(
            onDismissRequest = { if (mutatingId != rule.id) pendingDelete = null },
            title = { Text("Удалить правило?") },
            text = { Text("«${rule.name}» будет удалено. История записей и другие правила не изменятся.") },
            confirmButton = {
                TextButton(
                    enabled = mutatingId != rule.id,
                    onClick = {
                        scope.launch {
                            mutatingId = rule.id
                            errorMessage = null
                            try {
                                onDeleteRule(rule.id)
                                results = results.filterNot { it.ruleId == rule.id }
                                pendingDelete = null
                            } catch (error: Exception) {
                                errorMessage = "Не удалось удалить правило: ${error.message ?: "ошибка базы данных"}"
                            } finally {
                                mutatingId = null
                            }
                        }
                    }
                ) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(
                    enabled = mutatingId != rule.id,
                    onClick = { pendingDelete = null }
                ) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun RuleConditionDraftEditor(
    index: Int,
    draft: RuleConditionDraft,
    canRemove: Boolean,
    onChange: (RuleConditionDraft) -> Unit,
    onRemove: () -> Unit
) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Условие ${index + 1}", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                if (canRemove) TextButton(onClick = onRemove) { Text("Убрать") }
            }
            RuleDropdown(
                label = "Показатель",
                selected = draft.metric,
                options = RuleMetric.values().map { it.name to ruleMetricLabel(it) },
                onSelect = { onChange(draft.copy(metric = it)) }
            )
            RuleDropdown(
                label = "Тип условия",
                selected = draft.kind,
                options = listOf(
                    "COMPARE" to "Сравнить с числом",
                    "PERCENT_CHANGE" to "Изменение к прошлому периоду (%)",
                    "ABOVE_BASELINE" to "Выше личной базы",
                    "BELOW_BASELINE" to "Ниже личной базы"
                ),
                onSelect = { onChange(draft.copy(kind = it)) }
            )
            if (draft.kind == "COMPARE" || draft.kind == "PERCENT_CHANGE") {
                RuleDropdown(
                    label = "Оператор",
                    selected = draft.operator,
                    options = listOf(
                        NumericOperator.GREATER_THAN.name to "Больше",
                        NumericOperator.GREATER_OR_EQUAL.name to "Не меньше",
                        NumericOperator.LESS_THAN.name to "Меньше",
                        NumericOperator.LESS_OR_EQUAL.name to "Не больше",
                        NumericOperator.EQUAL.name to "Равно"
                    ),
                    onSelect = { onChange(draft.copy(operator = it)) }
                )
                OutlinedTextField(
                    value = draft.threshold,
                    onValueChange = { onChange(draft.copy(threshold = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(if (draft.kind == "PERCENT_CHANGE") "Изменение, %" else "Пороговое значение") }
                )
            } else {
                Text(
                    "Порог берётся из персонального базового периода. Нужны минимум ${PersonalBaselineEngine.MIN_BASELINE_DAYS} наблюдаемых дней.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RuleDropdown(
    label: String,
    selected: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val currentLabel = options.firstOrNull { it.first == selected }?.second ?: "Не выбрано"
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("$label: $currentLabel")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, title) ->
                DropdownMenuItem(
                    text = { Text(title) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    }
                )
            }
        }
    }
}

private fun ruleMetricLabel(metric: RuleMetric): String = when (metric) {
    RuleMetric.LISTENING_EVENTS -> "Музыкальные события"
    RuleMetric.UNIQUE_TRACKS -> "Уникальные треки"
    RuleMetric.UNIQUE_ARTISTS -> "Уникальные исполнители"
    RuleMetric.MOOD -> "Настроение"
    RuleMetric.ENERGY -> "Энергия"
    RuleMetric.STRESS -> "Стресс"
}

private fun describeRuleCondition(condition: RuleCondition): String = when (condition) {
    is RuleCondition.Compare -> "${ruleMetricLabel(condition.metric)} ${ruleOperatorLabel(condition.operator)} ${toolFormatNumber(condition.threshold)}"
    is RuleCondition.PercentChange -> "Изменение ${ruleMetricLabel(condition.metric)} ${ruleOperatorLabel(condition.operator)} ${toolFormatNumber(condition.thresholdPercent)}%"
    is RuleCondition.AbovePersonalBaseline -> "${ruleMetricLabel(condition.metric)} выше личной базы"
    is RuleCondition.BelowPersonalBaseline -> "${ruleMetricLabel(condition.metric)} ниже личной базы"
    is RuleCondition.And -> condition.conditions.joinToString(" И ") { describeRuleCondition(it) }
    is RuleCondition.Or -> condition.conditions.joinToString(" ИЛИ ") { describeRuleCondition(it) }
    is RuleCondition.Not -> "НЕ (${describeRuleCondition(condition.condition)})"
}

private fun ruleOperatorLabel(operator: NumericOperator): String = when (operator) {
    NumericOperator.GREATER_THAN -> ">"
    NumericOperator.GREATER_OR_EQUAL -> "≥"
    NumericOperator.LESS_THAN -> "<"
    NumericOperator.LESS_OR_EQUAL -> "≤"
    NumericOperator.EQUAL -> "="
}
private fun notificationCategoryLabel(category: String): String = when (category) {
    "RULE_PENDING" -> "Правило · ожидает системной доставки"
    "RULE" -> "Правило · доставлено"
    else -> category
}

@Composable
internal fun RedesignedNotificationCenterCard(
    items: List<NotificationHistoryEntity>,
    onMarkRead: suspend (String) -> Unit,
    onDelete: suspend (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var busyId by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val nav = LocalNav.current
    val unreadCount = items.count { !it.read }

    var deletion by remember { mutableStateOf<NotificationHistoryEntity?>(null) }
    deletion?.let { n ->
        Confirm("Удалить сообщение?", n.title, "Удалить", { deletion = null }) {
            deletion = null
            scope.launch {
                busyId = n.id
                try { onDelete(n.id) }
                catch (e: Exception) { errorMessage = "Не удалось удалить сообщение" }
                finally { busyId = null }
            }
        }
    }
    Feed {
        item {
            Panel(tint = MaterialTheme.colorScheme.primaryContainer) {
                Subhead("Непрочитанных · $unreadCount")
                Hint("Показаны последние ${LocalNotificationPolicy.NOTIFICATION_CENTER_LIMIT} локальных сообщений.")
                Jump(Page.AUTOMATION, "Разрешения и тихие часы", "Настроить уведомления")
            }
            errorMessage?.let { Hint(it, MaterialTheme.colorScheme.error) }
        }
        if (items.isEmpty()) item {
            EmptyState("Сообщений пока нет", "Здесь появятся совпадения после ручной или автоматической проверки правил.",
                Page.INBOX.icon, "Открыть правила") { nav.open(Page.RULES) }
        }
        items(items, key = { it.id }) { notification ->
            Panel {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                notification.title,
                                fontWeight = if (notification.read) FontWeight.Normal else FontWeight.SemiBold,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                if (notification.read) "Прочитано" else "Новое",
                                color = if (notification.read) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                fontSize = 12.sp
                            )
                        }
                        Text(notification.body, fontSize = 14.sp)
                        Text(
                            "${notificationCategoryLabel(notification.category)} · ${toolFormatSavedReportTime(notification.sentAtEpochMs)}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column {
                            if (!notification.read) {
                                TextButton(
                                    enabled = busyId == null,
                                    onClick = {
                                        scope.launch {
                                            busyId = notification.id
                                            errorMessage = null
                                            try {
                                                onMarkRead(notification.id)
                                            } catch (error: Exception) {
                                                errorMessage = error.message ?: "Не удалось отметить сообщение."
                                            } finally {
                                                busyId = null
                                            }
                                        }
                                    }
                                ) { Text("Отметить прочитанным") }
                            }

                            TextButton(enabled = busyId == null, onClick = { deletion = notification }) {
                                Text("Удалить", color = MaterialTheme.colorScheme.error)
                            }
                        }
            }
        }
    }
}

@Composable
internal fun RedesignedExperimentManagerCard(
    experiments: List<ExperimentEntity>,
    onSaveExperiment: suspend (String?, ExperimentDefinition) -> Unit,
    onRunExperiment: suspend (ExperimentEntity) -> Unit,
    onDeleteExperiment: suspend (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var hypothesis by rememberSaveable { mutableStateOf("") }
    var startDate by rememberSaveable { mutableStateOf(LocalDate.now().minusDays(29).toString()) }
    var endDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var predictor by rememberSaveable { mutableStateOf(ExperimentPredictor.LISTENING_EVENTS.name) }
    var outcome by rememberSaveable { mutableStateOf(ExperimentOutcome.MOOD.name) }
    var lagDays by rememberSaveable { mutableStateOf("0") }
    var minSample by rememberSaveable { mutableStateOf(ExperimentEngine.MIN_SAMPLE_DAYS.toString()) }
    var minimumSpearman by rememberSaveable { mutableStateOf("0.30") }
    var saving by remember { mutableStateOf(false) }
    var runningId by remember { mutableStateOf<String?>(null) }
    var deletingId by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<ExperimentEntity?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun clearForm() {
        editingId = null
        title = ""
        hypothesis = ""
        startDate = LocalDate.now().minusDays(29).toString()
        endDate = LocalDate.now().toString()
        predictor = ExperimentPredictor.LISTENING_EVENTS.name
        outcome = ExperimentOutcome.MOOD.name
        lagDays = "0"
        minSample = ExperimentEngine.MIN_SAMPLE_DAYS.toString()
        minimumSpearman = "0.30"
        errorMessage = null
    }

    fun buildDefinition(): ExperimentDefinition? {
        val start = runCatching { LocalDate.parse(startDate.trim()) }.getOrNull()
            ?: run {
                errorMessage = "Начальная дата должна быть в формате ГГГГ-ММ-ДД."
                return null
            }
        val end = runCatching { LocalDate.parse(endDate.trim()) }.getOrNull()
            ?: run {
                errorMessage = "Конечная дата должна быть в формате ГГГГ-ММ-ДД."
                return null
            }
        val lag = lagDays.trim().toIntOrNull()
            ?: run {
                errorMessage = "Лаг должен быть целым числом дней."
                return null
            }
        val sample = minSample.trim().toIntOrNull()
            ?: run {
                errorMessage = "Минимум наблюдений должен быть целым числом."
                return null
            }
        val threshold = minimumSpearman.trim().replace(',', '.').toDoubleOrNull()
            ?: run {
                errorMessage = "Порог Spearman должен быть числом от 0 до 1."
                return null
            }
        val predictorValue = runCatching { ExperimentPredictor.valueOf(predictor) }.getOrNull()
            ?: run {
                errorMessage = "Неизвестный музыкальный признак."
                return null
            }
        val outcomeValue = runCatching { ExperimentOutcome.valueOf(outcome) }.getOrNull()
            ?: run {
                errorMessage = "Неизвестная эмоциональная метрика."
                return null
            }
        val definition = ExperimentDefinition(
            title = title.trim(),
            hypothesis = hypothesis.trim(),
            startDate = start,
            endDate = end,
            predictor = predictorValue,
            outcome = outcomeValue,
            lagDays = lag,
            minimumSampleDays = sample,
            minimumAbsoluteSpearman = threshold
        )
        val validation = ExperimentEngine.validate(definition)
        if (validation != null) {
            errorMessage = validation
            return null
        }
        return definition
    }


    var composing by rememberSaveable { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    var confirmChange by remember { mutableStateOf(false) }
    val scroll = rememberLazyListState()
    GuardBack(composing) { if (!saving) discard = true }
    if (discard) Confirm("Выйти из редактора?", "Изменения не сохранятся.", "Выйти", { discard = false }) {
        clearForm()
        composing = false
        discard = false
    }
    fun submit() {
                    errorMessage = null
                    val definition = buildDefinition()
                    if (definition != null && !saving) {
                        scope.launch {
                            saving = true
                            try {
                                onSaveExperiment(editingId, definition)
                                composing = false
                                clearForm()
                            } catch (error: Exception) {
                                errorMessage = "Не удалось сохранить эксперимент: ${error.message ?: "ошибка базы данных"}"
                            } finally {
                                saving = false
                            }
                        }
                    }

    }
    if (confirmChange) Confirm("Сбросить прежний результат?", "После сохранения параметров потребуется новый расчёт.",
        "Сохранить изменения", { confirmChange = false }) { confirmChange = false; submit() }
    Feed(state = scroll) {
        if (composing) item { Panel {
            Subhead(if (editingId == null) "Новая гипотеза" else "Изменить эксперимент")
            Hint("Сравнение по календарным дням. Связь показателей не доказывает причинность.")
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorMessage = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Название эксперимента") }
            )
            OutlinedTextField(
                value = hypothesis,
                onValueChange = { hypothesis = it; errorMessage = null },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                label = { Text("Гипотеза") }
            )

            Label("Период")
            DateField("Начало", startDate) { startDate = it; errorMessage = null }
            DateField("Конец", endDate) { endDate = it; errorMessage = null }
            Label("Показатели")
            RuleDropdown(
                label = "Музыкальный признак",
                selected = predictor,
                options = listOf(
                    ExperimentPredictor.LISTENING_EVENTS.name to "Число музыкальных событий",
                    ExperimentPredictor.UNIQUE_TRACKS.name to "Уникальные треки",
                    ExperimentPredictor.UNIQUE_ARTISTS.name to "Уникальные исполнители"
                ),
                onSelect = { predictor = it }
            )
            RuleDropdown(
                label = "Эмоциональный результат",
                selected = outcome,
                options = listOf(
                    ExperimentOutcome.MOOD.name to "Настроение",
                    ExperimentOutcome.ENERGY.name to "Энергия",
                    ExperimentOutcome.STRESS.name to "Стресс"
                ),
                onSelect = { outcome = it }
            )
            Label("Критерий")
            OutlinedTextField(
                value = lagDays,
                onValueChange = { lagDays = it; errorMessage = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Лаг в календарных днях (−30…+30)") },
                supportingText = { Text("Положительный лаг: музыка предшествует эмоциональной оценке.") }
            )
            OutlinedTextField(
                value = minSample,
                onValueChange = { minSample = it; errorMessage = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Минимум сопоставленных дней (8…365)") }
            )
            OutlinedTextField(
                value = minimumSpearman,
                onValueChange = { minimumSpearman = it; errorMessage = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Минимальный |Spearman| (0…1)") }
            )
            errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }

            Action(if (saving) "Сохранение…" else "Сохранить", enabled = !saving) {
                val old = experiments.find { it.id == editingId }
                val hasResult = old?.let { runCatching { ExperimentSnapshotCodec.decode(it.configurationJson).result }.getOrNull() } != null
                if (buildDefinition() != null) {
                    if (hasResult) confirmChange = true else submit()
                }
            }
        } } else {
            item {
                Action("Создать эксперимент", Icons.Outlined.Add) { clearForm(); composing = true }
                errorMessage?.let { Hint(it, MaterialTheme.colorScheme.error) }
            }
            if (experiments.isEmpty()) item {
                EmptyState("Как связаны музыка и оценки?", "Сформулируйте гипотезу, задайте период и выберите два показателя для сравнения.", Page.EXPERIMENTS.icon)
            }
            items(experiments, key = { it.id }) { experiment ->
                val snapshot = runCatching { ExperimentSnapshotCodec.decode(experiment.configurationJson) }.getOrNull()
                Panel {
                        Text(experiment.title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text(
                            experiment.hypothesis,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${experiment.periodStart ?: "—"} — ${experiment.periodEnd ?: "—"} · статус: ${experimentStatusLabel(snapshot?.result?.status, experiment.status)}",
                            fontSize = 14.sp
                        )
                        if (snapshot?.result != null) {
                            val result = snapshot.result
                            Text(
                                "n=${result.sampleSize} · Pearson ${result.pearson?.let(::toolFormatNumber) ?: "—"} · " +
                                    "Spearman ${result.spearman?.let(::toolFormatNumber) ?: "—"} · ${evidenceLabel(result.evidenceLevel)}",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(result.explanation, fontSize = 14.sp)
                        } else if (snapshot == null) {
                            Text(
                                "Снимок эксперимента не удалось прочитать. Его исходные поля сохранены.",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Text(
                                "Параметры сохранены, результат ещё не рассчитан.",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column {
                            TextButton(
                                enabled = snapshot != null && runningId == null && deletingId == null && !saving,
                                onClick = {
                                    val def = snapshot?.definition ?: return@TextButton
                                    editingId = experiment.id
                                    composing = true
                                    scope.launch { scroll.scrollToItem(0) }
                                    title = def.title
                                    hypothesis = def.hypothesis
                                    startDate = def.startDate.toString()
                                    endDate = def.endDate.toString()
                                    predictor = def.predictor.name
                                    outcome = def.outcome.name
                                    lagDays = def.lagDays.toString()
                                    minSample = def.minimumSampleDays.toString()
                                    minimumSpearman = def.minimumAbsoluteSpearman.toString()
                                    errorMessage = null
                                }
                            ) { Text("Изменить") }
                            TextButton(
                                enabled = snapshot != null && runningId == null,
                                onClick = {
                                    if (runningId == null) scope.launch {
                                        runningId = experiment.id
                                        errorMessage = null
                                        try {
                                            onRunExperiment(experiment)
                                        } catch (error: Exception) {
                                            errorMessage = "Не удалось выполнить эксперимент: ${error.message ?: "ошибка анализа"}"
                                        } finally {
                                            runningId = null
                                        }
                                    }
                                }
                            ) { Text(if (runningId == experiment.id) "Расчёт…" else "Запустить / пересчитать") }
                            TextButton(
                                enabled = deletingId == null && runningId == null,
                                onClick = { pendingDelete = experiment }
                            ) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                        }

                }
            }
        }
    }
    pendingDelete?.let { experiment ->
        AlertDialog(
            onDismissRequest = { if (deletingId != experiment.id) pendingDelete = null },
            title = { Text("Удалить эксперимент?") },
            text = { Text("«${experiment.title}» и его сохранённый результат будут удалены. Исходные данные не изменятся.") },
            confirmButton = {
                TextButton(
                    enabled = deletingId != experiment.id,
                    onClick = {
                        scope.launch {
                            deletingId = experiment.id
                            errorMessage = null
                            try {
                                onDeleteExperiment(experiment.id)
                                if (editingId == experiment.id) clearForm()
                                pendingDelete = null
                            } catch (error: Exception) {
                                errorMessage = error.message ?: "Не удалось удалить эксперимент."
                            } finally {
                                deletingId = null
                            }
                        }
                    }
                ) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(
                    enabled = deletingId != experiment.id,
                    onClick = { pendingDelete = null }
                ) { Text("Отмена") }
            }
        )
    }
}

private fun experimentStatusLabel(result: ExperimentResultStatus?, storedStatus: String): String = when (result) {
    ExperimentResultStatus.INSUFFICIENT_DATA -> "недостаточно данных"
    ExperimentResultStatus.NO_VARIABILITY -> "нет вариации"
    ExperimentResultStatus.CRITERION_MET -> "критерий выполнен"
    ExperimentResultStatus.CRITERION_NOT_MET -> "критерий не достигнут"
    null -> if (storedStatus == "DRAFT") "черновик" else storedStatus
}

private fun evidenceLabel(level: com.mindsictrakcer.app.domain.analytics.EvidenceLevel): String = when (level) {
    com.mindsictrakcer.app.domain.analytics.EvidenceLevel.INSUFFICIENT -> "недостаточно"
    com.mindsictrakcer.app.domain.analytics.EvidenceLevel.PRELIMINARY -> "предварительно"
    com.mindsictrakcer.app.domain.analytics.EvidenceLevel.EXPLORATORY -> "исследовательский"
    com.mindsictrakcer.app.domain.analytics.EvidenceLevel.STABILITY_REVIEW -> "нужна проверка стабильности"
}

