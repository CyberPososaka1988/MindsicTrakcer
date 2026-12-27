package com.mindsictrakcer.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.mindsictrakcer.app.data.backup.DatabaseBackupManager
import com.mindsictrakcer.app.data.db.MindsicDatabase
import com.mindsictrakcer.app.data.db.SavedReportEntity
import com.mindsictrakcer.app.data.db.CustomRuleEntity
import com.mindsictrakcer.app.data.db.ExperimentEntity
import com.mindsictrakcer.app.data.notifications.AndroidNotificationDispatcher
import com.mindsictrakcer.app.data.notifications.RuleEvaluationScheduler
import com.mindsictrakcer.app.data.notifications.RuleNotificationService
import com.mindsictrakcer.app.data.importer.CsvImportPreview
import com.mindsictrakcer.app.data.importer.CsvColumnMapping
import com.mindsictrakcer.app.data.importer.MindTrackerCsvImporter
import com.mindsictrakcer.app.data.importer.MoodImportRepository
import com.mindsictrakcer.app.data.importer.SyncInterval
import com.mindsictrakcer.app.data.settings.SettingsRepository
import com.mindsictrakcer.app.domain.music.MusicEraEngine
import com.mindsictrakcer.app.domain.analytics.PersonalBaselineInsightDetector
import com.mindsictrakcer.app.domain.reports.PeriodReport
import com.mindsictrakcer.app.domain.reports.PeriodReportCsvExporter
import com.mindsictrakcer.app.domain.reports.PeriodReportEngine
import com.mindsictrakcer.app.domain.reports.PeriodReportSnapshotCodec
import com.mindsictrakcer.app.domain.rules.RuleDefinition
import com.mindsictrakcer.app.domain.rules.RuleDefinitionCodec
import com.mindsictrakcer.app.domain.rules.RuleExecutionEngine
import com.mindsictrakcer.app.domain.notifications.LocalNotificationPolicy
import com.mindsictrakcer.app.domain.notifications.QuietHoursWindow
import com.mindsictrakcer.app.domain.experiments.ExperimentEngine
import com.mindsictrakcer.app.domain.experiments.ExperimentSnapshot
import com.mindsictrakcer.app.domain.experiments.ExperimentSnapshotCodec
import com.mindsictrakcer.app.security.TokenVault
import com.mindsictrakcer.app.data.yandex.HttpYandexMusicDataSource
import com.mindsictrakcer.app.data.yandex.YandexConnectionState
import com.mindsictrakcer.app.data.yandex.YandexSyncRepository
import com.mindsictrakcer.app.data.yandex.YandexSyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.flow.first
@Composable
fun MindsicApp(initialSharedUri: Uri? = null, importRequestId: Long = 0L) {
    val context = LocalContext.current
    val database = remember { MindsicDatabase.get(context) }
    val entries by database.moodEntryDao().observeAll().collectAsState(initial = emptyList())
    val markers by database.markerDao().observeAll().collectAsState(initial = emptyList())
    val insights by database.insightDao().observeAll().collectAsState(initial = emptyList())
    val savedReports by database.savedReportDao().observeAll().collectAsState(initial = emptyList())
    val customRules by database.customRuleDao().observeAll().collectAsState(initial = emptyList())
    val experiments by database.experimentDao().observeAll().collectAsState(initial = emptyList())
    val notificationHistory by database.notificationHistoryDao().observeRecent(LocalNotificationPolicy.NOTIFICATION_CENTER_LIMIT).collectAsState(initial = emptyList())
    val batches by database.importBatchDao().observeAll().collectAsState(initial = emptyList())
    val listeningDao = database.listeningEventDao()
    val musicOverview by listeningDao.observeOverview().collectAsState(initial = com.mindsictrakcer.app.data.db.ListeningOverview(0, 0, 0))
    val listeningCount by listeningDao.observeCount().collectAsState(initial = 0)
    var musicPageOffset by rememberSaveable { mutableIntStateOf(0) }
    val musicEvents by listeningDao.observePage(limit = 50, offset = musicPageOffset).collectAsState(initial = emptyList())
    val topArtists by listeningDao.observeTopArtists(10).collectAsState(initial = emptyList())
    val topTracks by listeningDao.observeTopTracks(10).collectAsState(initial = emptyList())
    val dailyActivity by listeningDao.observeDailyActivity(30).collectAsState(initial = emptyList())
    val moodMusicDays by listeningDao.observeMoodMusicDays().collectAsState(initial = emptyList())
    val latestYandexSync by database.syncHistoryDao().observeLatestYandex().collectAsState(initial = null)
    var musicEraAnalysis by remember { mutableStateOf(MusicEraEngine.analyze(emptyList())) }
    var musicEraLoading by remember { mutableStateOf(false) }
    var musicEraError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(listeningCount, latestYandexSync?.finishedAtEpochMs) {
        musicEraLoading = true
        musicEraError = null
        try {
            val today = LocalDate.now()
            val rangeStart = today.minusMonths(35).withDayOfMonth(1)
            val history = withContext(Dispatchers.IO) {
                listeningDao.getForPeriod(rangeStart.toString(), today.toString())
            }
            musicEraAnalysis = withContext(Dispatchers.Default) {
                MusicEraEngine.analyze(history)
            }
        } catch (error: Exception) {
            musicEraError = error.message ?: "Не удалось рассчитать музыкальные эпохи."
        } finally {
            musicEraLoading = false
        }
    }

    LaunchedEffect(entries) {
        if (entries.isNotEmpty()) {
            val detected = withContext(Dispatchers.IO) {
                PersonalBaselineInsightDetector.detect(
                    entries = entries,
                    asOfDate = LocalDate.now(),
                    detectedAtEpochMs = System.currentTimeMillis()
                )
            }
            if (detected.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    detected.forEach { database.insightDao().insertIfAbsent(it) }
                }
            }
        }
    }
    val tokenVault = remember { TokenVault(context) }
    val settingsRepository = remember { SettingsRepository(context) }
    val syncInterval by settingsRepository.syncInterval.collectAsState(initial = SettingsRepository.DEFAULT_SYNC_INTERVAL)
    val automaticRuleChecksEnabled by settingsRepository.automaticRuleChecksEnabled.collectAsState(initial = false)
    val ruleCheckInterval by settingsRepository.ruleCheckInterval.collectAsState(initial = SettingsRepository.DEFAULT_RULE_CHECK_INTERVAL)
    val notificationQuietHoursEnabled by settingsRepository.notificationQuietHoursEnabled.collectAsState(initial = true)
    val notificationQuietHoursStart by settingsRepository.notificationQuietHoursStart.collectAsState(initial = SettingsRepository.DEFAULT_QUIET_HOURS_START)
    val notificationQuietHoursEnd by settingsRepository.notificationQuietHoursEnd.collectAsState(initial = SettingsRepository.DEFAULT_QUIET_HOURS_END)
    val systemNotificationsAllowed = remember { mutableStateOf(AndroidNotificationDispatcher.hasPermission(context)) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        systemNotificationsAllowed.value = granted
        if (granted) {
            scope.launch {
                runCatching { RuleNotificationService.flushPending(context, database) }
                    .onFailure { toast(context, it.message ?: "Не удалось отправить ожидающие уведомления.") }
            }
        }
        toast(context, if (granted) "Системные уведомления разрешены." else "Системные уведомления отключены; сообщения останутся в центре приложения.")
    }
    val savedYandexToken = remember { runCatching { tokenVault.readYandexToken() }.getOrNull() }
    val yandexSource = remember(savedYandexToken) { HttpYandexMusicDataSource(savedYandexToken) }
    var yandexState by remember { mutableStateOf<YandexConnectionState>(
        if (savedYandexToken.isNullOrBlank()) YandexConnectionState.NotConfigured
        else YandexConnectionState.Unavailable("Проверяем сохранённое подключение…")
    ) }

    LaunchedEffect(savedYandexToken) {
        if (!savedYandexToken.isNullOrBlank()) {
            yandexState = yandexSource.validateToken(savedYandexToken)
        }
    }

    LaunchedEffect(savedYandexToken, syncInterval, yandexState) {
        val shouldSchedule = yandexState is YandexConnectionState.Ready ||
            (!savedYandexToken.isNullOrBlank() && yandexState is YandexConnectionState.Unavailable)
        if (shouldSchedule) {
            YandexSyncScheduler.schedule(context, SyncInterval.parse(syncInterval))
        } else {
            YandexSyncScheduler.cancel(context)
        }
    }

    LaunchedEffect(
        automaticRuleChecksEnabled,
        ruleCheckInterval,
        notificationQuietHoursEnabled,
        notificationQuietHoursStart,
        notificationQuietHoursEnd
    ) {
        if (automaticRuleChecksEnabled) {
            val interval = runCatching { SyncInterval.parse(ruleCheckInterval) }.getOrNull()
            val start = runCatching { LocalTime.parse(notificationQuietHoursStart) }.getOrNull()
            val end = runCatching { LocalTime.parse(notificationQuietHoursEnd) }.getOrNull()
            if (interval != null && start != null && end != null && start != end) {
                RuleEvaluationScheduler.schedule(
                    context,
                    interval,
                    QuietHoursWindow(notificationQuietHoursEnabled, start, end)
                )
            } else {
                RuleEvaluationScheduler.cancelPeriodic(context)
            }
        } else {
            RuleEvaluationScheduler.cancelPeriodic(context)
        }
    }

    LaunchedEffect(Unit) {
        systemNotificationsAllowed.value = AndroidNotificationDispatcher.hasPermission(context)
    }

    LaunchedEffect(
        notificationQuietHoursEnabled,
        notificationQuietHoursStart,
        notificationQuietHoursEnd,
        systemNotificationsAllowed.value
    ) {
        runCatching { RuleNotificationService.flushPending(context, database) }
    }

    val nav = rememberNavigator()
    var preview by remember { mutableStateOf<CsvImportPreview?>(null) }
    var pendingCsvUri by remember { mutableStateOf<Uri?>(null) }
    var pendingReportCsv by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var newFile by remember { mutableStateOf<Uri?>(null) }
    var operation by remember { mutableStateOf("Обработка…") }
    DisposableEffect(context, nav.page) {
        val lifecycle = (context.findActivity() as? androidx.lifecycle.LifecycleOwner)?.lifecycle
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                systemNotificationsAllowed.value = AndroidNotificationDispatcher.hasPermission(context)
            }
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }
    fun loadCsv(uri: Uri, mapping: CsvColumnMapping? = null) {
        nav.open(Page.IMPORT)
        operation = "Проверяем CSV…"
        pendingCsvUri = uri
        preview = null
        scope.launch {
            busy = true
            statusMessage = null
            try {
                val parsed = withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Не удалось прочитать выбранный файл.")
                    val name = queryDisplayName(context, uri) ?: uri.lastPathSegment?.substringAfterLast('/') ?: "mind-tracker.csv"
                    MindTrackerCsvImporter.parse(bytes, name, mapping)
                }
                preview = parsed
                statusMessage = "Файл проверен. Данные ещё не сохранены."
            } catch (e: Exception) {
                statusMessage = "Ошибка импорта · ${e.message ?: "проверьте доступ к файлу"}"
                toast(context, "Ошибка импорта: ${e.message ?: "неизвестная ошибка"}")
            } finally {
                busy = false
            }
        }
    }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { if (preview != null) newFile = uri else loadCsv(uri) }
    }
    val backupPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                operation = "Создаём резервную копию…"
                withContext(Dispatchers.IO) { DatabaseBackupManager.export(context, database, uri) }
                toast(context, "Резервная копия создана.")
            } catch (e: Exception) {
                toast(context, "Не удалось создать копию: ${e.message}")
            } finally { busy = false }
        }
    }
    val reportExportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val csv = pendingReportCsv
        pendingReportCsv = null
        if (uri != null && csv != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri)
                        ?: error("Не удалось открыть выбранный файл для записи.")
                    output.use {
                        it.write(("\uFEFF" + csv).toByteArray(Charsets.UTF_8))
                    }
                }
                toast(context, "Отчёт сохранён в выбранное место.")
            } catch (error: Exception) {
                toast(context, "Не удалось экспортировать отчёт: ${error.message}")
            }
        }
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { restoreUri = it }
    restoreUri?.let { uri ->
        val name = remember(uri) { queryDisplayName(context, uri) ?: "Выбранный ZIP" }
        Confirm("Заменить локальную базу?", "$name\n\nТекущие записи будут заменены данными из архива. Перед продолжением можно отменить действие и создать копию.",
            "Заменить базу", { restoreUri = null }) {
            restoreUri = null
            operation = "Проверяем и восстанавливаем базу…"
            scope.launch {
            busy = true
            try {
                DatabaseBackupManager.restore(context, uri)
                toast(context, "База восстановлена. Приложение обновит данные.")
                preview = null
                context.findActivity()?.recreate()
            } catch (e: Exception) {
                toast(context, "Восстановление отменено: ${e.message}")
            } finally { busy = false }
        }

        }
    }
    newFile?.let { uri ->
        Confirm("Открыть другой CSV?", "Текущий предпросмотр будет закрыт без записи данных.", "Открыть",
            { newFile = null }) { newFile = null; loadCsv(uri) }
    }
    var sharedRequest by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(initialSharedUri, importRequestId) {
        val event = "$importRequestId-${initialSharedUri?.hashCode()}"
        if (initialSharedUri != null && sharedRequest != event) {
            sharedRequest = event
            if (preview != null) newFile = initialSharedUri else loadCsv(initialSharedUri)
        }
    }
    AppShell(nav, notificationHistory.count { !it.read }) { page ->
        when (page) {
            Page.HOME -> Home(entries, listeningCount, batches.firstOrNull(), yandexState, latestYandexSync, settingsRepository) {
                importPicker.launch(arrayOf("text/*", "application/vnd.ms-excel", "application/octet-stream"))
            }
            Page.DASHBOARD -> DashboardEditor(settingsRepository)
            Page.ERAS -> Feed {
                item { MusicErasCard(musicEraAnalysis, musicEraLoading, musicEraError) }
            }
            Page.MUSIC -> MusicScreen(
                    overview = musicOverview, events = musicEvents, totalCount = listeningCount,
                    topArtists = topArtists, topTracks = topTracks, dailyActivity = dailyActivity,
                    latestSync = latestYandexSync,
                    connectionState = yandexState,
                    pageOffset = musicPageOffset,
                    onPage = { musicPageOffset = it },
                    onSync = {
                        operation = "Обновляем историю…"
                        scope.launch {
                            busy = true
                            try {
                                val result = withContext(Dispatchers.IO) { YandexSyncRepository(database).sync(yandexSource) }
                                toast(context, "История получена: ${result.received}; добавлено: ${result.inserted}; дубликатов: ${result.duplicates}.")
                            } catch (error: Exception) {
                                if (error is com.mindsictrakcer.app.data.yandex.YandexApiException && error.httpStatus == 401) yandexState = YandexConnectionState.NeedsAuthorization
                                toast(context, error.message ?: "Ошибка синхронизации.")
                            } finally { busy = false }
                        }
                    },
                    read = { limit, offset -> listeningDao.observePage(limit, offset).first() }
                )
                Page.JOURNAL, Page.DAY, Page.MARKER -> Journal(
                    entries = entries,
                    markers = markers,
                    onLoadMusicEvents = { month ->
                        withContext(Dispatchers.IO) {
                            database.listeningEventDao().getForPeriod(
                                month.atDay(1).toString(),
                                month.atEndOfMonth().toString()
                            )
                        }
                    },
                    onSaveMarker = { marker ->
                        withContext(Dispatchers.IO) { database.markerDao().insert(marker) }
                    },
                    onDeleteMarker = { id ->
                        withContext(Dispatchers.IO) { database.markerDao().deleteById(id) }
                    }
                )
                Page.ANALYSIS, Page.BASELINE, Page.LINKS -> AnalyticsScreen(
                    entries = entries,
                    moodMusicDays = moodMusicDays,
                    insights = insights,
                    onDismissInsight = { id ->
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    database.insightDao().updateStatus(id, "DISMISSED")
                                }
                            } catch (error: Exception) {
                                toast(context, error.message ?: "Не удалось скрыть наблюдение.")
                            }
                        }
                    }
                )
                Page.REPORTS -> ReportsScreen(
                    savedReports = savedReports,
                    onBuildReport = { startDate, endDate ->
                        withContext(Dispatchers.IO) {
                            val events = database.listeningEventDao().getForPeriod(startDate.toString(), endDate.toString())
                            val moods = database.moodEntryDao().getForPeriod(startDate.toString(), endDate.toString())
                            PeriodReportEngine.build(startDate, endDate, events, moods)
                        }
                    },
                    onExportReport = { report ->
                        pendingReportCsv = PeriodReportCsvExporter.toCsv(report)
                        reportExportPicker.launch("mindsic-report-${report.startDate}-${report.endDate}.csv")
                    },
                    onSaveReport = { report ->
                        withContext(Dispatchers.IO) {
                            database.savedReportDao().insert(
                                SavedReportEntity(
                                    id = java.util.UUID.randomUUID().toString(),
                                    title = "Отчёт ${report.startDate} — ${report.endDate}",
                                    periodStart = report.startDate.toString(),
                                    periodEnd = report.endDate.toString(),
                                    reportJson = PeriodReportSnapshotCodec.encode(report),
                                    createdAtEpochMs = System.currentTimeMillis()
                                )
                            )
                        }
                    },
                    onDeleteSavedReport = { id ->
                        withContext(Dispatchers.IO) { database.savedReportDao().deleteById(id) }
                    }
                )

            else -> ToolScreen(
                    page = page,
                    diagnostic = { buildDiagnosticReport(context, entries.size, listeningCount, latestYandexSync, it) },
                    entryCount = entries.size,
                    latestBatch = batches.firstOrNull(),
                    preview = preview,
                    customRules = customRules,
                    notificationHistory = notificationHistory,
                    experiments = experiments,
                    automaticRuleChecksEnabled = automaticRuleChecksEnabled,
                    ruleCheckInterval = ruleCheckInterval,
                    notificationQuietHoursEnabled = notificationQuietHoursEnabled,
                    notificationQuietHoursStart = notificationQuietHoursStart,
                    notificationQuietHoursEnd = notificationQuietHoursEnd,
                    systemNotificationsAllowed = systemNotificationsAllowed.value,
                    onSaveRuleAutomationSettings = { enabled, quietEnabled, quietStart, quietEnd, interval ->
                        settingsRepository.setRuleAutomationSettings(enabled, quietEnabled, quietStart, quietEnd, interval)
                        if (!enabled) toast(context, "Автоматическая проверка правил выключена.")
                        else toast(context, "Расписание проверки правил сохранено.")
                    },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            runCatching {
                                context.startActivity(
                                    Intent("android.settings.APP_NOTIFICATION_SETTINGS")
                                        .putExtra("android.provider.extra.APP_PACKAGE", context.packageName)
                                )
                            }.onFailure {
                                toast(context, "Открой системные настройки уведомлений для Mindsic Tracker.")
                            }
                        }
                    },
                    busy = busy,
                    statusMessage = statusMessage,
                    onChooseCsv = { importPicker.launch(arrayOf("text/*", "application/vnd.ms-excel", "application/octet-stream")) },
                    onConfirmImport = {
                        operation = "Импортируем записи…"
                        val selected = preview
                        if (selected != null) scope.launch {
                            busy = true
                            try {
                                val result = withContext(Dispatchers.IO) { MoodImportRepository(database).import(selected) }
                                preview = null
                                pendingCsvUri = null
                                statusMessage = "Добавлено: ${result.inserted}; обновлено: ${result.updated}; дубликаты: ${result.duplicates}; пропущено: ${result.skipped}."
                                toast(context, statusMessage!!)
                            } catch (e: Exception) {
                                toast(context, "Ошибка сохранения: ${e.message}")
                            } finally { busy = false }
                        }
                    },
                    onCancelPreview = { preview = null; pendingCsvUri = null; statusMessage = null },
                    onApplyColumnMapping = { mapping ->
                        pendingCsvUri?.let { uri -> loadCsv(uri, mapping) }
                    },
                    onSaveRule = { definition ->
                        val rule = CustomRuleEntity(
                            id = java.util.UUID.randomUUID().toString(),
                            name = definition.name.trim(),
                            conditionJson = RuleDefinitionCodec.encode(definition),
                            actionJson = """{"type":"EVALUATE_ONLY"}""",
                            enabled = true,
                            createdAtEpochMs = System.currentTimeMillis()
                        )
                        withContext(Dispatchers.IO) { database.customRuleDao().insert(rule) }
                    },
                    onDeleteRule = { id ->
                        withContext(Dispatchers.IO) { database.customRuleDao().deleteById(id) }
                    },
                    onSetRuleEnabled = { id, enabled ->
                        withContext(Dispatchers.IO) { database.customRuleDao().setEnabled(id, enabled) }
                    },
                    onMarkNotificationRead = { id ->
                        withContext(Dispatchers.IO) { database.notificationHistoryDao().markRead(id) }
                    },
                    onDeleteNotification = { id ->
                        withContext(Dispatchers.IO) { database.notificationHistoryDao().deleteById(id) }
                    },
                    onSaveExperiment = { existingId, definition ->
                        withContext(Dispatchers.IO) {
                            val existing = existingId?.let { id -> experiments.firstOrNull { it.id == id } }
                            val snapshot = ExperimentSnapshot(definition, null)
                            database.experimentDao().insert(
                                ExperimentEntity(
                                    id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                                    title = definition.title.trim(),
                                    hypothesis = definition.hypothesis.trim(),
                                    configurationJson = ExperimentSnapshotCodec.encode(snapshot),
                                    periodStart = definition.startDate.toString(),
                                    periodEnd = definition.endDate.toString(),
                                    status = "DRAFT",
                                    createdAtEpochMs = existing?.createdAtEpochMs ?: System.currentTimeMillis()
                                )
                            )
                        }
                    },
                    onRunExperiment = { experiment ->
                        withContext(Dispatchers.IO) {
                            val definition = ExperimentSnapshotCodec.decode(experiment.configurationJson).definition
                            val musicStart = definition.startDate.minusDays(definition.lagDays.toLong())
                            val musicEnd = definition.endDate.minusDays(definition.lagDays.toLong())
                            val events = database.listeningEventDao().getForPeriod(musicStart.toString(), musicEnd.toString())
                            val moods = database.moodEntryDao().getForPeriod(definition.startDate.toString(), definition.endDate.toString())
                            val result = ExperimentEngine.run(definition, events, moods)
                            database.experimentDao().updateSnapshot(
                                experiment.id,
                                ExperimentSnapshotCodec.encode(ExperimentSnapshot(definition, result)),
                                result.status.name
                            )
                        }
                    },
                    onDeleteExperiment = { id ->
                        withContext(Dispatchers.IO) { database.experimentDao().deleteById(id) }
                    },
                    onRunRules = {
                        withContext(Dispatchers.IO) {
                            val end = LocalDate.now()
                            val start = end.minusDays(36)
                            val events = database.listeningEventDao().getForPeriod(start.toString(), end.toString())
                            val moods = database.moodEntryDao().getForPeriod(start.toString(), end.toString())
                            val execution = RuleExecutionEngine.buildContext(events, moods, end)
                            val results = RuleExecutionEngine.evaluate(customRules, execution)
                            RuleNotificationService.persistMatchesAndFlush(context, database, results)
                            results
                        }
                    },
                    onCreateBackup = { backupPicker.launch("mindsic-backup.zip") },
                    onRestoreBackup = { restorePicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    onReportError = { report -> shareDiagnosticReport(context, report) },
                    yandexState = yandexState,
                    hasSavedYandexToken = !savedYandexToken.isNullOrBlank(),
                    syncInterval = syncInterval,
                    onSaveSyncInterval = { value ->
                        scope.launch {
                            try {
                                settingsRepository.setSyncInterval(value)
                                toast(context, "Интервал синхронизации сохранён.")
                            } catch (error: Exception) {
                                toast(context, error.message ?: "Некорректный интервал.")
                            }
                        }
                    },
                    onRetryYandexValidation = {
                        val token = savedYandexToken
                        if (!token.isNullOrBlank()) scope.launch { yandexState = yandexSource.validateToken(token) }
                    },
                    onConnectYandex = { token ->
                        operation = "Проверяем подключение…"
                        scope.launch {
                            busy = true
                            try {
                                when (val state = yandexSource.validateToken(token)) {
                                    is YandexConnectionState.Ready -> {
                                        tokenVault.saveYandexToken(token.trim())
                                        YandexSyncScheduler.schedule(context, SyncInterval.parse(syncInterval))
                                        yandexState = state
                                        toast(context, "Яндекс Музыка подключена.")
                                    }
                                    else -> {
                                        yandexState = state
                                        toast(context, when (state) {
                                            YandexConnectionState.NeedsAuthorization -> "Токен недействителен или отозван."
                                            is YandexConnectionState.Unavailable -> state.reason
                                            else -> "Не удалось подключить Яндекс Музыку."
                                        })
                                    }
                                }
                            } catch (error: Exception) {
                                yandexState = YandexConnectionState.Unavailable(error.message ?: "Ошибка подключения.")
                                toast(context, error.message ?: "Ошибка подключения.")
                            } finally { busy = false }
                        }
                    },
                    onSyncYandex = {
                        operation = "Обновляем историю…"
                        scope.launch {
                            busy = true
                            try {
                                val result = withContext(Dispatchers.IO) { YandexSyncRepository(database).sync(yandexSource) }
                                toast(context, "История получена: ${result.received}; добавлено: ${result.inserted}; дубликатов: ${result.duplicates}.")
                            } catch (error: Exception) {
                                if (error is com.mindsictrakcer.app.data.yandex.YandexApiException && error.httpStatus == 401) {
                                    yandexState = YandexConnectionState.NeedsAuthorization
                                }
                                toast(context, error.message ?: "Ошибка синхронизации.")
                            } finally { busy = false }
                        }
                    },
                    onDisconnectYandex = {
                        tokenVault.clearYandexToken()
                        YandexSyncScheduler.cancel(context)
                        yandexSource.clearToken()
                        yandexState = YandexConnectionState.NotConfigured
                        toast(context, "Токен удалён с устройства.")
                    }
                )
        }
    }
    if (busy) Dialog(onDismissRequest = {}) {
        Panel { BusyLine(operation) }
    }
}

