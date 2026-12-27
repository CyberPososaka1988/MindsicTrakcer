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
import com.mindsictrakcer.app.domain.rules.*
import com.mindsictrakcer.app.domain.notifications.LocalNotificationPolicy
import com.mindsictrakcer.app.domain.experiments.*
import kotlinx.coroutines.launch
import java.time.LocalTime

@Composable
internal fun ToolScreen(
    page: Page,
    diagnostic: (String) -> String,
    entryCount: Int,
    latestBatch: com.mindsictrakcer.app.data.db.ImportBatchEntity?,
    preview: CsvImportPreview?,
    customRules: List<CustomRuleEntity>,
    notificationHistory: List<NotificationHistoryEntity>,
    experiments: List<ExperimentEntity>,
    automaticRuleChecksEnabled: Boolean,
    ruleCheckInterval: String,
    notificationQuietHoursEnabled: Boolean,
    notificationQuietHoursStart: String,
    notificationQuietHoursEnd: String,
    systemNotificationsAllowed: Boolean,
    onSaveRuleAutomationSettings: suspend (Boolean, Boolean, String, String, String) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSaveExperiment: suspend (String?, ExperimentDefinition) -> Unit,
    onRunExperiment: suspend (ExperimentEntity) -> Unit,
    onDeleteExperiment: suspend (String) -> Unit,
    onSaveRule: suspend (RuleDefinition) -> Unit,
    onDeleteRule: suspend (String) -> Unit,
    onSetRuleEnabled: suspend (String, Boolean) -> Unit,
    onRunRules: suspend () -> List<RuleExecutionResult>,
    onMarkNotificationRead: suspend (String) -> Unit,
    onDeleteNotification: suspend (String) -> Unit,
    busy: Boolean,
    statusMessage: String?,
    onChooseCsv: () -> Unit,
    onConfirmImport: () -> Unit,
    onCancelPreview: () -> Unit,
    onApplyColumnMapping: (CsvColumnMapping) -> Unit,
    onCreateBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onReportError: (String) -> Unit,
    yandexState: YandexConnectionState,
    hasSavedYandexToken: Boolean,
    syncInterval: String,
    onSaveSyncInterval: (String) -> Unit,
    onRetryYandexValidation: () -> Unit,
    onConnectYandex: (String) -> Unit,
    onSyncYandex: () -> Unit,
    onDisconnectYandex: () -> Unit
) {
    var tokenInput by remember { mutableStateOf("") }
    var replaceToken by rememberSaveable { mutableStateOf(false) }
    var intervalInput by rememberSaveable(syncInterval) { mutableStateOf(syncInterval) }
    var intervalError by remember { mutableStateOf<String?>(null) }
    var showColumnMappingEditor by remember(preview) { mutableStateOf(preview?.mappingError != null) }
    var columnMappingDraft by remember(preview) { mutableStateOf(preview?.columnMapping ?: CsvColumnMapping()) }
    var errorDescription by rememberSaveable { mutableStateOf("") }

    val nav = LocalNav.current
    val context = LocalContext.current
    var confirmDisconnect by remember { mutableStateOf(false) }
    if (confirmDisconnect) Confirm("Отключить Яндекс Музыку?",
        "Токен будет удалён с устройства. Сохранённая история останется доступной.",
        "Отключить", { confirmDisconnect = false }) {
        confirmDisconnect = false
        tokenInput = ""
        replaceToken = false
        onDisconnectYandex()
    }
    when (page) {
        Page.SETTINGS -> {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= 800.dp
                val overview: @Composable () -> Unit = {
                    Label("Интерфейс")
                    Panel {
                        Jump(Page.DASHBOARD, "Состав и порядок блоков")
                        HorizontalDivider()
                        Hint("Светлая или тёмная тема выбирается в Android.")
                    }
                    Label("Источники")
                    Panel {
                        Jump(Page.ACCOUNT, connectionTitle(yandexState), blue = true)
                        HorizontalDivider()
                        Jump(Page.IMPORT, "Mind Tracker · записей $entryCount")
                    }
                }
                val other: @Composable () -> Unit = {
                    Label("Автоматизация")
                    Panel {
                        Jump(Page.AUTOMATION, if (automaticRuleChecksEnabled) "Проверка через $ruleCheckInterval · тихие часы"
                            else "Расписание, тихие часы, разрешения", "Проверки и уведомления")
                    }
                    Label("Данные и помощь")
                    Panel {
                        Jump(Page.BACKUP, "Создание и восстановление ZIP", blue = true)
                        HorizontalDivider()
                        Jump(Page.ABOUT, "Версия и диагностика")
                    }
                }
                if (wide) Row {
                    Feed(Modifier.weight(1f)) { item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { overview() } } }
                    Feed(Modifier.weight(1f)) { item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { other() } } }
                } else Feed {
                    item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { overview() } }
                    item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { other() } }
                }
            }
        }
        Page.INTERVAL -> Feed {
            item { Panel(tint = MaterialTheme.colorScheme.tertiaryContainer) {
                Glyph(Page.INTERVAL.icon, blue = true)
                Subhead("История Яндекс Музыки")
                Hint("Автоматическое обновление требует подключения к сети. Уведомления правил настраиваются отдельно.")
            } }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Интервал обновления", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Период HH:MM:SS · максимум 336 часов. WorkManager запускает задачу приблизительно: Android может отложить её в энергосбережении.", fontSize = 14.sp)
                    OutlinedTextField(value = intervalInput, onValueChange = { intervalInput = it; intervalError = null }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Интервал HH:MM:SS") })
                    runCatching { SyncInterval.parse(intervalInput) }.getOrNull()?.let { interval ->
                        if (interval.requiresSystemDelayNotice) Text("Система не запускает периодические задачи чаще одного раза в 15 минут; фактический интервал будет увеличен.", fontSize = 14.sp, color = MaterialTheme.colorScheme.tertiary)
                    }
                    intervalError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
                    Button(onClick = { runCatching { SyncInterval.parse(intervalInput) }.onSuccess { onSaveSyncInterval(intervalInput.trim()) }.onFailure { intervalError = it.message ?: "Некорректный интервал." } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Сохранить интервал") }
                    Text("Сейчас: $syncInterval", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        }
        Page.AUTOMATION -> Feed {
        item {
            RuleAutomationSettingsCard(
                automaticEnabled = automaticRuleChecksEnabled,
                interval = ruleCheckInterval,
                quietHoursEnabled = notificationQuietHoursEnabled,
                quietStart = notificationQuietHoursStart,
                quietEnd = notificationQuietHoursEnd,
                systemNotificationsAllowed = systemNotificationsAllowed,
                onSave = onSaveRuleAutomationSettings,
                onRequestPermission = onRequestNotificationPermission
            )
        }
        }
        Page.RULES ->
            RulesManagerCard(
                rules = customRules,
                onSaveRule = onSaveRule,
                onDeleteRule = onDeleteRule,
                onSetRuleEnabled = onSetRuleEnabled,
                onRunRules = onRunRules
            )

        Page.INBOX ->
            NotificationCenterCard(
                items = notificationHistory,
                onMarkRead = onMarkNotificationRead,
                onDelete = onDeleteNotification
            )

        Page.EXPERIMENTS ->
            ExperimentManagerCard(
                experiments = experiments,
                onSaveExperiment = onSaveExperiment,
                onRunExperiment = onRunExperiment,
                onDeleteExperiment = onDeleteExperiment
            )

        Page.IMPORT -> Feed {
            if (preview == null) {
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Mind Tracker", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Выберите CSV из Mind Tracker. Сохраняются только настроение, энергия и стресс. Перед импортом можно проверить колонки.", fontSize = 14.sp)
                    Button(onClick = onChooseCsv, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Выбрать CSV") }
                    if (entryCount > 0) Text("В базе: $entryCount записей", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
            }
            if (!statusMessage.isNullOrBlank()) item {
                Panel(tint = MaterialTheme.colorScheme.primaryContainer) { Text(statusMessage) }
            }
        if (preview != null) {
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Предварительный просмотр", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text(preview.sourceFileName, fontSize = 14.sp)
                        Text("Строк с данными: ${preview.totalDataRows}")
                        Text("Распознано: ${preview.acceptedRows.size} · пропущено: ${preview.skippedRows}")
                        if (preview.acceptedRows.isEmpty() && preview.mappingError == null) {
                            Text(
                                "Нет пригодных строк для импорта. Проверьте выбранные колонки и формат даты/времени; импортировать пустой результат нельзя.",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 14.sp
                            )
                        }
                        if (preview.mappingError != null) {
                            Text(
                                "Автоматическое сопоставление требует уточнения. Импорт пока заблокирован, данные не записаны.",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 14.sp
                            )
                        } else {
                            Text("Настроение: ${rangeText(preview.moodRange)}")
                            Text("Энергия: ${rangeText(preview.energyRange)}")
                            Text("Стресс: ${rangeText(preview.stressRange)}")
                            Text("Диапазоны показывают только наблюдаемые значения и не считаются границами исходной шкалы.", fontSize = 14.sp)
                        }
                        if (showColumnMappingEditor) {
                            HorizontalDivider()
                            Text("Сопоставление колонок", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(
                                "Выберите дату и время и хотя бы один показатель. Дополнительные поля CSV не сохраняются.",
                                fontSize = 14.sp
                            )
                            CsvColumnMappingSelector(
                                label = "Дата и время (одна колонка)",
                                headers = preview.headers,
                                selectedIndex = columnMappingDraft.dateTimeIndex
                            ) { selected ->
                                columnMappingDraft = columnMappingDraft.copy(
                                    dateTimeIndex = selected,
                                    dateIndex = null,
                                    timeIndex = null
                                )
                            }
                            CsvColumnMappingSelector(
                                label = "Дата (отдельная колонка)",
                                headers = preview.headers,
                                selectedIndex = columnMappingDraft.dateIndex
                            ) { selected ->
                                columnMappingDraft = columnMappingDraft.copy(
                                    dateTimeIndex = null,
                                    dateIndex = selected
                                )
                            }
                            CsvColumnMappingSelector(
                                label = "Время (отдельная колонка)",
                                headers = preview.headers,
                                selectedIndex = columnMappingDraft.timeIndex
                            ) { selected ->
                                columnMappingDraft = columnMappingDraft.copy(
                                    dateTimeIndex = null,
                                    timeIndex = selected
                                )
                            }
                            CsvColumnMappingSelector(
                                label = "Настроение",
                                headers = preview.headers,
                                selectedIndex = columnMappingDraft.moodIndex
                            ) { columnMappingDraft = columnMappingDraft.copy(moodIndex = it) }
                            CsvColumnMappingSelector(
                                label = "Энергия",
                                headers = preview.headers,
                                selectedIndex = columnMappingDraft.energyIndex
                            ) { columnMappingDraft = columnMappingDraft.copy(energyIndex = it) }
                            CsvColumnMappingSelector(
                                label = "Стресс",
                                headers = preview.headers,
                                selectedIndex = columnMappingDraft.stressIndex
                            ) { columnMappingDraft = columnMappingDraft.copy(stressIndex = it) }
                            Button(
                                onClick = { onApplyColumnMapping(columnMappingDraft) },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Применить сопоставление") }
                            OutlinedButton(
                                onClick = {
                                    columnMappingDraft = preview.columnMapping
                                    showColumnMappingEditor = false
                                },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Отменить настройку колонок") }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    columnMappingDraft = preview.columnMapping
                                    showColumnMappingEditor = true
                                },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Изменить сопоставление колонок") }
                        }
                        if (preview.warnings.isNotEmpty()) {
                            HorizontalDivider()
                            Text("Предупреждения", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            preview.warnings.take(5).forEach { Text("• $it", fontSize = 14.sp) }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onConfirmImport,
                                enabled = !busy && !showColumnMappingEditor &&
                                    preview.mappingError == null && preview.acceptedRows.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Импортировать") }
                            OutlinedButton(onClick = onCancelPreview, enabled = !busy) { Text("Отмена") }
                        }
                    }
                }
            }
        }
        if (latestBatch != null) item {
            Text("Последний импорт: ${latestBatch.insertedRows} добавлено, ${latestBatch.duplicateRows} дубликатов, ${latestBatch.skippedRows} пропущено.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f))
        }

        }
        Page.ACCOUNT -> Feed {
            item { Panel { Jump(Page.INTERVAL, "Интервал · $syncInterval", blue = true) } }
            item { Panel {
                Glyph(Page.ACCOUNT.icon, blue = true)
                Subhead("Подключение")
                    when (val state = yandexState) {
                        YandexConnectionState.NotConfigured -> Text("Аккаунт не подключён.", fontSize = 14.sp)
                        YandexConnectionState.NeedsAuthorization -> Text("Токен недействителен или доступ отозван. Введите новый токен.", fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
                        is YandexConnectionState.Ready -> Text("Подключено: ${state.accountLabel ?: "аккаунт Яндекса"}", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                        is YandexConnectionState.Unavailable -> Hint(state.reason, if (state.reason.startsWith("Проверяем")) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
                    }
                    val canUseStoredToken = yandexState is YandexConnectionState.Ready || (hasSavedYandexToken && yandexState is YandexConnectionState.Unavailable)
                    if (!canUseStoredToken || replaceToken) {
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("OAuth-токен Яндекс Музыки") },
                            visualTransformation = PasswordVisualTransformation()
                        )
                        Button(
                            onClick = {
                                val candidate = tokenInput
                                tokenInput = ""
                                replaceToken = false
                                onConnectYandex(candidate)
                            },
                            enabled = tokenInput.isNotBlank() && !busy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Проверить и подключить") }
                        Text("Токен передаётся только API Яндекса по HTTPS и сохраняется на устройстве через Android Keystore.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                    } else {
                        if (yandexState is YandexConnectionState.Unavailable) {
                            Text("Сохранённый токен не удалён. Проверка API временно недоступна; повторный ввод не требуется.", fontSize = 14.sp)
                            OutlinedButton(onClick = onRetryYandexValidation, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Повторить проверку подключения") }
                        }
                        Button(onClick = onSyncYandex, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text("Обновить историю")
                        }
                        OutlinedButton(onClick = { replaceToken = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text("Заменить токен")
                        }
                    }
                    if (replaceToken) TextButton(onClick = { tokenInput = ""; replaceToken = false }) { Text("Отмена") }
                    if (hasSavedYandexToken || yandexState is YandexConnectionState.Ready) TextButton(
                        onClick = { confirmDisconnect = true }, enabled = !busy
                    ) { Text("Отключить и удалить токен", color = MaterialTheme.colorScheme.error) }
            } }
            item { Hint("История доступна по дням. Яндекс не гарантирует полноту и время каждого события. Повторы в один день могут определяться неточно.") }
        }
        Page.BACKUP -> Feed {
            item {
                Panel(tint = MaterialTheme.colorScheme.tertiaryContainer) {
                    Glyph(Page.BACKUP.icon, blue = true)
                    Subhead("Локальная копия")
                    Hint("В архив входят база, порядок блоков и интервал синхронизации. Токен, расписание правил и тихие часы не переносятся.")
                    Hint("ZIP не зашифрован. Храните его в надёжном месте.", LocalTones.current.warning)
                    Action("Создать ZIP", Icons.Outlined.Save, !busy, onClick = onCreateBackup)
                }
            }
            item { Panel {
                Subhead("Восстановление")
                Hint("Выберите архив. Перед заменой базы приложение попросит подтверждение и затем проверит архив и контрольную сумму.")
                Action("Выбрать архив", Icons.Outlined.FolderOpen, !busy, secondary = true, onClick = onRestoreBackup)
            } }
        }
        Page.ABOUT -> Feed {
            item { Panel {
                Glyph(Icons.Outlined.GraphicEq)
                Subhead("Mindsic Trakcer")
                Hint("Версия " + context.packageManager.getPackageInfo(context.packageName, 0).versionName)
                Text("Музыка, эмоциональные оценки и метки в одном локальном журнале.")
                Hint("Данные хранятся на устройстве. Интернет нужен для получения истории Яндекс Музыки. Анализ выполняется локально.")
            } }
            item { Panel { Jump(Page.DIAGNOSTIC, "Проверить и отправить технический отчёт") } }
        }
        Page.DIAGNOSTIC -> Feed {
            item { Panel {
                Subhead("Что произошло?")
                Hint("Не вставляйте токен и личные записи. Описание отправится целиком через выбранное приложение.")
                OutlinedTextField(errorDescription, { errorDescription = it }, Modifier.fillMaxWidth(),
                    minLines = 4, label = { Text("Описание проблемы") })
            } }
            item {
                val report = remember(errorDescription, entryCount) { diagnostic(errorDescription) }
                Panel {
                    Subhead("Предпросмотр отчёта")
                    Hint(report)
                    Action("Поделиться", Icons.Outlined.Share, !busy) { onReportError(report) }
                }
            }
        }
        else -> error("Unknown tool $page")
    }
}

@Composable
private fun RuleAutomationSettingsCard(
    automaticEnabled: Boolean,
    interval: String,
    quietHoursEnabled: Boolean,
    quietStart: String,
    quietEnd: String,
    systemNotificationsAllowed: Boolean,
    onSave: suspend (Boolean, Boolean, String, String, String) -> Unit,
    onRequestPermission: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var enabled by rememberSaveable(automaticEnabled) { mutableStateOf(automaticEnabled) }
    var intervalInput by rememberSaveable(interval) { mutableStateOf(interval) }
    var quietEnabled by rememberSaveable(quietHoursEnabled) { mutableStateOf(quietHoursEnabled) }
    var startInput by rememberSaveable(quietStart) { mutableStateOf(quietStart) }
    var endInput by rememberSaveable(quietEnd) { mutableStateOf(quietEnd) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Проверка правил", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Периодическая проверка работает локально, без сети. WorkManager запускается приблизительно и может быть отложен Android в энергосбережении.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Проверять правила по расписанию", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    Text("Настройка вступит в силу после сохранения", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = enabled, onCheckedChange = { enabled = it; savedMessage = null })
            }
            OutlinedTextField(
                value = intervalInput,
                onValueChange = { intervalInput = it; errorMessage = null; savedMessage = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Интервал проверки · HH:MM:SS") }
            )
            HorizontalDivider()
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Тихие часы", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Switch(
                    checked = quietEnabled,
                    onCheckedChange = { quietEnabled = it; savedMessage = null }
                )
            }
            if (quietEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startInput,
                        onValueChange = { startInput = it; errorMessage = null; savedMessage = null },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("Начало · HH:mm") }
                    )
                    OutlinedTextField(
                        value = endInput,
                        onValueChange = { endInput = it; errorMessage = null; savedMessage = null },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("Конец · HH:mm") }
                    )
                }
            }
            HorizontalDivider()
            Subhead("Системные уведомления")
            Text(
                if (systemNotificationsAllowed) {
                    "Разрешение Android на системные уведомления выдано."
                } else {
                    "Системные уведомления пока запрещены. Совпадения всё равно сохраняются в центре приложения."
                },
                fontSize = 14.sp,
                color = if (systemNotificationsAllowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!systemNotificationsAllowed) {
                OutlinedButton(
                    onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Разрешить системные уведомления") }
            }
            errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
            savedMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary, fontSize = 14.sp) }
            Button(
                onClick = {
                    errorMessage = null
                    val parsedInterval = runCatching { SyncInterval.parse(intervalInput.trim()) }
                    val parsedStart = runCatching { LocalTime.parse(startInput.trim()) }
                    val parsedEnd = runCatching { LocalTime.parse(endInput.trim()) }
                    when {
                        parsedInterval.isFailure -> errorMessage = parsedInterval.exceptionOrNull()?.message ?: "Некорректный интервал."
                        parsedStart.isFailure -> errorMessage = "Начало тихих часов должно быть в формате HH:mm."
                        parsedEnd.isFailure -> errorMessage = "Конец тихих часов должно быть в формате HH:mm."
                        quietEnabled && parsedStart.getOrNull() == parsedEnd.getOrNull() ->
                            errorMessage = "Начало и конец тихих часов должны отличаться."
                        else -> scope.launch {
                            saving = true
                            errorMessage = null
                            savedMessage = null
                            try {
                                onSave(
                                    enabled,
                                    quietEnabled,
                                    startInput.trim(),
                                    endInput.trim(),
                                    intervalInput.trim()
                                )
                                savedMessage = if (enabled) {
                                    "Настройки сохранены. Следующий запуск назначен приблизительно по интервалу."
                                } else {
                                    "Настройки сохранены. Автоматическая проверка выключена."
                                }
                            } catch (error: Exception) {
                                errorMessage = error.message ?: "Не удалось сохранить настройки."
                            } finally {
                                saving = false
                            }
                        }
                    }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (saving) "Сохранение…" else "Сохранить настройки автоматизации") }
            Text(
                "Тихие часы откладывают системную доставку до конца выбранного окна. Локальные сообщения остаются в истории. Максимум — 3 системных уведомления в сутки.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CsvColumnMappingSelector(
    label: String,
    headers: List<String>,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = selectedIndex?.let { index ->
        headers.getOrNull(index)?.let { "${index + 1}. $it" }
    } ?: "Не выбрано"

    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("$label: $selectedLabel")
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("Не выбрано") },
                onClick = {
                    onSelect(null)
                    expanded = false
                }
            )
            headers.forEachIndexed { index, header ->
                DropdownMenuItem(
                    text = { Text("${index + 1}. $header") },
                    onClick = {
                        onSelect(index)
                        expanded = false
                    }
                )
            }
        }
    }
}

private fun rangeText(range: com.mindsictrakcer.app.data.importer.NumericRange?): String =
    range?.let { "${formatNumber(it.min)}–${formatNumber(it.max)} (${it.count})" } ?: "нет значений"