internal fun formatSavedReportTime(epochMs: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(epochMs)
        .atZone(java.time.ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.getDefault()))
}.getOrDefault("—")
private fun buildDiagnosticReport(
    context: Context,
    moodEntryCount: Int,
    musicEventCount: Int,
    latestSync: com.mindsictrakcer.app.data.db.SyncHistoryEntity?,
    description: String
): String {
    val version = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
    }.getOrDefault("unknown")
    return buildString {
        appendLine("MindsicTrakcer — технический отчёт")
        appendLine("Время: ${java.time.Instant.now()}")
        appendLine("Версия приложения: $version")
        appendLine("Устройство: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Android API: ${Build.VERSION.SDK_INT}")
        appendLine("Количество локальных эмоциональных записей: $moodEntryCount")
        appendLine("Количество импортированных музыкальных событий: $musicEventCount")
        appendLine("Последняя синхронизация: ${latestSync?.status ?: "нет данных"}")
        appendLine("Источник последней синхронизации: ${latestSync?.source ?: "—"}")
        appendLine("Код отчёта: MINDSIC-DIAGNOSTIC")
        appendLine()
        appendLine("Описание проблемы пользователя:")
        appendLine(description.ifBlank { "Не указано." })
        appendLine()
        appendLine("Автоматическая часть отчёта не содержит OAuth-токенов, названий треков, исполнителей или значений эмоциональных оценок.")
    }
}
private fun shareDiagnosticReport(context: Context, report: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "MindsicTrakcer — отчёт об ошибке")
        putExtra(Intent.EXTRA_TEXT, report)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Отправить отчёт об ошибке"))
}

internal fun formatDateTime(value: String): String = runCatching {
    LocalDateTime.parse(value).format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.forLanguageTag("ru")))
}.getOrDefault(value)

internal fun formatNumber(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.2f", value)
internal fun signed(value: Double): String = (if (value > 0) "+" else "") + formatNumber(value)
private fun queryDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun toast(context: Context, message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()
