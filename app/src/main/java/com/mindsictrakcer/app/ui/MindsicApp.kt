package com.mindsictrakcer.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindsictrakcer.app.data.backup.DatabaseBackupManager
import com.mindsictrakcer.app.data.db.MindsicDatabase
import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.InsightEntity
import com.mindsictrakcer.app.data.db.SavedReportEntity
import com.mindsictrakcer.app.data.db.CustomRuleEntity
import com.mindsictrakcer.app.data.db.NotificationHistoryEntity
import com.mindsictrakcer.app.data.db.ExperimentEntity
import com.mindsictrakcer.app.data.notifications.AndroidNotificationDispatcher
import com.mindsictrakcer.app.data.notifications.RuleEvaluationScheduler
import com.mindsictrakcer.app.data.notifications.RuleNotificationService
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import com.mindsictrakcer.app.data.db.MarkerEntity
import com.mindsictrakcer.app.data.importer.CsvImportPreview
import com.mindsictrakcer.app.data.importer.CsvColumnMapping
import com.mindsictrakcer.app.data.importer.CsvPreviewReplacementPolicy
import com.mindsictrakcer.app.data.importer.MindTrackerCsvImporter
import com.mindsictrakcer.app.data.importer.MoodImportRepository
import com.mindsictrakcer.app.data.importer.CsvFolderScanScheduler
import com.mindsictrakcer.app.data.importer.SyncInterval
import com.mindsictrakcer.app.data.settings.SettingsRepository
import com.mindsictrakcer.app.data.settings.DashboardWidget
import com.mindsictrakcer.app.data.settings.DashboardWidgetConfig
import com.mindsictrakcer.app.domain.calendar.RecordsCalendarEngine
import com.mindsictrakcer.app.domain.calendar.InsightCalendarOverlayEngine
import com.mindsictrakcer.app.domain.analytics.DashboardTimelineEngine
import com.mindsictrakcer.app.domain.analytics.TimelineGapPolicy
import com.mindsictrakcer.app.domain.analytics.ArtistMoodAnalysisEngine
import com.mindsictrakcer.app.domain.music.MusicEraAnalysis
import com.mindsictrakcer.app.domain.music.MusicEraEngine
import com.mindsictrakcer.app.domain.analytics.CrossDomainAnalysis
import com.mindsictrakcer.app.domain.analytics.CrossDomainInsightsEngine
import com.mindsictrakcer.app.domain.analytics.presentDailyAssociation
import com.mindsictrakcer.app.domain.analytics.presentCalendarLag
import com.mindsictrakcer.app.domain.analytics.DescriptiveAnalytics
import com.mindsictrakcer.app.domain.analytics.PersonalBaselineEngine
import com.mindsictrakcer.app.domain.analytics.PersonalBaselineInsightDetector
import com.mindsictrakcer.app.domain.analytics.PersonalBaselineSummary
import com.mindsictrakcer.app.domain.analytics.MetricBaselineResult
import com.mindsictrakcer.app.domain.analytics.BaselineSignal
import com.mindsictrakcer.app.domain.analytics.StatisticalAnalysis
import com.mindsictrakcer.app.domain.markers.MarkerInputValidator
import com.mindsictrakcer.app.domain.markers.MarkerPeriodComparison
import com.mindsictrakcer.app.domain.markers.MarkerPeriodComparisonEngine
import com.mindsictrakcer.app.domain.markers.MarkerInsightOverlayEngine
import com.mindsictrakcer.app.domain.markers.MarkerInsightTemporalRelation
import com.mindsictrakcer.app.domain.reports.PeriodReport
import com.mindsictrakcer.app.domain.reports.PeriodReportCsvExporter
import com.mindsictrakcer.app.domain.reports.PeriodReportEngine
import com.mindsictrakcer.app.domain.reports.PeriodReportSnapshotCodec
import com.mindsictrakcer.app.domain.rules.RuleCondition
import com.mindsictrakcer.app.domain.rules.RuleDefinition
import com.mindsictrakcer.app.domain.rules.RuleDefinitionCodec
import com.mindsictrakcer.app.domain.rules.RuleDefinitionValidator
import com.mindsictrakcer.app.domain.rules.RuleExecutionEngine
import com.mindsictrakcer.app.domain.rules.RuleExecutionResult
import com.mindsictrakcer.app.domain.rules.RuleMetric
import com.mindsictrakcer.app.domain.rules.NumericOperator
import com.mindsictrakcer.app.domain.notifications.LocalNotificationPolicy
import com.mindsictrakcer.app.domain.notifications.QuietHoursWindow
import com.mindsictrakcer.app.domain.experiments.ExperimentDefinition
import com.mindsictrakcer.app.domain.experiments.ExperimentEngine
import com.mindsictrakcer.app.domain.experiments.ExperimentOutcome
import com.mindsictrakcer.app.domain.experiments.ExperimentPredictor
import com.mindsictrakcer.app.domain.experiments.ExperimentResultStatus
import com.mindsictrakcer.app.domain.experiments.ExperimentSnapshot
import com.mindsictrakcer.app.domain.experiments.ExperimentSnapshotCodec
import com.mindsictrakcer.app.security.TokenVault
import com.mindsictrakcer.app.data.yandex.HttpYandexMusicDataSource
import com.mindsictrakcer.app.data.yandex.YandexArchivePreview
import com.mindsictrakcer.app.data.yandex.YandexMusicArchiveImporter
import com.mindsictrakcer.app.data.yandex.YandexConnectionState
import com.mindsictrakcer.app.data.yandex.YandexSyncRepository
import com.mindsictrakcer.app.data.yandex.YandexSyncScheduler
import com.mindsictrakcer.app.data.yandex.summarizeYandexSync
import com.mindsictrakcer.app.data.notifications.CsvReminderScheduler
import com.mindsictrakcer.app.data.importer.CsvReminderSchedule
import com.mindsictrakcer.app.data.yandex.YandexSyncScheduleInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.mindsictrakcer.app.data.db.*
import com.mindsictrakcer.app.data.importer.*
import com.mindsictrakcer.app.domain.rules.*
import com.mindsictrakcer.app.data.settings.*
import com.mindsictrakcer.app.ui.theme.LocalTones
import com.mindsictrakcer.app.domain.experiments.*

private data class NavItem(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
private data class RuleConditionDraft(
    val metric: String = RuleMetric.MOOD.name,
    val kind: String = "COMPARE",
    val operator: String = NumericOperator.GREATER_THAN.name,
    val threshold: String = "5"
)
private val navItems = listOf(
    NavItem("Главная", Icons.Default.Home),
    NavItem("Музыка", Icons.Default.MusicNote),
    NavItem("Записи", Icons.Default.List),
    NavItem("Аналитика", Icons.Default.Analytics),
    NavItem("Отчёты", Icons.Default.Assessment),
    NavItem("Ещё", Icons.Default.Settings)
)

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
    var musicPeriodDays by rememberSaveable { mutableIntStateOf(30) }
    val musicPeriodEnd = LocalDate.now()
    val musicPeriodStartDate = remember(musicPeriodDays, musicPeriodEnd) {
        if (musicPeriodDays <= 0) null
        else musicPeriodEnd.minusDays((musicPeriodDays - 1).toLong()).toString()
    }
    val musicPeriodEndDate = remember(musicPeriodEnd) { musicPeriodEnd.toString() }
    var dashboardTimelinePeriodDays by rememberSaveable { mutableIntStateOf(30) }
    val dashboardTimelineEndDate = LocalDate.now()
    val dashboardTimelineStartDate = remember(dashboardTimelinePeriodDays, dashboardTimelineEndDate) {
        dashboardTimelineEndDate.minusDays((dashboardTimelinePeriodDays - 1).toLong())
    }
    val dashboardMusicActivity by listeningDao.observeDailyActivityForPeriod(
        dashboardTimelineStartDate.toString(),
        dashboardTimelineEndDate.toString(),
        dashboardTimelinePeriodDays
    ).collectAsState(initial = emptyList())
    val dashboardTimeline = remember(
        entries,
        dashboardMusicActivity,
        dashboardTimelineStartDate,
        dashboardTimelineEndDate
    ) {
        DashboardTimelineEngine.build(
            entries = entries,
            startDate = dashboardTimelineStartDate,
            endDate = dashboardTimelineEndDate,
            musicActivity = dashboardMusicActivity
        )
    }
    val musicOverview by listeningDao.observeOverviewForPeriod(
        musicPeriodStartDate,
        musicPeriodEndDate
    ).collectAsState(initial = com.mindsictrakcer.app.data.db.ListeningOverview(0, 0, 0))
    val listeningCount by listeningDao.observeCount().collectAsState(initial = 0)
    var musicPageOffset by rememberSaveable { mutableIntStateOf(0) }
    val musicEvents by listeningDao.observePage(limit = 50, offset = musicPageOffset).collectAsState(initial = emptyList())
    val artistAnalysisEvents by listeningDao.observeArtistAnalysisEvents(musicPeriodStartDate, musicPeriodEndDate).collectAsState(initial = emptyList())
    val topArtists by listeningDao.observeTopArtistsForPeriod(musicPeriodStartDate, musicPeriodEndDate, 10).collectAsState(initial = emptyList())
    val topTracks by listeningDao.observeTopTracksForPeriod(musicPeriodStartDate, musicPeriodEndDate, 10).collectAsState(initial = emptyList())
    val topAlbums by listeningDao.observeTopAlbumsForPeriod(musicPeriodStartDate, musicPeriodEndDate, 10).collectAsState(initial = emptyList())
    val topGenres by listeningDao.observeTopGenresForPeriod(musicPeriodStartDate, musicPeriodEndDate, 10).collectAsState(initial = emptyList())
    val dailyActivity by listeningDao.observeDailyActivityForPeriod(
        musicPeriodStartDate,
        musicPeriodEndDate,
        if (musicPeriodDays <= 0) 90 else musicPeriodDays
    ).collectAsState(initial = emptyList())
    val moodMusicDays by listeningDao.observeMoodMusicDaysForPeriod(musicPeriodStartDate, musicPeriodEndDate).collectAsState(initial = emptyList())
    val latestYandexSync by database.syncHistoryDao().observeLatestYandex().collectAsState(initial = null)
    var musicEraAnalysis by remember { mutableStateOf(MusicEraEngine.analyze(emptyList())) }
    var musicEraLoading by remember { mutableStateOf(false) }
    var musicEraError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var crossDomainAnalysis by remember {
        mutableStateOf(
            CrossDomainInsightsEngine.analyze(
                moodEntries = emptyList(),
                musicEvents = emptyList(),
                periodStart = LocalDate.now().minusDays(CrossDomainInsightsEngine.DEFAULT_WINDOW_DAYS - 1L),
                periodEnd = LocalDate.now()
            )
        )
    }
    var crossDomainLoading by remember { mutableStateOf(true) }
    var crossDomainError by remember { mutableStateOf<String?>(null) }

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
    LaunchedEffect(entries, listeningCount) {
        val periodEnd = LocalDate.now()
        val periodStart = periodEnd.minusDays(CrossDomainInsightsEngine.DEFAULT_WINDOW_DAYS - 1L)
        crossDomainLoading = true
        crossDomainError = null
        try {
            val datedEvents = withContext(Dispatchers.IO) {
                listeningDao.getForPeriod(periodStart.toString(), periodEnd.toString())
            }
            crossDomainAnalysis = withContext(Dispatchers.Default) {
                CrossDomainInsightsEngine.analyze(
                    moodEntries = entries,
                    musicEvents = datedEvents,
                    periodStart = periodStart,
                    periodEnd = periodEnd
                )
            }
        } catch (_: Exception) {
            crossDomainError = "Не удалось рассчитать сопоставление музыки и эмоциональных оценок."
            crossDomainAnalysis = CrossDomainInsightsEngine.analyze(
                moodEntries = emptyList(),
                musicEvents = emptyList(),
                periodStart = periodStart,
                periodEnd = periodEnd
            )
        } finally {
            crossDomainLoading = false
        }
    }

    val tokenVault = remember { TokenVault(context) }
    val settingsRepository = remember { SettingsRepository(context) }
    val syncInterval by settingsRepository.syncInterval.collectAsState(initial = SettingsRepository.DEFAULT_SYNC_INTERVAL)
    val csvReminderTimes by settingsRepository.csvReminderTimes.collectAsState(initial = SettingsRepository.DEFAULT_CSV_REMINDER_TIMES)
    var previousCsvReminderTimes by remember { mutableStateOf<String?>(null) }
    val csvExportFolderUri by settingsRepository.csvExportFolderUri.collectAsState(initial = null)
    val csvFolderAccessNeedsReauthorization by settingsRepository.csvFolderAccessNeedsReauthorization.collectAsState(initial = false)

    LaunchedEffect(csvExportFolderUri) {
        if (csvExportFolderUri.isNullOrBlank()) CsvFolderScanScheduler.cancel(context)
        else CsvFolderScanScheduler.schedule(context)
    }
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

    LaunchedEffect(csvReminderTimes) {
        val policy = if (previousCsvReminderTimes == null) androidx.work.ExistingWorkPolicy.KEEP else androidx.work.ExistingWorkPolicy.REPLACE
        runCatching { CsvReminderScheduler.schedule(context, csvReminderTimes, policy) }
            .onFailure { toast(context, it.message ?: "Не удалось обновить расписание напоминаний.") }
        previousCsvReminderTimes = csvReminderTimes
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
    var pendingCsvReplacementUri by remember { mutableStateOf<Uri?>(null) }
    var pendingReportCsv by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var restorePreview by remember { mutableStateOf<com.mindsictrakcer.app.data.backup.BackupRestorePreview?>(null) }
    var yandexArchivePreview by remember { mutableStateOf<YandexArchivePreview?>(null) }

    LaunchedEffect(nav.page) {
        if (nav.page !in setOf(Page.HOME, Page.MUSIC, Page.JOURNAL, Page.ANALYSIS, Page.REPORTS)) {
            systemNotificationsAllowed.value = AndroidNotificationDispatcher.hasPermission(context)
        }
    }

    fun loadCsv(uri: Uri, mapping: CsvColumnMapping? = null) {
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
                pendingCsvUri = uri
                preview = parsed
                nav.open(Page.SETTINGS)
                statusMessage = "Файл проверен. Данные ещё не сохранены."
            } catch (e: Exception) {
                toast(context, "Ошибка импорта: ${e.message ?: "неизвестная ошибка"}")
            } finally {
                busy = false
            }
        }
    }

    fun requestCsvLoad(uri: Uri) {
        val requiresConfirmation = CsvPreviewReplacementPolicy.requiresConfirmation(
            hasPreview = preview != null,
            currentUri = pendingCsvUri?.toString(),
            selectedUri = uri.toString()
        )
        if (requiresConfirmation) {
            pendingCsvReplacementUri = uri
        } else {
            loadCsv(uri)
        }
    }

    val csvFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) scope.launch {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                settingsRepository.setCsvExportFolderUri(uri.toString())
                toast(context, "Каталог экспортов сохранён. Новые однозначно распознанные CSV будут проверяться автоматически.")
            } catch (error: Exception) {
                toast(context, "Не удалось сохранить доступ к каталогу: ${error.message}")
            }
        }
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) requestCsvLoad(uri)
    }
    val backupPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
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
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                val checked = DatabaseBackupManager.validateRestore(context, uri)
                pendingRestoreUri = uri
                restorePreview = checked
            } catch (e: Exception) {
                toast(context, "Резервная копия не прошла проверку: ${e.message}")
            } finally { busy = false }
        }
    }

    val yandexArchivePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            yandexArchivePreview = null
            scope.launch {
                busy = true
                try {
                    val checked = withContext(Dispatchers.IO) {
                        val bytes = readYandexArchiveJson(context, uri)
                        val apiOldestDate = listeningDao.getEarliestYandexApiDate()
                        YandexMusicArchiveImporter.parse(bytes, apiOldestDate)
                    }
                    yandexArchivePreview = checked
                } catch (error: Exception) {
                    toast(context, "Не удалось проверить JSON-архив Яндекса: ${error.message}")
                } finally {
                    busy = false
                }
            }
        }
    }

    LaunchedEffect(initialSharedUri, importRequestId) {
        if (initialSharedUri != null) requestCsvLoad(initialSharedUri)
    }

    AppShell(nav, notificationHistory.count { !it.read }) { page ->
        Box(Modifier.fillMaxSize()) {
            when (page) {
                Page.HOME -> HomeScreen(
                    entries = entries,
                    insights = insights,
                    listeningCount = listeningCount,
                    latestBatch = batches.firstOrNull(),
                    yandexState = yandexState,
                    latestYandexSync = latestYandexSync,
                    dashboardTimeline = dashboardTimeline,
                    timelinePeriodDays = dashboardTimelinePeriodDays,
                    onTimelinePeriodChange = { dashboardTimelinePeriodDays = it },
                    onImportClick = { importPicker.launch(arrayOf("text/*", "application/vnd.ms-excel", "application/octet-stream")) }
                )
                Page.MUSIC -> MusicScreen(
                    overview = musicOverview, events = musicEvents, totalCount = listeningCount,
                    topArtists = topArtists, topTracks = topTracks,
                    topAlbums = topAlbums, topGenres = topGenres, dailyActivity = dailyActivity,
                    moodMusicDays = moodMusicDays,
                    artistMoodInsights = remember(artistAnalysisEvents, entries) { ArtistMoodAnalysisEngine.analyze(artistAnalysisEvents, entries) },
                    latestSync = latestYandexSync,
                    connectionState = yandexState,
                    musicEraAnalysis = musicEraAnalysis,
                    musicEraLoading = musicEraLoading,
                    musicEraError = musicEraError,
                    pageOffset = musicPageOffset,
                    periodDays = musicPeriodDays,
                    onPeriodChange = { musicPeriodDays = it },
                    onPage = { musicPageOffset = it },
                    onSync = {
                        scope.launch {
                            busy = true
                            try {
                                val result = withContext(Dispatchers.IO) { YandexSyncRepository(database).sync(yandexSource) }
                                toast(context, result.toUserMessage())
                            } catch (error: Exception) {
                                if (error is com.mindsictrakcer.app.data.yandex.YandexApiException && error.httpStatus == 401) yandexState = YandexConnectionState.NeedsAuthorization
                                toast(context, error.message ?: "Ошибка синхронизации.")
                            } finally { busy = false }
                        }
                    },
                    onOpenSettings = { nav.open(Page.SETTINGS) },
                    read = { limit, offset -> listeningDao.observePage(limit, offset).first() }
                )
                Page.JOURNAL, Page.DAY, Page.MARKER -> RedesignedJournal(
                    entries = entries,
                    markers = markers,
                    insights = insights,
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
                Page.ANALYSIS -> AnalyticsScreen(
                    entries = entries,
                    markers = markers,
                    moodMusicDays = moodMusicDays,
                    artistMoodInsights = remember(artistAnalysisEvents, entries) { ArtistMoodAnalysisEngine.analyze(artistAnalysisEvents, entries) },
                    crossDomainAnalysis = crossDomainAnalysis,
                    crossDomainLoading = crossDomainLoading,
                    crossDomainError = crossDomainError,
                    insights = insights,
                    onLoadMarkerEvents = { startDate, endDate ->
                        withContext(Dispatchers.IO) {
                            database.listeningEventDao().getForPeriod(startDate, endDate)
                        }
                    },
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
                Page.BASELINE, Page.LINKS -> AnalyticsDetailScreen(
                    page = page,
                    entries = entries,
                    artistMoodInsights = remember(artistAnalysisEvents, entries) { ArtistMoodAnalysisEngine.analyze(artistAnalysisEvents, entries) },
                    crossDomainAnalysis = crossDomainAnalysis,
                    crossDomainLoading = crossDomainLoading,
                    crossDomainError = crossDomainError,
                    insights = insights,
                    onDismissInsight = { id ->
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) { database.insightDao().updateStatus(id, "DISMISSED") } }
                                .onFailure { toast(context, it.message ?: "Не удалось скрыть наблюдение.") }
                        }
                    }
                )
                Page.ERAS -> MusicErasScreen(
                    analysis = musicEraAnalysis,
                    loading = musicEraLoading,
                    error = musicEraError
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
                    diagnostic = { description -> buildDiagnosticReport(context, entries.size, listeningCount, latestYandexSync, batches.firstOrNull(), description) },
                    settings = settingsRepository,
                    entryCount = entries.size,
                    latestBatch = batches.firstOrNull(),
                    latestYandexSync = latestYandexSync,
                    preview = preview,
                    csvExportFolderUri = csvExportFolderUri,
                    csvFolderAccessNeedsReauthorization = csvFolderAccessNeedsReauthorization,
                    onChooseCsvFolder = { csvFolderPicker.launch(null) },
                    onClearCsvFolder = {
                        scope.launch {
                            settingsRepository.setCsvExportFolderUri(null)
                            CsvFolderScanScheduler.cancel(context)
                            toast(context, "Автоматическое обнаружение CSV выключено.")
                        }
                    },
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
                    onCancelPreview = {
                        preview = null
                        pendingCsvUri = null
                        pendingCsvReplacementUri = null
                        statusMessage = null
                    },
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
                    onReportError = { report -> shareDiagnosticText(context, report) },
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
                    csvReminderTimes = csvReminderTimes,
                    onSaveCsvReminderTimes = { value ->
                        scope.launch {
                            try {
                                settingsRepository.setCsvReminderTimes(value)
                                toast(context, if (value.isBlank()) "Напоминания об экспорте выключены." else "Расписание напоминаний сохранено.")
                            } catch (error: Exception) {
                                toast(context, error.message ?: "Некорректное расписание напоминаний.")
                            }
                        }
                    },
                    onRetryYandexValidation = {
                        val token = savedYandexToken
                        if (!token.isNullOrBlank()) scope.launch { yandexState = yandexSource.validateToken(token) }
                    },
                    onConnectYandex = { token ->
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
                        scope.launch {
                            busy = true
                            try {
                                val result = withContext(Dispatchers.IO) { YandexSyncRepository(database).sync(yandexSource) }
                                toast(context, result.toUserMessage())
                            } catch (error: Exception) {
                                if (error is com.mindsictrakcer.app.data.yandex.YandexApiException && error.httpStatus == 401) {
                                    yandexState = YandexConnectionState.NeedsAuthorization
                                }
                                toast(context, error.message ?: "Ошибка синхронизации.")
                            } finally { busy = false }
                        }
                    },
                    onImportYandexArchive = {
                        yandexArchivePicker.launch(arrayOf("application/json", "text/json", "application/octet-stream", "*/*"))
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
            val selectedCsvReplacement = pendingCsvReplacementUri
            if (selectedCsvReplacement != null) {
                AlertDialog(
                    onDismissRequest = { pendingCsvReplacementUri = null },
                    title = { Text("Заменить текущий предпросмотр?") },
                    text = {
                        Text(
                            "Новый CSV будет разобран отдельно. Текущий предпросмотр и несохранённые данные останутся доступны, если чтение нового файла завершится ошибкой."
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                pendingCsvReplacementUri = null
                                loadCsv(selectedCsvReplacement)
                            }
                        ) { Text("Заменить") }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingCsvReplacementUri = null }) { Text("Оставить текущий") }
                    }
                )
            }
            val checkedRestore = restorePreview
            if (checkedRestore != null && pendingRestoreUri != null) {
                AlertDialog(
                    onDismissRequest = {
                        pendingRestoreUri = null
                        restorePreview = null
                    },
                    title = { Text("Восстановить резервную копию?") },
                    text = {
                        Text(
                            "Архив проверен: база версии ${checkedRestore.databaseVersion}, " +
                                "${"%.1f".format(checkedRestore.databaseSizeBytes / (1024.0 * 1024.0))} МБ. " +
                                "Текущие локальные записи и история прослушиваний будут заменены данными из копии. " +
                                "Замена ещё не началась."
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val selectedUri = pendingRestoreUri
                                pendingRestoreUri = null
                                restorePreview = null
                                if (selectedUri != null) scope.launch {
                                    busy = true
                                    try {
                                        DatabaseBackupManager.restore(context, selectedUri)
                                        toast(context, "База восстановлена. Приложение обновит данные.")
                                        preview = null
                                        context.findActivity()?.recreate()
                                    } catch (error: Exception) {
                                        toast(context, "Восстановление отменено: ${error.message}")
                                    } finally {
                                        busy = false
                                    }
                                }
                            }
                        ) { Text("Заменить данные") }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                pendingRestoreUri = null
                                restorePreview = null
                            }
                        ) { Text("Отмена") }
                    }
                )
            }
            val checkedYandexArchive = yandexArchivePreview
            if (checkedYandexArchive != null) {
                AlertDialog(
                    onDismissRequest = { yandexArchivePreview = null },
                    title = { Text("Проверка архива Яндекс ID") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Диапазон UTC: ${checkedYandexArchive.archiveFirstDate ?: "не определён"} — ${checkedYandexArchive.archiveLastDate ?: "не определён"}.")
                            Text("Строк: ${checkedYandexArchive.totalRows}; распознано: ${checkedYandexArchive.recognizedRows}.")
                            Text("Можно импортировать: ${checkedYandexArchive.importableTracks.size}.")
                            Text("Исключено из-за пересечения с API: ${checkedYandexArchive.excludedOverlapRows}; точные дубли архива: ${checkedYandexArchive.duplicateRows}.")
                            Text("Некорректных строк: ${checkedYandexArchive.malformedRows}; неподдерживаемых типов: ${checkedYandexArchive.unsupportedRows}.")
                            Text("Самая ранняя дата API: ${checkedYandexArchive.apiOldestDate ?: "не найдена"}.")
                            Text("Импортировать можно только раньше: ${checkedYandexArchive.safeImportBeforeDate ?: "граница не определена"}.")
                            if (checkedYandexArchive.blockedWithoutApiBoundaryRows > 0) {
                                Text("Импорт заблокирован: сначала нужна сохранённая API-история с корректной датой.")
                            }
                            Text("Выгрузка не содержит имени исполнителя в распознанном формате; оно останется пустым. Полнота архива не подтверждена.")
                            Text("Существующая история и контракт API-дедупликации не меняются. Один день дополнительно исключён как буфер часовых поясов.")
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val selected = yandexArchivePreview
                                yandexArchivePreview = null
                                if (selected != null && selected.canImport) scope.launch {
                                    busy = true
                                    try {
                                        val result = withContext(Dispatchers.IO) {
                                            YandexSyncRepository(database).importArchive(selected.page)
                                        }
                                        toast(context, result.toUserMessage())
                                    } catch (error: Exception) {
                                        toast(context, "Ошибка импорта архива Яндекса: ${error.message}")
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            enabled = checkedYandexArchive.canImport && !busy
                        ) { Text("Импортировать ${checkedYandexArchive.importableTracks.size}") }
                    },
                    dismissButton = {
                        TextButton(onClick = { yandexArchivePreview = null }) { Text("Отмена") }
                    }
                )
            }
            if (busy) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Surface(shape = RoundedCornerShape(20.dp), shadowElevation = 6.dp, color = MaterialTheme.colorScheme.surface) {
                        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                            Text("Обработка…")
                        }
                    }
                }
            }
        }
    }
}

private const val MAX_YANDEX_ARCHIVE_JSON_BYTES = 64 * 1024 * 1024

private fun readYandexArchiveJson(context: Context, uri: Uri): ByteArray {
    val input = context.contentResolver.openInputStream(uri)
        ?: error("Не удалось открыть выбранный JSON-файл.")
    return input.use { stream ->
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
            require(total <= MAX_YANDEX_ARCHIVE_JSON_BYTES) {
                "JSON-файл превышает лимит 64 МБ."
            }
            output.write(buffer, 0, read)
        }
        output.toByteArray()
    }
}

@Composable
private fun HomeScreen(
    entries: List<MoodEntryEntity>,
    insights: List<InsightEntity>,
    listeningCount: Int,
    latestBatch: com.mindsictrakcer.app.data.db.ImportBatchEntity?,
    yandexState: YandexConnectionState,
    latestYandexSync: com.mindsictrakcer.app.data.db.SyncHistoryEntity?,
    dashboardTimeline: com.mindsictrakcer.app.domain.analytics.DashboardTimeline,
    timelinePeriodDays: Int,
    onTimelinePeriodChange: (Int) -> Unit,
    onImportClick: () -> Unit
) {
    val nav = LocalNav.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = remember(context) { SettingsRepository(context) }
    val dashboardWidgets by settings.dashboardWidgets.collectAsState(
        initial = DashboardWidgetConfig.DEFAULTS
    )
    var showDashboardEditor by rememberSaveable { mutableStateOf(false) }
    val latest = entries.firstOrNull()

    Feed {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Subhead("Mindsic Trakcer")
                    Hint("Музыка, привычки и эмоциональная динамика")
                }
                TextButton(onClick = { showDashboardEditor = true }) {
                    Text("Настроить")
                }
            }
        }
        items(dashboardWidgets, key = { it.id }) { widget ->
            when (widget) {
                DashboardWidget.WELCOME -> {
                    val first = latest == null && listeningCount == 0
                    val ready = yandexState is YandexConnectionState.Ready
                    val prompt = when {
                        latest == null -> if (first) "Музыка и настроение" else "Добавьте оценки"
                        listeningCount == 0 -> "Добавьте музыку"
                        else -> "Ваш день"
                    }
                    val label = when {
                        latest == null -> "Выбрать CSV"
                        listeningCount == 0 -> if (ready) "Открыть музыку" else "Подключить музыку"
                        else -> "Открыть день"
                    }
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(
                            Brush.linearGradient(listOf(Color(0xFF19383D), Color(0xFF25554F)))
                        )
                    ) {
                        RecordArtwork(Modifier.align(Alignment.TopEnd).size(128.dp))
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("ru"))).uppercase(Locale.forLanguageTag("ru")),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFBFEDDB),
                                letterSpacing = 1.3.sp,
                                modifier = Modifier.padding(end = 54.dp)
                            )
                            Text(prompt, color = Color.White, style = MaterialTheme.typography.headlineMedium,
                                modifier = Modifier.padding(end = 48.dp))
                            if (first) Text(
                                "Соберите историю треков и оценки из Mind Tracker в одном журнале.",
                                color = Color(0xFFD7EDE5),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(
                                onClick = {
                                    when {
                                        latest == null -> onImportClick()
                                        listeningCount == 0 -> nav.open(if (ready) Page.MUSIC else Page.ACCOUNT)
                                        else -> nav.open(Page.DAY, LocalDate.now().toString())
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFC5F0DD),
                                    contentColor = Color(0xFF123934)
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(label)
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(20.dp))
                            }
                            if (first) TextButton(onClick = { nav.open(if (ready) Page.MUSIC else Page.ACCOUNT) }) {
                                Icon(Icons.Outlined.Headphones, null, tint = Color.White)
                                Spacer(Modifier.width(8.dp))
                                Text(if (ready) "Открыть музыку" else "Подключить музыку", color = Color.White)
                            }
                        }
                    }
                }
                DashboardWidget.SUMMARY -> {
                    Panel {
                        Stats(
                            "Оценки" to entries.size.toString(),
                            "Прослушивания" to if (listeningCount == 0) "—" else listeningCount.toString()
                        )
                    }
                }
                DashboardWidget.TIMELINE -> {
                    DashboardTimelineCard(
                        timeline = dashboardTimeline,
                        periodDays = timelinePeriodDays,
                        onPeriodChange = onTimelinePeriodChange
                    )
                }
                DashboardWidget.LATEST_ENTRY -> {
                    Panel {
                            Subhead("Последняя запись")
                            if (latest == null) {
                                Text("Эмоциональные записи пока не импортированы.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                Text(formatDateTime(latest.occurredAtLocal), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), fontSize = 13.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ValuePill("Настроение", latest.mood)
                                    ValuePill("Энергия", latest.energy)
                                    ValuePill("Стресс", latest.stress)
                                }
                            }
                        }
                    }
                DashboardWidget.SOURCES -> {
                    Panel {
                            Subhead("Источники данных")
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Mind Tracker")
                                Text(if (entries.isEmpty()) "Ожидает импорт" else "Импортирован", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Яндекс Музыка")
                                val musicStatus = when (yandexState) {
                                    YandexConnectionState.NotConfigured -> if (latestYandexSync?.status == "SUCCESS") "Импортирована история" else "Не подключена"
                                    YandexConnectionState.NeedsAuthorization -> "Требуется авторизация"
                                    is YandexConnectionState.Ready -> "Подключена"
                                    is YandexConnectionState.Unavailable -> if (latestYandexSync?.status == "SUCCESS") "История импортирована" else "Проверка недоступна"
                                }
                                Text(musicStatus, color = if (yandexState is YandexConnectionState.Ready || latestYandexSync?.status == "SUCCESS") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary, fontSize = 12.sp)
                            }
                            if (latestYandexSync != null) {
                                Text("Последняя синхронизация: " + java.time.Instant.ofEpochMilli(latestYandexSync.finishedAtEpochMs ?: latestYandexSync.startedAtEpochMs).atZone(java.time.ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru"))), fontSize = 11.sp)
                                Text("Новых: ${latestYandexSync.newRecords} · дубликатов: ${latestYandexSync.duplicateRecords}", fontSize = 11.sp)
                            }
                            Text("История API сгруппирована по дням. Точное время воспроизведения не предполагается.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f))
                        }
                    }
                DashboardWidget.LAST_IMPORT -> {
                    Panel {
                            Subhead("Последний импорт")
                            if (latestBatch == null) {
                                Text("Импорт Mind Tracker ещё не выполнялся.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                Text("${latestBatch.sourceFileName} · ${latestBatch.insertedRows} новых · ${latestBatch.duplicateRows} дубликатов", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                DashboardWidget.INSIGHTS -> {
                    Panel {
                            Subhead("Сохранённые наблюдения")
                            val activeInsights = insights.filter { it.status == "NEW" }.take(3)
                            if (activeInsights.isEmpty()) {
                                Text("Пока нет активных описательных наблюдений.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                activeInsights.forEach { insight ->
                                    Text(insight.title, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                    Text("${insight.periodStart ?: "—"} — ${insight.periodEnd ?: "—"} · n=${insight.sampleSize}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(insight.description, fontSize = 12.sp)
                                    insight.limitations?.takeIf { it.isNotBlank() }?.let {
                                        Text(it, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            Text("Наблюдения описывают личные данные и не устанавливают причинность.", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

    if (showDashboardEditor) {
        DashboardWidgetEditorDialog(
            current = dashboardWidgets,
            onDismiss = { showDashboardEditor = false },
            onSave = { updated ->
                scope.launch {
                    runCatching { settings.setDashboardWidgets(updated) }
                        .onSuccess {
                            showDashboardEditor = false
                            Toast.makeText(context, "Главная страница обновлена.", Toast.LENGTH_SHORT).show()
                        }
                        .onFailure {
                            Toast.makeText(context, "Не удалось сохранить настройки главной страницы: ${it.message ?: "ошибка"}", Toast.LENGTH_LONG).show()
                        }
                }
            }
        )
    }
}

@Composable
private fun DashboardTimelineCard(
    timeline: com.mindsictrakcer.app.domain.analytics.DashboardTimeline,
    periodDays: Int,
    onPeriodChange: (Int) -> Unit
) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("Динамика эмоций", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                com.mindsictrakcer.app.domain.analytics.DashboardTimelineEngine.SUPPORTED_PERIOD_DAYS.forEach { days ->
                    androidx.compose.material3.FilterChip(
                        selected = periodDays == days,
                        onClick = { onPeriodChange(days) },
                        label = { Text("$days дн.") }
                    )
                }
            }
            Text(
                "${timeline.startDate.format(DateTimeFormatter.ofPattern("dd.MM"))} — ${timeline.endDate.format(DateTimeFormatter.ofPattern("dd.MM"))}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            DashboardMetricTimeline("Настроение", timeline.days.map { it.date to it.mood })
            DashboardMetricTimeline("Энергия", timeline.days.map { it.date to it.energy })
            DashboardMetricTimeline("Стресс", timeline.days.map { it.date to it.stress })
            DashboardMetricTimeline("Музыкальные события", timeline.days.map { it.date to it.musicEventCount?.toDouble() })
            Text(
                "Показаны средние эмоциональные значения и число музыкальных событий по календарным дням. Пропуски не интерполируются; отсутствие музыкальной даты не считается нулевой активностью. Каждая линия масштабируется по своему наблюдаемому диапазону.",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DashboardMetricTimeline(
    label: String,
    dailyValues: List<Pair<LocalDate, Double?>>
) {
    val startDate = dailyValues.minOfOrNull { it.first }
    val endDate = dailyValues.maxOfOrNull { it.first }
    val segments = if (startDate != null && endDate != null) {
        com.mindsictrakcer.app.domain.analytics.TimelineChartGeometry.dateSegments(
            dailyValues, startDate, endDate
        )
    } else {
        emptyList()
    }
    val pointCount = segments.sumOf { it.size }
    Text("$label · $pointCount/${dailyValues.size} дней", fontSize = 12.sp, fontWeight = FontWeight.Medium)
    if (pointCount == 0) {
        Text("Нет значений за выбранный период.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val lineColor = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(38.dp)) {
        val verticalInset = 4.dp.toPx()
        val drawableHeight = (size.height - verticalInset * 2).coerceAtLeast(0f)
        fun position(point: com.mindsictrakcer.app.domain.analytics.TimelineChartPoint) =
            Offset(point.xFraction * size.width, verticalInset + point.yFraction * drawableHeight)
        segments.forEach { segment ->
            if (segment.size >= 2) {
                val path = Path()
                segment.forEachIndexed { index, point ->
                    val offset = position(point)
                    if (index == 0) path.moveTo(offset.x, offset.y) else path.lineTo(offset.x, offset.y)
                }
                drawPath(path, lineColor, style = Stroke(width = 2.dp.toPx()))
            }
            segment.forEach { point ->
                drawCircle(lineColor, radius = 2.5.dp.toPx(), center = position(point))
            }
        }
    }
}

@Composable
private fun DashboardWidgetEditorDialog(
    current: List<DashboardWidget>,
    onDismiss: () -> Unit,
    onSave: (List<DashboardWidget>) -> Unit
) {
    var draft by remember(current) { mutableStateOf(current) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Настроить главную") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Включай нужные блоки и меняй их порядок. Настройки сохраняются на устройстве.")
                DashboardWidget.entries.forEach { widget ->
                    val index = draft.indexOf(widget)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = index >= 0,
                            onCheckedChange = { checked ->
                                draft = DashboardWidgetConfig.toggle(draft, widget, checked)
                            },
                            enabled = index < 0 || draft.size > 1
                        )
                        Text(widget.title, modifier = Modifier.weight(1f), fontSize = 13.sp)
                        TextButton(
                            onClick = { draft = DashboardWidgetConfig.move(draft, widget, -1) },
                            enabled = index > 0
                        ) { Text("↑") }
                        TextButton(
                            onClick = { draft = DashboardWidgetConfig.move(draft, widget, 1) },
                            enabled = index >= 0 && index < draft.lastIndex
                        ) { Text("↓") }
                    }
                }
                Text("Должен оставаться включён хотя бы один блок.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }, enabled = draft.isNotEmpty()) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onSave(DashboardWidgetConfig.DEFAULTS) }) {
                    Text("По умолчанию")
                }
                TextButton(onClick = onDismiss) {
                    Text("Отмена")
                }
            }
        }
    )
}

@Composable
private fun LegacyRecordsScreen(
    entries: List<MoodEntryEntity>,
    markers: List<MarkerEntity>,
    insights: List<InsightEntity>,
    onLoadMusicEvents: suspend (YearMonth) -> List<ListeningEventEntity>,
    onSaveMarker: suspend (MarkerEntity) -> Unit,
    onDeleteMarker: suspend (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var markerSaving by remember { mutableStateOf(false) }
    var deletingMarkerId by remember { mutableStateOf<String?>(null) }
    var markerActionError by remember { mutableStateOf<String?>(null) }
    var markerDeleteError by remember { mutableStateOf<String?>(null) }
    var markerTitle by rememberSaveable { mutableStateOf("") }
    var markerDateTime by rememberSaveable { mutableStateOf(LocalDateTime.now().withNano(0).toString()) }
    var markerDescription by rememberSaveable { mutableStateOf("") }
    var editingMarkerId by rememberSaveable { mutableStateOf<String?>(null) }
    var markerValidationError by remember { mutableStateOf<String?>(null) }
    var pendingDeleteMarker by remember { mutableStateOf<MarkerEntity?>(null) }
    var calendarMode by rememberSaveable { mutableStateOf(false) }

    fun clearMarkerForm() {
        markerTitle = ""
        markerDateTime = LocalDateTime.now().withNano(0).toString()
        markerDescription = ""
        editingMarkerId = null
        markerValidationError = null
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (calendarMode) {
                OutlinedButton(onClick = { calendarMode = false }, modifier = Modifier.weight(1f)) { Text("Список записей") }
            } else {
                Button(onClick = { calendarMode = false }, modifier = Modifier.weight(1f)) { Text("Список записей") }
            }
            if (calendarMode) {
                Button(onClick = { calendarMode = true }, modifier = Modifier.weight(1f)) { Text("Календарь") }
            } else {
                OutlinedButton(onClick = { calendarMode = true }, modifier = Modifier.weight(1f)) { Text("Календарь") }
            }
        }
        if (calendarMode) {
            RecordsCalendarView(entries, markers, insights, onLoadMusicEvents)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
        item {
            Text("Записи", fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Text("Импортированные оценки и пользовательские метки.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f), fontSize = 13.sp)
        }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(if (editingMarkerId == null) "Новая метка" else "Редактирование метки", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = markerTitle,
                        onValueChange = { markerTitle = it; markerValidationError = null },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Название события") }
                    )
                    OutlinedTextField(
                        value = markerDateTime,
                        onValueChange = { markerDateTime = it; markerValidationError = null },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Локальная дата и время (ISO 8601)") },
                        supportingText = { Text("Например: 2026-12-26T18:30:00. Часовой пояс не добавляется и время не пересчитывается.") }
                    )
                    OutlinedTextField(
                        value = markerDescription,
                        onValueChange = { markerDescription = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        label = { Text("Описание (необязательно)") }
                    )
                    markerValidationError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                    markerActionError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                    Button(
                        onClick = {
                            val validation = MarkerInputValidator.validate(markerTitle, markerDateTime)
                            if (validation != null) {
                                markerValidationError = validation
                            } else if (!markerSaving) {
                                val existing = markers.firstOrNull { it.id == editingMarkerId }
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
                                        clearMarkerForm()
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
                    if (editingMarkerId != null) {
                        TextButton(onClick = ::clearMarkerForm, enabled = !markerSaving, modifier = Modifier.fillMaxWidth()) { Text("Отмена редактирования") }
                    }
                }
            }
        }
        item {
            Text("Метки и события · ${markers.size}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        if (markers.isEmpty()) {
            item { EmptyCard("Метки пока не добавлены", "Создай событие, чтобы отмечать важные даты и сопоставлять их с динамикой записей.") }
        } else {
            items(markers, key = { it.id }) { marker ->
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(marker.title, fontWeight = FontWeight.SemiBold)
                        Text(formatDateTime(marker.occurredAtLocal), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        marker.description?.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 13.sp) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                editingMarkerId = marker.id
                                markerTitle = marker.title
                                markerDateTime = marker.occurredAtLocal
                                markerDescription = marker.description.orEmpty()
                                markerValidationError = null
                            }) { Text("Изменить") }
                            TextButton(onClick = { pendingDeleteMarker = marker }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        item {
            HorizontalDivider()
            Text("Импортированные оценки", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text("Эти записи получены из CSV и здесь не редактируются.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (entries.isEmpty()) item { EmptyCard("Записей пока нет", "Импортируй CSV Mind Tracker в разделе «Ещё».") }
        items(entries, key = { it.id }) { entry ->
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(formatDateTime(entry.occurredAtLocal), fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ValuePill("Настроение", entry.mood)
                        ValuePill("Энергия", entry.energy)
                        ValuePill("Стресс", entry.stress)
                    }
                }
            }
            }
        }
    }
    }

    pendingDeleteMarker?.let { marker ->
        AlertDialog(
            onDismissRequest = {
                if (deletingMarkerId != marker.id) pendingDeleteMarker = null
            },
            title = { Text("Удалить метку?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("«${marker.title}» будет удалена из локальной базы.")
                    markerDeleteError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = deletingMarkerId != marker.id,
                    onClick = {
                        scope.launch {
                            deletingMarkerId = marker.id
                            markerDeleteError = null
                            try {
                                onDeleteMarker(marker.id)
                                if (editingMarkerId == marker.id) clearMarkerForm()
                                pendingDeleteMarker = null
                            } catch (error: Exception) {
                                markerDeleteError = "Не удалось удалить метку: ${error.message ?: "ошибка базы данных"}"
                            } finally {
                                deletingMarkerId = null
                            }
                        }
                    }
                ) {
                    Text(
                        if (deletingMarkerId == marker.id) "Удаление…"
                        else "Удалить",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = deletingMarkerId != marker.id,
                    onClick = { pendingDeleteMarker = null }
                ) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun RecordsCalendarView(
    entries: List<MoodEntryEntity>,
    markers: List<MarkerEntity>,
    insights: List<InsightEntity>,
    onLoadMusicEvents: suspend (YearMonth) -> List<ListeningEventEntity>
) {
    val scope = rememberCoroutineScope()
    var monthText by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var selectedDayText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var monthEvents by remember { mutableStateOf<List<ListeningEventEntity>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    val month = remember(monthText) { YearMonth.parse(monthText) }

    LaunchedEffect(monthText) {
        val selected = runCatching { LocalDate.parse(selectedDayText) }.getOrNull()
        if (selected == null || YearMonth.from(selected) != month) {
            selectedDayText = month.atDay(1).toString()
        }
    }

    LaunchedEffect(monthText, reloadKey) {
        loading = true
        loadError = null
        try {
            monthEvents = onLoadMusicEvents(month)
        } catch (error: Exception) {
            monthEvents = emptyList()
            loadError = error.message ?: "Не удалось загрузить музыкальную историю за месяц."
        } finally {
            loading = false
        }
    }

    val summaries = remember(month, entries, markers, monthEvents) {
        RecordsCalendarEngine.buildMonth(month, entries, markers, monthEvents)
    }
    val summaryByDate = remember(summaries) { summaries.associateBy { it.date } }
    val insightCountByDate = remember(month, insights) { InsightCalendarOverlayEngine.countsByDate(insights, month) }
    val selectedDay = runCatching { LocalDate.parse(selectedDayText) }.getOrDefault(month.atDay(1))
    val selectedSummary = summaryByDate[selectedDay]
    val dayInsights = remember(insights, selectedDay) { InsightCalendarOverlayEngine.forDate(insights, selectedDay) }
    val dayMoods = remember(entries, selectedDay) {
        entries.filter { it.occurredAtLocal.take(10) == selectedDay.toString() }
    }
    val dayMarkers = remember(markers, selectedDay) {
        markers.filter { it.occurredAtLocal.take(10) == selectedDay.toString() }
    }
    val dayEvents = remember(monthEvents, selectedDay) {
        monthEvents.filter { it.occurredDate == selectedDay.toString() }
    }
    val slots = remember(month) {
        buildList<LocalDate?> {
            repeat(month.atDay(1).dayOfWeek.value - 1) { add(null) }
            for (day in 1..month.lengthOfMonth()) add(month.atDay(day))
        }
    }
    val weeks = remember(slots) {
        slots.chunked(7).map { week -> week + List(7 - week.size) { null } }
    }
    val weekdayLabels = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = { monthText = month.minusMonths(1).toString() }) { Text("‹") }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                month.atDay(1).format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru"))),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 17.sp
                            )
                            TextButton(
                                onClick = {
                                    val today = LocalDate.now()
                                    monthText = YearMonth.from(today).toString()
                                    selectedDayText = today.toString()
                                },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) { Text("Сегодня", fontSize = 11.sp) }
                        }
                        TextButton(onClick = { monthText = month.plusMonths(1).toString() }) { Text("›") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        weekdayLabels.forEach { label ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    weeks.forEach { week ->
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            week.forEach { date ->
                                val daySummary = date?.let { summaryByDate[it] }
                                val dayInsightCount = date?.let { insightCountByDate[it] ?: 0 } ?: 0
                                val selected = date == selectedDay
                                val today = date == LocalDate.now()
                                Box(
                                    modifier = Modifier.weight(1f)
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            when {
                                                selected -> MaterialTheme.colorScheme.primaryContainer
                                                today -> MaterialTheme.colorScheme.secondaryContainer
                                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                            }
                                        )
                                        .clickable(enabled = date != null) {
                                            date?.let { selectedDayText = it.toString() }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (date != null) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                date.dayOfMonth.toString(),
                                                fontSize = 13.sp,
                                                fontWeight = if (selected || today) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                            Text(
                                                if (dayInsightCount > 0) "✦ $dayInsightCount" else daySummary?.totalItems?.takeIf { it > 0 }?.toString().orEmpty(),
                                                fontSize = 9.sp,
                                                color = if (dayInsightCount > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        "Число под датой — количество записей, меток и музыкальных событий; ✦ отмечает дни активных наблюдений.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (loading) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        }
                    }
                    loadError?.let { message ->
                        Text(message, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        TextButton(onClick = { reloadKey++ }, enabled = !loading) { Text("Повторить загрузку") }
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        selectedDay.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru"))),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Оценки", (selectedSummary?.moodEntryCount ?: 0).toString(), Modifier.weight(1f))
                        StatTile("Метки", (selectedSummary?.markerCount ?: 0).toString(), Modifier.weight(1f))
                        StatTile("Музыка", (selectedSummary?.musicEventCount ?: 0).toString(), Modifier.weight(1f))
                    }
                    Text(
                        "Средние оценки за день: настроение ${selectedSummary?.averageMood?.let(::formatNumber) ?: "—"} · " +
                            "энергия ${selectedSummary?.averageEnergy?.let(::formatNumber) ?: "—"} · " +
                            "стресс ${selectedSummary?.averageStress?.let(::formatNumber) ?: "—"}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (dayInsights.isNotEmpty()) {
            item { Text("Сохранённые наблюдения", fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            items(dayInsights, key = { "calendar-insight-${it.id}" }) { insight ->
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(insight.title, fontWeight = FontWeight.Medium)
                        Text("Период: ${insight.periodStart} — ${insight.periodEnd} · n=${insight.sampleSize}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(insight.description, fontSize = 12.sp)
                        insight.limitations?.takeIf { it.isNotBlank() }?.let {
                            Text(it, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (dayMoods.isNotEmpty()) {
            item {
                Text("Импортированные оценки", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            items(dayMoods, key = { it.id }) { entry ->
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(entry.occurredAtLocal, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ValuePill("Настроение", entry.mood)
                            ValuePill("Энергия", entry.energy)
                            ValuePill("Стресс", entry.stress)
                        }
                    }
                }
            }
        }
        if (dayMarkers.isNotEmpty()) {
            item { Text("Метки и события", fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            items(dayMarkers, key = { it.id }) { marker ->
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(marker.title, fontWeight = FontWeight.Medium)
                        Text(marker.occurredAtLocal, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        marker.description?.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 12.sp) }
                    }
                }
            }
        }
        if (dayEvents.isNotEmpty()) {
            item {
                Text("Музыкальная история", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Показана сохранённая дата события. Точное время не выводится, если его нет в источнике.",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(dayEvents, key = { it.id }) { event ->
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(event.trackTitle, fontWeight = FontWeight.Medium)
                        Text(event.artist, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        event.album?.takeIf { it.isNotBlank() }?.let {
                            Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (dayMoods.isEmpty() && dayMarkers.isEmpty() && dayEvents.isEmpty() && dayInsights.isEmpty()) {
            item {
                EmptyCard(
                    "За эту дату записей нет",
                    "На выбранный день не найдено импортированных оценок, пользовательских меток или музыкальных событий с известной датой."
                )
            }
        }
    }
}

@Composable
private fun AnalyticsScreen(
    entries: List<MoodEntryEntity>,
    markers: List<MarkerEntity>,
    moodMusicDays: List<com.mindsictrakcer.app.data.db.MoodMusicDay>,
    artistMoodInsights: List<com.mindsictrakcer.app.domain.analytics.ArtistMoodInsight>,
    crossDomainAnalysis: CrossDomainAnalysis,
    crossDomainLoading: Boolean,
    crossDomainError: String?,
    insights: List<InsightEntity>,
    onLoadMarkerEvents: suspend (String, String) -> List<ListeningEventEntity>,
    onDismissInsight: (String) -> Unit
) {
    val nav = LocalNav.current
    var selectedPeriod by rememberSaveable {
        mutableStateOf(com.mindsictrakcer.app.domain.analytics.AnalyticsPeriodPreset.LAST_30_DAYS)
    }
    val today = LocalDate.now()
    val periodEntries = remember(entries, selectedPeriod, today) {
        com.mindsictrakcer.app.domain.analytics.AnalyticsPeriodFilter.filter(entries, selectedPeriod, today)
    }
    val moodAssociation = remember(moodMusicDays) { StatisticalAnalysis.assess(moodMusicDays.mapNotNull { day -> day.averageMood?.let { day.eventCount.toDouble() to it } }) }
    val energyAssociation = remember(moodMusicDays) { StatisticalAnalysis.assess(moodMusicDays.mapNotNull { day -> day.averageEnergy?.let { day.eventCount.toDouble() to it } }) }
    val stressAssociation = remember(moodMusicDays) { StatisticalAnalysis.assess(moodMusicDays.mapNotNull { day -> day.averageStress?.let { day.eventCount.toDouble() to it } }) }
    val summary = remember(periodEntries) { DescriptiveAnalytics.summarize(periodEntries) }
    val observedDays = remember(periodEntries) { DescriptiveAnalytics.observedDayCount(periodEntries) }
    val baseline = remember(entries) { PersonalBaselineEngine.analyze(entries, today) }
    val moodTimeline = remember(periodEntries, markers) {
        MarkerPeriodComparisonEngine.buildTimelineOverlay(periodEntries, markers, MoodEntryEntity::mood)
    }
    val energyTimeline = remember(periodEntries, markers) {
        MarkerPeriodComparisonEngine.buildTimelineOverlay(periodEntries, markers, MoodEntryEntity::energy)
    }
    val stressTimeline = remember(periodEntries, markers) {
        MarkerPeriodComparisonEngine.buildTimelineOverlay(periodEntries, markers, MoodEntryEntity::stress)
    }
    Feed {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Subhead("Аналитика")
                    Hint("Описательная статистика по импортированным оценкам")
                }
                TextButton(onClick = { nav.open(Page.REPORTS) }) { Text("Отчёты") }
            }
        }
        item {
            Panel {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Subhead("Период показателей")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.mindsictrakcer.app.domain.analytics.AnalyticsPeriodPreset.values().forEach { period ->
                            val selected = selectedPeriod == period
                            if (selected) {
                                Button(
                                    onClick = { selectedPeriod = period },
                                    modifier = Modifier.weight(1f)
                                ) { Text(period.label) }
                            } else {
                                OutlinedButton(
                                    onClick = { selectedPeriod = period },
                                    modifier = Modifier.weight(1f)
                                ) { Text(period.label) }
                            }
                        }
                    }
                    Hint("Сводка и графики используют выбранные календарные дни. Личный базовый уровень и сравнение меток рассчитываются по всей истории.")
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Hint("Записей за период")
                        Subhead(summary.totalEntries.toString())
                    }
                }
            }
        }
        item {
            Panel {
                Jump(Page.BASELINE, "Личный базовый уровень", "Сравнить с собственной историей", blue = true)
                HorizontalDivider()
                Jump(Page.LINKS, "Исследовательские сопоставления", "Музыка и состояние")
            }
        }
        if (periodEntries.isEmpty()) {
            item { EmptyCard("Нет записей за период", "Для выбранного диапазона нет эмоциональных записей. Выбери более широкий период или «Всё».") }
        } else {
            item { MetricAnalyticsCard(summary.mood, periodEntries.map { it.mood }, moodTimeline) }
            item { MetricAnalyticsCard(summary.energy, periodEntries.map { it.energy }, energyTimeline) }
            item { MetricAnalyticsCard(summary.stress, periodEntries.map { it.stress }, stressTimeline) }
        }
        item { PersonalBaselineCard(baseline) }
        item {
            Subhead("Сравнение периодов вокруг меток")
        }
        if (markers.isEmpty()) {
            item {
                EmptyCard(
                    "Нет пользовательских меток",
                    "Добавь событие в разделе «Записи», чтобы сравнить наблюдения за равные периоды до и после него."
                )
            }
        } else {
            items(markers, key = { "marker-comparison-${it.id}" }) { marker ->
                MarkerPeriodComparisonCard(marker, entries, insights, onLoadMarkerEvents)
            }
        }
        item { BaselineInsightsCard(insights.filter { it.status == "NEW" }.take(8), onDismissInsight) }
        item {
            Panel(tint = MaterialTheme.colorScheme.secondaryContainer) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Subhead("Корреляции с музыкой")
                    if (moodMusicDays.isEmpty()) {
                        Hint("Для сопоставления нужны музыкальные события и эмоциональные оценки в одни календарные дни. Сейчас подходящих дней нет.")
                    } else {
                        Hint("Связь дневного количества импортированных музыкальных событий с эмоциональными оценками. Это описательная ассоциация, не причинность; точное время прослушивания неизвестно.")
                        AssociationRow("Настроение", moodAssociation)
                        AssociationRow("Энергия", energyAssociation)
                        AssociationRow("Стресс", stressAssociation)
                    }
                }
            }
        }
        item { ArtistMoodCorrelationCard(artistMoodInsights) }
        item {
            CrossDomainInsightsCard(
                analysis = crossDomainAnalysis,
                loading = crossDomainLoading,
                error = crossDomainError
            )
        }
        if (observedDays < DescriptiveAnalytics.MINIMUM_ANALYSIS_DAYS) {
            item {
                Text(
                    "Ого, пока маловато: n = $observedDays. Для первых прикидок сойдёт, но нужно хотя бы ${DescriptiveAnalytics.MINIMUM_ANALYSIS_DAYS} разных дня — не будем делать выводы по настроению одного понедельника 😅",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}


@Composable
private fun CrossDomainInsightsCard(
    analysis: CrossDomainAnalysis,
    loading: Boolean,
    error: String?
) {
    val metricOrder = listOf("Настроение", "Энергия", "Стресс")
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Как музыка соотносится с оценками", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text(
                "${analysis.datedMusicEventCount} музыкальных событий · ${analysis.datedMusicDays} разных дней с музыкой",
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp
            )
            Text(
                "Одна точка анализа — один календарный день, а не отдельный трек или событие. Для каждой оценки берётся среднее значение за день.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Сравниваются только даты с явно указанной музыкой и датированные эмоциональные оценки. Пропущенные и недатированные дни не считаются нулём: полнота музыкальной истории неизвестна.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (loading) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Обновляем сопоставление…", fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp))
                }
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
            }
            if (!loading && error == null && analysis.datedMusicDays == 0) {
                Text("Нет музыкальных событий с явной датой в выбранном окне.", fontSize = 12.sp)
            } else if (!loading && error == null) {
                metricOrder.forEach { metric ->
                    HorizontalDivider()
                    Text(metric, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    analysis.associations.filter { it.metric == metric }.forEach { association ->
                        val lagPresentation = presentCalendarLag(association.lagDays)
                        val presentation = presentDailyAssociation(
                            pearson = association.pearson,
                            sampleSize = association.sampleSize,
                            metric = metric.lowercase(Locale.forLanguageTag("ru")),
                        )
                        var technicalDetailsExpanded by remember(association.metric, association.lagDays) {
                            mutableStateOf(false)
                        }
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Музыка → $metric · ${lagPresentation.label}", fontWeight = FontWeight.Medium, fontSize = 12.sp)
                            Text(lagPresentation.explanation, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(presentation.headline, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(presentation.explanation, fontSize = 12.sp)
                            Text(
                                "Совпавших календарных дней: ${association.sampleSize} · дней с музыкой: ${association.datedMusicDays} · дней с оценкой: ${association.moodObservedDays}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = { technicalDetailsExpanded = !technicalDetailsExpanded }) {
                                Text(if (technicalDetailsExpanded) "Скрыть технические детали" else "Технические детали")
                            }
                            if (technicalDetailsExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (presentation.coefficientsVisible) {
                                        Text(
                                            "Pearson r = ${association.pearson?.let(::formatNumber) ?: "—"} · Spearman ρ = ${association.spearman?.let(::formatNumber) ?: "—"}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Text(
                                            "Численные коэффициенты скрыты до накопления 8 совпавших календарных дней.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text("Уровень данных: ${presentation.evidenceLabel}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            Text(
                "Это гипотеза об описательном совпадении, а не доказанный эффект или прогноз. Время известно только с точностью до дня, поэтому порядок событий внутри дня установить нельзя. p-value и доверительный интервал здесь не рассчитываются: статистическая значимость не заявляется.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
@Composable
private fun MarkerPeriodComparisonCard(
    marker: MarkerEntity,
    entries: List<MoodEntryEntity>,
    insights: List<InsightEntity>,
    onLoadMusicEvents: suspend (String, String) -> List<ListeningEventEntity>
) {
    val scope = rememberCoroutineScope()
    var windowDays by rememberSaveable(marker.id) { mutableIntStateOf(7) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var comparison by remember(marker.id, marker.occurredAtLocal, entries, windowDays) {
        mutableStateOf<MarkerPeriodComparison?>(null)
    }
    val relatedInsights = remember(comparison, insights) {
        comparison?.let { MarkerInsightOverlayEngine.findRelated(it, insights) }.orEmpty()
    }

    Card(shape = RoundedCornerShape(18.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(marker.title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text(
                "Метка: ${formatDateTime(marker.occurredAtLocal)}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text("Длина каждого окна", fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7, 14, 30).forEach { days ->
                    if (windowDays == days) {
                        Button(
                            onClick = { windowDays = days },
                            enabled = !loading,
                            modifier = Modifier.weight(1f)
                        ) { Text("$days дн.") }
                    } else {
                        OutlinedButton(
                            onClick = { windowDays = days },
                            enabled = !loading,
                            modifier = Modifier.weight(1f)
                        ) { Text("$days дн.") }
                    }
                }
            }
            Button(
                onClick = {
                    scope.launch {
                        loading = true
                        errorMessage = null
                        comparison = null
                        try {
                            val markerDate = LocalDateTime.parse(marker.occurredAtLocal).toLocalDate()
                            val start = markerDate.minusDays(windowDays.toLong()).toString()
                            val end = markerDate.plusDays(windowDays.toLong()).toString()
                            val events = onLoadMusicEvents(start, end)
                            comparison = MarkerPeriodComparisonEngine.analyze(
                                marker = marker,
                                windowDays = windowDays,
                                moodEntries = entries,
                                musicEvents = events
                            )
                        } catch (error: Exception) {
                            errorMessage = "Не удалось сравнить периоды: ${error.message ?: "ошибка чтения данных"}"
                        } finally {
                            loading = false
                        }
                    }
                },
                enabled = !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (loading) "Расчёт…" else "Сравнить до и после")
            }
            errorMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
            comparison?.let { result ->
                HorizontalDivider()
                Text(
                    "До: ${result.beforeStart} — ${result.beforeEnd}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "После: ${result.afterStart} — ${result.afterEnd}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MarkerMetricComparisonRow(result.mood)
                MarkerMetricComparisonRow(result.energy)
                MarkerMetricComparisonRow(result.stress)
                HorizontalDivider()
                Text("Музыкальная история", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                Text(
                    "До: ${result.music.beforeEvents} событий в ${result.music.beforeEventDays} датах · " +
                        "после: ${result.music.afterEvents} событий в ${result.music.afterEventDays} датах.",
                    fontSize = 12.sp
                )
                Text(
                    "Учитываются только события с известной датой. Даты без импортированных событий не считаются нулевой активностью; полнота истории источника не предполагается.",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Сравнение описательное: оно не доказывает, что событие вызвало изменение показателей.",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider()
                Text("Связанные наблюдения", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                if (relatedInsights.isEmpty()) {
                    Text(
                        "Нет сохранённых наблюдений, период которых пересекается с окнами этой метки.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    relatedInsights.forEach { overlay ->
                        val relation = when (overlay.relation) {
                            MarkerInsightTemporalRelation.BEFORE -> "период до метки"
                            MarkerInsightTemporalRelation.AFTER -> "период после метки"
                            MarkerInsightTemporalRelation.BOTH -> "период охватывает оба окна"
                        }
                        Text(
                            "${overlay.insight.title} · $relation",
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp
                        )
                        Text(
                            "Период наблюдения: ${overlay.insight.periodStart} — ${overlay.insight.periodEnd}",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(overlay.insight.description, fontSize = 11.sp)
                        overlay.insight.limitations?.takeIf { it.isNotBlank() }?.let {
                            Text(it, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text(
                    "Связь с меткой определяется только пересечением календарных периодов сохранённого наблюдения и окон сравнения. Это временной контекст, а не доказательство влияния метки.",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MarkerMetricComparisonRow(metric: com.mindsictrakcer.app.domain.markers.MarkerMetricComparison) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(metric.label, fontWeight = FontWeight.Medium, fontSize = 13.sp)
        Text(
            "До: ${metric.beforeAverage?.let(::formatNumber) ?: "—"} (${metric.beforeObservedDays} дн.) · " +
                "после: ${metric.afterAverage?.let(::formatNumber) ?: "—"} (${metric.afterObservedDays} дн.)",
            fontSize = 12.sp
        )
        Text(
            "Разница средних дневных значений: ${metric.difference?.let(::signed) ?: "недостаточно данных с обеих сторон"}",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PersonalBaselineCard(summary: PersonalBaselineSummary) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("Личный базовый уровень", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text(
                "База: ${summary.baselineStart} — ${summary.baselineEnd}. " +
                    "Текущее окно: ${summary.recentStart} — ${summary.recentEnd}.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            BaselineMetricRow(summary.mood)
            HorizontalDivider()
            BaselineMetricRow(summary.energy)
            HorizontalDivider()
            BaselineMetricRow(summary.stress)
            Text(
                "Каждый календарный день имеет одинаковый вес. Для сравнения нужны не менее 14 дней в базовом окне и 3 дней в текущем. Типичный диапазон построен по квартилям (Q1–Q3); это описательный ориентир, не клиническая норма и не проверка причинности.",
                fontSize = 11.sp,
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
            fontSize = 12.sp
        )
        Text(
            "Текущее среднее: ${metric.recentAverage?.let(::formatNumber) ?: "—"} · " +
                "изменение к медиане: ${metric.differenceFromMedian?.let(::signed) ?: "—"} · дней: ${metric.recentDays}",
            fontSize = 12.sp
        )
        Text(signalText, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BaselineInsightsCard(
    insights: List<InsightEntity>,
    onDismiss: (String) -> Unit
) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Наблюдения по личной базе", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text(
                "Показываются только отклонения за пределами квартильных границ при достаточном числе наблюдаемых дней. Это описательные сигналы, не диагнозы и не причинные выводы.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (insights.isEmpty()) {
                Text(
                    "Пока нет наблюдений, прошедших критерии выборки и устойчивости. При недостатке данных вывод не создаётся.",
                    fontSize = 12.sp
                )
            } else {
                insights.forEach { insight ->
                    HorizontalDivider()
                    Text(insight.title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    Text(insight.description, fontSize = 12.sp)
                    Text(
                        "${insight.periodStart} — ${insight.periodEnd} · дней наблюдений: ${insight.sampleSize}",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    insight.limitations?.let {
                        Text(it, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { onDismiss(insight.id) }) { Text("Скрыть") }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegacyReportsScreen(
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

    fun setPreset(days: Long) {
        val today = LocalDate.now()
        endDateInput = today.toString()
        startDateInput = today.minusDays(days - 1).toString()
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
            } catch (error: Exception) {
                errorMessage = "Не удалось сформировать отчёт: ${error.message ?: "ошибка чтения базы"}"
            } finally {
                loading = false
            }
        }
    }

    Feed {
        item {
            Subhead("Отчёты")
            Text(
                "Сводка по музыкальной истории и эмоциональным записям за выбранный период.",
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                fontSize = 13.sp
            )
        }
        item {
            Panel {
                Column(
                        Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text("Период отчёта", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = startDateInput,
                        onValueChange = { startDateInput = it; errorMessage = null },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Начало · ГГГГ-ММ-ДД") }
                    )
                    OutlinedTextField(
                        value = endDateInput,
                        onValueChange = { endDateInput = it; errorMessage = null },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Конец · ГГГГ-ММ-ДД") }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { setPreset(7) },
                            enabled = !loading,
                            modifier = Modifier.weight(1f)
                        ) { Text("7 дней") }
                        OutlinedButton(
                            onClick = { setPreset(30) },
                            enabled = !loading,
                            modifier = Modifier.weight(1f)
                        ) { Text("30 дней") }
                    }
                    errorMessage?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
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
                Panel {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "${currentReport.startDate} — ${currentReport.endDate}",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Календарных дней: ${currentReport.calendarDays}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("События истории", currentReport.historyEvents.toString(), Modifier.weight(1f))
                            StatTile("Уникальные треки", currentReport.uniqueTracks.toString(), Modifier.weight(1f))
                        }
                        StatTile("Исполнители", currentReport.uniqueArtists.toString(), Modifier.fillMaxWidth())
                        Text(
                            "Музыкальные события считаются по импортированной истории API. Это не подтверждённое число завершённых прослушиваний и не длительность прослушивания.",
                            fontSize = 11.sp,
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
                        snapshotActionError?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                    }
                }
            }
            if (currentReport.historyEvents == 0 &&
                currentReport.dailyRows.none { it.averageMood != null || it.averageEnergy != null || it.averageStress != null }
            ) {
                item {
                    EmptyCard(
                        "За этот период данных нет",
                        "В выбранном интервале не найдено музыкальных событий или эмоциональных оценок."
                    )
                }
            }
            if (currentReport.topArtists.isNotEmpty()) {
                item {
                    Panel {
                        Column(
                        Modifier.fillMaxWidth(),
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
                    Panel {
                        Column(
                        Modifier.fillMaxWidth(),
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
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(currentReport.dailyRows.asReversed(), key = { it.date.toString() }) { day ->
                Panel {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(day.date.toString(), fontWeight = FontWeight.Medium)
                            Text("Событий: ${day.historyEvents}", fontSize = 12.sp)
                        }
                        Text(
                            "Настроение: ${day.averageMood?.let(::formatNumber) ?: "—"} · " +
                                "Энергия: ${day.averageEnergy?.let(::formatNumber) ?: "—"} · " +
                                "Стресс: ${day.averageStress?.let(::formatNumber) ?: "—"}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (!loading) {
            item {
                EmptyCard(
                    "Отчёт ещё не сформирован",
                    "Выбери период и нажми «Сформировать отчёт». Источники данных остаются в локальной базе."
                )
            }
        }
        item {
            Text("Сохранённые отчёты · ${savedReports.size}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Снимки сохраняют результат и дневные пропуски на момент формирования. Открытие не пересчитывает историю.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            snapshotActionError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
        }
        if (savedReports.isEmpty()) {
            item { EmptyCard("Снимков пока нет", "Сформируй отчёт и выбери «Сохранить снимок отчёта».") }
        } else {
            items(savedReports, key = { it.id }) { saved ->
                Panel {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(saved.title, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${saved.periodStart} — ${saved.periodEnd} · сохранён ${formatSavedReportTime(saved.createdAtEpochMs)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    try {
                                        report = PeriodReportSnapshotCodec.decode(saved.reportJson)
                                        startDateInput = saved.periodStart
                                        endDateInput = saved.periodEnd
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
                                onClick = { pendingDeleteSnapshot = saved },
                                enabled = deletingSnapshotId == null
                            ) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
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

private fun formatSavedReportTime(epochMs: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(epochMs)
        .atZone(java.time.ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.getDefault()))
}.getOrDefault("—")

@Composable
private fun MoreScreen(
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
    // OAuth secrets must never enter Android SavedState/Bundle snapshots.
    var tokenInput by remember { mutableStateOf("") }
    var replaceToken by rememberSaveable { mutableStateOf(false) }
    var intervalInput by rememberSaveable(syncInterval) { mutableStateOf(syncInterval) }
    var intervalError by remember { mutableStateOf<String?>(null) }
    var showColumnMappingEditor by remember(preview) { mutableStateOf(preview?.mappingError != null) }
    var columnMappingDraft by remember(preview) { mutableStateOf(preview?.columnMapping ?: CsvColumnMapping()) }
    var errorDescription by rememberSaveable { mutableStateOf("") }
    Feed {
        item {
            Subhead("Ещё")
            Hint("Источники, импорт и перенос данных")
        }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Автоматическая синхронизация", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Период HH:MM:SS · максимум 336 часов. WorkManager запускает задачу приблизительно: Android может отложить её в энергосбережении.", fontSize = 12.sp)
                    OutlinedTextField(value = intervalInput, onValueChange = { intervalInput = it; intervalError = null }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Интервал HH:MM:SS") })
                    runCatching { SyncInterval.parse(intervalInput) }.getOrNull()?.let { interval ->
                        if (interval.requiresSystemDelayNotice) Text("Система не запускает периодические задачи чаще одного раза в 15 минут; фактический интервал будет увеличен.", fontSize = 11.sp, color = MaterialTheme.colorScheme.tertiary)
                    }
                    intervalError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                    Button(onClick = { runCatching { SyncInterval.parse(intervalInput) }.onSuccess { onSaveSyncInterval(intervalInput.trim()) }.onFailure { intervalError = it.message ?: "Некорректный интервал." } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Сохранить интервал") }
                    Text("Сейчас: $syncInterval", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            RedesignedRuleAutomationSettingsCard(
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
        item {
            RulesManagerCard(
                rules = customRules,
                onSaveRule = onSaveRule,
                onDeleteRule = onDeleteRule,
                onSetRuleEnabled = onSetRuleEnabled,
                onRunRules = onRunRules
            )
        }
        item {
            NotificationCenterCard(
                items = notificationHistory,
                onMarkRead = onMarkNotificationRead,
                onDelete = onDeleteNotification
            )
        }
        item {
            ExperimentManagerCard(
                experiments = experiments,
                onSaveExperiment = onSaveExperiment,
                onRunExperiment = onRunExperiment,
                onDeleteExperiment = onDeleteExperiment
            )
        }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Mind Tracker", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Выбери официальный CSV-экспорт. Перед сохранением приложение покажет количество распознанных записей.", fontSize = 13.sp)
                    Button(onClick = onChooseCsv, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Выбрать CSV") }
                    if (entryCount > 0) Text("В базе: $entryCount записей", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (preview != null) {
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Предварительный просмотр", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text(preview.sourceFileName, fontSize = 13.sp)
                        Text("Строк с данными: ${preview.totalDataRows}")
                        Text("Будет сохранено: ${preview.acceptedRows.size} · пропущено: ${preview.skippedRows}")
                        if (preview.acceptedRows.isEmpty() && preview.mappingError == null) {
                            Text(
                                "Нет пригодных строк для импорта. Проверьте выбранные колонки и формат даты/времени; импортировать пустой результат нельзя.",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 12.sp
                            )
                        }
                        if (preview.mappingError != null) {
                            Text(
                                "Автоматическое сопоставление требует уточнения. Импорт пока заблокирован, данные не записаны.",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 12.sp
                            )
                        } else {
                            Text("Настроение: ${rangeText(preview.moodRange)}")
                            Text("Энергия: ${rangeText(preview.energyRange)}")
                            Text("Стресс: ${rangeText(preview.stressRange)}")
                            Text("Диапазоны показывают только наблюдаемые значения и не считаются границами исходной шкалы.", fontSize = 11.sp)
                        }
                        if (showColumnMappingEditor) {
                            HorizontalDivider()
                            Text("Сопоставление колонок", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(
                                "Выбери дату и время и хотя бы один показатель. Дополнительные поля CSV не сохраняются.",
                                fontSize = 11.sp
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
                            Text("Предупреждения", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            preview.warnings.take(5).forEach { Text("• $it", fontSize = 11.sp) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onConfirmImport,
                                enabled = !busy && !showColumnMappingEditor &&
                                    preview.mappingError == null && preview.acceptedRows.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            ) { Text("Импортировать") }
                            OutlinedButton(onClick = onCancelPreview, enabled = !busy) { Text("Отмена") }
                        }
                    }
                }
            }
        }
        if (!statusMessage.isNullOrBlank()) item {
            Text(statusMessage, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
        }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Резервная копия", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Архив содержит локальную SQLite-базу целиком и проверяется по SHA-256 перед восстановлением.", fontSize = 13.sp)
                    Button(onClick = onCreateBackup, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Создать резервную копию") }
                    OutlinedButton(onClick = onRestoreBackup, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Восстановить из копии") }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Отчёт об ошибке", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Опиши проблему. Технический отчёт не содержит токен, названия треков, исполнителей или значения эмоциональных оценок.", fontSize = 12.sp)
                    OutlinedTextField(value = errorDescription, onValueChange = { errorDescription = it }, modifier = Modifier.fillMaxWidth(), minLines = 2, label = { Text("Что произошло? (необязательно)") })
                    OutlinedButton(onClick = { onReportError(errorDescription) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Сформировать отчёт об ошибке") }
                }
            }
        }
        if (latestBatch != null) item {
            Text("Последний импорт: ${latestBatch.insertedRows} добавлено, ${latestBatch.duplicateRows} дубликатов, ${latestBatch.skippedRows} пропущено.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f))
        }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("Яндекс Музыка", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    when (val state = yandexState) {
                        YandexConnectionState.NotConfigured -> Text("Аккаунт не подключён.", fontSize = 13.sp)
                        YandexConnectionState.NeedsAuthorization -> Text("Токен недействителен или доступ отозван. Введите новый токен.", fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                        is YandexConnectionState.Ready -> Text("Подключено: ${state.accountLabel ?: "аккаунт Яндекса"}", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                        is YandexConnectionState.Unavailable -> Text(state.reason, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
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
                        Text("Токен передаётся только API Яндекса по HTTPS и сохраняется на устройстве через Android Keystore.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                    } else {
                        if (yandexState is YandexConnectionState.Unavailable) {
                            Text("Сохранённый токен не удалён. Проверка API временно недоступна; повторный ввод не требуется.", fontSize = 12.sp)
                            OutlinedButton(onClick = onRetryYandexValidation, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Повторить проверку подключения") }
                        }
                        Button(onClick = onSyncYandex, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text("Загрузить историю прослушиваний")
                        }
                        OutlinedButton(onClick = { replaceToken = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text("Заменить токен")
                        }
                        OutlinedButton(onClick = {
                            tokenInput = ""
                            replaceToken = false
                            onDisconnectYandex()
                        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text("Отключить и удалить токен")
                        }
                    }
                    Text("Ограничение источника: API отдаёт историю группами по дням, не гарантируя время отдельного прослушивания. Такие записи сохраняются с точностью DAY_ONLY.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                }
            }
        }
        item {
            Text("Версия 0.1.0 · локальное хранение · без облака и внешней AI-обработки", fontSize = 11.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f))
        }
    }
}

@Composable
private fun RulesManagerCard(
    rules: List<CustomRuleEntity>,
    onSaveRule: suspend (RuleDefinition) -> Unit,
    onDeleteRule: suspend (String) -> Unit,
    onSetRuleEnabled: suspend (String, Boolean) -> Unit,
    onRunRules: suspend () -> List<RuleExecutionResult>
) {
    val scope = rememberCoroutineScope()
    var ruleName by rememberSaveable { mutableStateOf("") }
    var drafts by remember { mutableStateOf(listOf(RuleConditionDraft())) }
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

    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("Пользовательские правила", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Создавай типизированные условия и запускай их вручную на локальной истории. " +
                    "Для чисел используются последние 7 дней, сравнение — с предыдущими 7 днями; личная база требует достаточной истории.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
            errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
            Button(
                onClick = {
                    errorMessage = null
                    val definition = buildDefinition()
                    if (definition != null && !saving) {
                        scope.launch {
                            saving = true
                            try {
                                onSaveRule(definition)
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
            HorizontalDivider()
            Text("Сохранённые правила · ${rules.size}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            if (rules.isEmpty()) {
                Text(
                    "Правил пока нет. Создай условие выше; выполнение доступно после сохранения.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                rules.forEach { rule ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(rule.name, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        val summary = runCatching {
                            describeRuleCondition(RuleDefinitionCodec.decode(rule.conditionJson).condition)
                        }.getOrDefault("Некорректное сохранённое условие")
                        Text(
                            summary,
                            fontSize = 11.sp,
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
                        HorizontalDivider()
                    }
                }
            }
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
            ) { Text(if (running) "Проверка…" else "Запустить активные правила") }
            if (results.isNotEmpty()) {
                Text("Результат проверки · ${resultDate ?: "—"}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                results.forEach { result ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = when {
                                !result.requiredMetricsAvailable -> MaterialTheme.colorScheme.surfaceVariant
                                result.matched -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surface
                            }
                        )
                    ) {
                        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(result.ruleName, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                            Text(
                                when {
                                    !result.requiredMetricsAvailable -> "Недостаточно данных"
                                    result.matched -> "Условие выполнено"
                                    else -> "Условие не выполнено"
                                },
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = if (result.matched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(result.explanation, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Text(
                "Проверка запускается вручную и показывает локальный результат. Автоматический запуск по расписанию и системные уведомления для правил ещё не включены.",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
    Card(shape = RoundedCornerShape(14.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Условие ${index + 1}", fontWeight = FontWeight.Medium, fontSize = 12.sp)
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
                    fontSize = 10.sp,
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
    is RuleCondition.Compare -> "${ruleMetricLabel(condition.metric)} ${ruleOperatorLabel(condition.operator)} ${formatNumber(condition.threshold)}"
    is RuleCondition.PercentChange -> "Изменение ${ruleMetricLabel(condition.metric)} ${ruleOperatorLabel(condition.operator)} ${formatNumber(condition.thresholdPercent)}%"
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
            Text("Автоматические правила и уведомления", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Периодическая проверка работает локально, без сети. WorkManager запускается приблизительно и может быть отложен Android в энергосбережении.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Проверять правила по расписанию", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    Text("По умолчанию выключено", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Тихие часы", fontWeight = FontWeight.Medium, fontSize = 13.sp)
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
            Text(
                if (systemNotificationsAllowed) {
                    "Разрешение Android на системные уведомления выдано."
                } else {
                    "Системные уведомления пока запрещены. Совпадения всё равно сохраняются в центре приложения."
                },
                fontSize = 11.sp,
                color = if (systemNotificationsAllowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!systemNotificationsAllowed) {
                OutlinedButton(
                    onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Разрешить системные уведомления") }
            }
            errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
            savedMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp) }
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
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun notificationCategoryLabel(category: String): String = when (category) {
    "RULE_PENDING" -> "Правило · ожидает системной доставки"
    "RULE" -> "Правило · доставлено"
    else -> category
}

@Composable
private fun NotificationCenterCard(
    items: List<NotificationHistoryEntity>,
    onMarkRead: suspend (String) -> Unit,
    onDelete: suspend (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var busyId by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val unreadCount = items.count { !it.read }

    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Центр уведомлений", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Последние ${LocalNotificationPolicy.NOTIFICATION_CENTER_LIMIT} локальных сообщений · непрочитано: $unreadCount",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (items.isEmpty()) {
                Text(
                    "Пока нет сообщений. Совпадения пользовательских правил появляются здесь после ручного запуска.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                items.forEach { notification ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                notification.title,
                                fontWeight = if (notification.read) FontWeight.Normal else FontWeight.SemiBold,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                if (notification.read) "Прочитано" else "Новое",
                                color = if (notification.read) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                fontSize = 10.sp
                            )
                        }
                        Text(notification.body, fontSize = 11.sp)
                        Text(
                            "${notificationCategoryLabel(notification.category)} · ${formatSavedReportTime(notification.sentAtEpochMs)}",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                ) { Text("Прочитано") }
                            }
                            TextButton(
                                enabled = busyId == null,
                                onClick = {
                                    scope.launch {
                                        busyId = notification.id
                                        errorMessage = null
                                        try {
                                            onDelete(notification.id)
                                        } catch (error: Exception) {
                                            errorMessage = error.message ?: "Не удалось удалить сообщение."
                                        } finally {
                                            busyId = null
                                        }
                                    }
                                }
                            ) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                        }
                        HorizontalDivider()
                    }
                }
            }
            errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 11.sp) }
            Text(
                "Сейчас это локальный центр внутри приложения. Android-каналы, системная доставка и фоновое расписание ещё не включены.",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExperimentManagerCard(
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

    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Эксперименты", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Сохраняй гипотезу, период, признак, лаг и критерий. Результат строится по сопоставленным календарным дням и не означает причинность.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
            OutlinedTextField(
                value = startDate,
                onValueChange = { startDate = it; errorMessage = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Начало периода · ГГГГ-ММ-ДД") }
            )
            OutlinedTextField(
                value = endDate,
                onValueChange = { endDate = it; errorMessage = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Конец периода · ГГГГ-ММ-ДД") }
            )
            RuleDropdown(
                label = "Музыкальный признак",
                selected = predictor,
                options = listOf(
                    ExperimentPredictor.LISTENING_EVENTS.name to "Число музыкальных событий",
                    ExperimentPredictor.UNIQUE_TRACKS.name to "Уникальные треки",
                    ExperimentPredictor.UNIQUE_ARTISTS.name to "Уникальные исполнители",
                    ExperimentPredictor.UNIQUE_ALBUMS.name to "Уникальные альбомы",
                    ExperimentPredictor.UNIQUE_GENRES.name to "Уникальные жанры"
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
            errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
            Button(
                onClick = {
                    errorMessage = null
                    val definition = buildDefinition()
                    if (definition != null && !saving) {
                        scope.launch {
                            saving = true
                            try {
                                onSaveExperiment(editingId, definition)
                                clearForm()
                            } catch (error: Exception) {
                                errorMessage = "Не удалось сохранить эксперимент: ${error.message ?: "ошибка базы данных"}"
                            } finally {
                                saving = false
                            }
                        }
                    }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    when {
                        saving -> "Сохранение…"
                        editingId == null -> "Сохранить эксперимент"
                        else -> "Сохранить изменения"
                    }
                )
            }
            if (editingId != null) {
                TextButton(onClick = ::clearForm, enabled = !saving, modifier = Modifier.fillMaxWidth()) { Text("Отмена редактирования") }
            }
            HorizontalDivider()
            Text("Сохранённые эксперименты · ${experiments.size}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            if (experiments.isEmpty()) {
                Text(
                    "Экспериментов пока нет. Сохрани гипотезу и параметры, затем запусти её из списка.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                experiments.forEach { experiment ->
                    val snapshot = runCatching { ExperimentSnapshotCodec.decode(experiment.configurationJson) }.getOrNull()
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(experiment.title, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        Text(
                            experiment.hypothesis,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${experiment.periodStart ?: "—"} — ${experiment.periodEnd ?: "—"} · статус: ${experimentStatusLabel(snapshot?.result?.status, experiment.status)}",
                            fontSize = 11.sp
                        )
                        if (snapshot?.result != null) {
                            val result = snapshot.result
                            Text(
                                "n=${result.sampleSize} · Pearson ${result.pearson?.let(::formatNumber) ?: "—"} · " +
                                    "Spearman ${result.spearman?.let(::formatNumber) ?: "—"} · ${evidenceLabel(result.evidenceLevel)}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(result.explanation, fontSize = 11.sp)
                        } else if (snapshot == null) {
                            Text(
                                "Снимок эксперимента не удалось прочитать. Его исходные поля сохранены.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Text(
                                "Параметры сохранены, результат ещё не рассчитан.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                enabled = snapshot != null && runningId == null && deletingId == null && !saving,
                                onClick = {
                                    val def = snapshot?.definition ?: return@TextButton
                                    editingId = experiment.id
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
                        HorizontalDivider()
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

@Composable
private fun MetricAnalyticsCard(
    metric: com.mindsictrakcer.app.domain.analytics.MetricSummary,
    series: List<Double?>,
    timeline: com.mindsictrakcer.app.domain.markers.MarkerTimelineOverlay?
) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(metric.label, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            if (timeline != null && timeline.markerDates.isNotEmpty()) {
                Text(
                    "Дневные средние · вертикальные линии — пользовательские метки (${timeline.markerDates.size})",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MarkerOverlayTimelineChart(timeline)
            } else {
                Sparkline(series.take(30).reversed())
            }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Среднее", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), fontSize = 12.sp)
                Text(metric.average?.let(::formatNumber) ?: "—", fontWeight = FontWeight.Medium)
            }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Медиана", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), fontSize = 12.sp)
                Text(metric.median?.let(::formatNumber) ?: "—", fontWeight = FontWeight.Medium)
            }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Наблюдаемый диапазон", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), fontSize = 12.sp)
                Text(if (metric.minimum != null && metric.maximum != null) "${formatNumber(metric.minimum)}–${formatNumber(metric.maximum)}" else "—", fontWeight = FontWeight.Medium)
            }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Записей", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), fontSize = 12.sp)
                Text(metric.count.toString(), fontWeight = FontWeight.Medium)
            }
            if (metric.changeFromPreviousSeven != null) {
                Text("Изменение среднего последних 7 записей относительно предыдущих 7: ${signed(metric.changeFromPreviousSeven)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
            } else {
                Text("Для сравнения периодов пока недостаточно двух групп по 7 оценок.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
            }
        }
    }
}

@Composable
private fun MarkerOverlayTimelineChart(
    timeline: com.mindsictrakcer.app.domain.markers.MarkerTimelineOverlay
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val markerColor = MaterialTheme.colorScheme.tertiary
    val segments = com.mindsictrakcer.app.domain.analytics.TimelineChartGeometry.dateSegments(
        timeline.dailyValues.entries.map { it.key to it.value },
        timeline.startDate,
        timeline.endDate
    )
    val markerPositions = com.mindsictrakcer.app.domain.analytics.TimelineChartGeometry.markerXFractions(
        timeline.markerDates, timeline.startDate, timeline.endDate
    )
    Canvas(Modifier.fillMaxWidth().height(64.dp)) {
        val verticalInset = 6.dp.toPx()
        val drawableHeight = (size.height - verticalInset * 2).coerceAtLeast(0f)
        fun position(point: com.mindsictrakcer.app.domain.analytics.TimelineChartPoint) =
            Offset(point.xFraction * size.width, verticalInset + point.yFraction * drawableHeight)
        markerPositions.forEach { fraction ->
            val markerX = fraction * size.width
            drawLine(markerColor, Offset(markerX, 0f), Offset(markerX, size.height), strokeWidth = 1.dp.toPx())
        }
        segments.forEach { segment ->
            if (segment.size >= 2) {
                val path = Path()
                segment.forEachIndexed { index, point ->
                    val offset = position(point)
                    if (index == 0) path.moveTo(offset.x, offset.y) else path.lineTo(offset.x, offset.y)
                }
                drawPath(path, lineColor, style = Stroke(width = 2.dp.toPx()))
            }
            segment.forEach { point ->
                drawCircle(lineColor, radius = 2.5.dp.toPx(), center = position(point))
            }
        }
    }
}

@Composable
private fun Sparkline(values: List<Double?>) {
    val segments = com.mindsictrakcer.app.domain.analytics.TimelineChartGeometry.indexSegments(values)
    val lineColor = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(48.dp)) {
        val verticalInset = 4.dp.toPx()
        val drawableHeight = (size.height - verticalInset * 2).coerceAtLeast(0f)
        fun position(point: com.mindsictrakcer.app.domain.analytics.TimelineChartPoint) =
            Offset(point.xFraction * size.width, verticalInset + point.yFraction * drawableHeight)
        segments.forEach { segment ->
            if (segment.size >= 2) {
                val path = Path()
                segment.forEachIndexed { index, point ->
                    val offset = position(point)
                    if (index == 0) path.moveTo(offset.x, offset.y) else path.lineTo(offset.x, offset.y)
                }
                drawPath(path, lineColor, style = Stroke(width = 2.dp.toPx()))
            }
            segment.forEach { point ->
                drawCircle(lineColor, radius = 2.5.dp.toPx(), center = position(point))
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
            Text(value, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ValuePill(label: String, value: Double?) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
        Text("$label: ${value?.let(::formatNumber) ?: "—"}", Modifier.padding(horizontal = 10.dp, vertical = 7.dp), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
private fun EmptyCard(title: String, subtitle: String) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
        }
    }
}


@Composable
private fun AssociationRow(
    label: String,
    result: com.mindsictrakcer.app.domain.analytics.AssociationResult
) {
    val presentation = presentDailyAssociation(
        pearson = result.pearson,
        sampleSize = result.sampleSize,
        metric = label.lowercase(Locale.forLanguageTag("ru")),
    )
    var technicalDetailsExpanded by remember(label, result.sampleSize) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, fontWeight = FontWeight.Medium, fontSize = 12.sp)
        Text(presentation.headline, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Text(presentation.explanation, fontSize = 12.sp)
        Text(
            "${result.sampleSize} совпавших календарных дней",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = { technicalDetailsExpanded = !technicalDetailsExpanded }) {
            Text(if (technicalDetailsExpanded) "Скрыть технические детали" else "Технические детали")
        }
        if (technicalDetailsExpanded) {
            if (presentation.coefficientsVisible) {
                Text(
                    "Pearson r = ${result.pearson?.let(::formatNumber) ?: "—"} · Spearman ρ = ${result.spearman?.let(::formatNumber) ?: "—"}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    "Численные коэффициенты скрыты до накопления 8 совпавших календарных дней.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(presentation.evidenceLabel, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
private fun shareDiagnosticReport(
    context: Context,
    moodEntryCount: Int,
    musicEventCount: Int,
    latestSync: com.mindsictrakcer.app.data.db.SyncHistoryEntity?,
    description: String
) {
    val version = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
    }.getOrDefault("unknown")
    val report = buildString {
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
        appendLine("Отчёт не содержит OAuth-токенов, названий треков, исполнителей или значений эмоциональных оценок.")
    }
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "MindsicTrakcer — отчёт об ошибке")
        putExtra(Intent.EXTRA_TEXT, report)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Отправить отчёт об ошибке"))
}

private fun formatDateTime(value: String): String = runCatching {
    LocalDateTime.parse(value).format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.forLanguageTag("ru")))
}.getOrDefault(value)

private fun formatNumber(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.2f", value)
private fun signed(value: Double): String = (if (value > 0) "+" else "") + formatNumber(value)
private fun rangeText(range: com.mindsictrakcer.app.data.importer.NumericRange?): String =
    range?.let { "${formatNumber(it.min)}–${formatNumber(it.max)} (${it.count})" } ?: "нет значений"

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


private fun uiConnectionTitle(state: YandexConnectionState): String = when (state) {
    YandexConnectionState.NotConfigured -> "Нет подключения"
    YandexConnectionState.NeedsAuthorization -> "Нужен новый токен"
    is YandexConnectionState.Ready -> state.accountLabel ?: "Подключена"
    is YandexConnectionState.Unavailable -> if (state.reason.startsWith("Проверяем")) "Проверяем доступ…" else "Проверка недоступна"
}

private fun buildDiagnosticReport(
    context: Context,
    moodEntryCount: Int,
    musicEventCount: Int,
    latestSync: com.mindsictrakcer.app.data.db.SyncHistoryEntity?,
    latestImport: com.mindsictrakcer.app.data.db.ImportBatchEntity?,
    description: String
): String {
    val version = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
    }.getOrDefault("unknown")
    return com.mindsictrakcer.app.domain.diagnostics.DiagnosticReportBuilder.build(
        com.mindsictrakcer.app.domain.diagnostics.DiagnosticReportInput(
            generatedAt = java.time.Instant.now().toString(),
            appVersion = version,
            device = "${Build.MANUFACTURER} ${Build.MODEL}",
            androidVersion = Build.VERSION.RELEASE,
            androidApi = Build.VERSION.SDK_INT,
            moodEntryCount = moodEntryCount,
            musicEventCount = musicEventCount,
            latestSyncStatus = latestSync?.status,
            latestSyncSource = latestSync?.source,
            latestImportStatus = latestImport?.status,
            latestImportInserted = latestImport?.insertedRows,
            latestImportDuplicates = latestImport?.duplicateRows,
            latestImportSkipped = latestImport?.skippedRows,
            userDescription = description
        )
    )
}

private fun shareDiagnosticText(context: Context, report: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "MindsicTrakcer — отчёт об ошибке")
        putExtra(Intent.EXTRA_TEXT, report)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Отправить отчёт об ошибке"))
}

@Composable
internal fun ToolScreen(
    page: Page,
    diagnostic: (String) -> String,
    settings: SettingsRepository,
    entryCount: Int,
    latestBatch: com.mindsictrakcer.app.data.db.ImportBatchEntity?,
    latestYandexSync: com.mindsictrakcer.app.data.db.SyncHistoryEntity?,
    preview: CsvImportPreview?,
    csvExportFolderUri: String?,
    csvFolderAccessNeedsReauthorization: Boolean,
    onChooseCsvFolder: () -> Unit,
    onClearCsvFolder: () -> Unit,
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
    csvReminderTimes: String,
    onSaveCsvReminderTimes: (String) -> Unit,
    onRetryYandexValidation: () -> Unit,
    onConnectYandex: (String) -> Unit,
    onSyncYandex: () -> Unit,
    onImportYandexArchive: () -> Unit,
    onDisconnectYandex: () -> Unit
) {
    var tokenInput by remember { mutableStateOf("") }
    var replaceToken by rememberSaveable { mutableStateOf(false) }
    var intervalInput by rememberSaveable(syncInterval) { mutableStateOf(syncInterval) }
    var intervalError by remember { mutableStateOf<String?>(null) }
    var csvReminderTimesInput by rememberSaveable(csvReminderTimes) { mutableStateOf(csvReminderTimes) }
    var csvReminderTimesError by remember { mutableStateOf<String?>(null) }
    var showColumnMappingEditor by remember(preview) { mutableStateOf(preview?.mappingError != null) }
    var columnMappingDraft by remember(preview) { mutableStateOf(preview?.columnMapping ?: CsvColumnMapping()) }
    var errorDescription by rememberSaveable { mutableStateOf("") }
    var pendingDiagnosticReport by remember { mutableStateOf<String?>(null) }

    val nav = LocalNav.current
    val context = LocalContext.current
    val diagnosticFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val report = pendingDiagnosticReport
        pendingDiagnosticReport = null
        if (uri != null && report != null) {
            runCatching {
                val output = context.contentResolver.openOutputStream(uri)
                    ?: error("Не удалось открыть файл для записи.")
                output.use { it.write(report.toByteArray(Charsets.UTF_8)) }
            }.onSuccess {
                toast(context, "Технический отчёт сохранён.")
            }.onFailure { error ->
                toast(context, "Не удалось сохранить отчёт: ${error.message ?: "ошибка записи"}")
            }
        }
    }
    val yandexScheduleFlow = remember(context) { YandexSyncScheduler.observeSchedule(context) }
    val yandexScheduleInfo by yandexScheduleFlow.collectAsState(initial = YandexSyncScheduleInfo.EMPTY)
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
        Page.DASHBOARD -> DashboardEditor(settings)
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
                        Jump(Page.ACCOUNT, uiConnectionTitle(yandexState), blue = true)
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
                    YandexSyncScheduleStatus(yandexScheduleInfo)
                }
            }
        }
        item { Panel {
                Subhead("Напоминания об экспорте Mind Tracker")
                Hint("Укажите время в формате HH:mm через запятую. По умолчанию: 09:00,15:00,22:00. Пустое поле выключает напоминания. Android может задерживать фоновую доставку.")
                OutlinedTextField(
                    value = csvReminderTimesInput,
                    onValueChange = { csvReminderTimesInput = it; csvReminderTimesError = null },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Время напоминаний") }
                )
                csvReminderTimesError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
                Button(
                    onClick = {
                        runCatching { CsvReminderSchedule.parse(csvReminderTimesInput) }
                            .onSuccess { onSaveCsvReminderTimes(csvReminderTimesInput.trim()) }
                            .onFailure { csvReminderTimesError = it.message ?: "Некорректное расписание." }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Сохранить расписание напоминаний") }
                Text("Сейчас: ${if (csvReminderTimes.isBlank()) "выключены" else csvReminderTimes}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } }
        }
        Page.AUTOMATION -> Feed {
            item {
                RedesignedRuleAutomationSettingsCard(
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
            item {
                Panel {
                    Subhead("Управление автоматизацией")
                    Hint("Правила определяют условия для локальных уведомлений, а эксперименты помогают сравнивать периоды и проверять гипотезы.")
                    Jump(Page.RULES, "Создание, настройка и запуск пользовательских правил")
                    HorizontalDivider()
                    Jump(Page.EXPERIMENTS, "Создание и выполнение экспериментов")
                }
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
                    HorizontalDivider()
                    Text("Автоматическое обнаружение экспортов", fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            csvExportFolderUri.isNullOrBlank() -> "Каталог не выбран. Можно предоставить постоянный доступ к папке с экспортами Mind Tracker."
                            csvFolderAccessNeedsReauthorization -> "Доступ к выбранному каталогу отозван или недоступен. Выберите папку повторно; уже импортированные файлы не будут загружены повторно."
                            else -> "Каталог выбран. Приложение ежедневно проверяет CSV и автоматически импортирует только файлы с однозначным сопоставлением колонок."
                        },
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onChooseCsvFolder, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(when {
                            csvExportFolderUri.isNullOrBlank() -> "Выбрать папку экспортов"
                            csvFolderAccessNeedsReauthorization -> "Повторно предоставить доступ"
                            else -> "Изменить папку экспортов"
                        })
                    }
                    if (!csvExportFolderUri.isNullOrBlank()) OutlinedButton(
                        onClick = onClearCsvFolder, enabled = !busy, modifier = Modifier.fillMaxWidth()
                    ) { Text("Отключить автоматическое обнаружение") }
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
                val syncSummary = summarizeYandexSync(latestYandexSync)
                if (syncSummary == null) {
                    Hint("Синхронизация ещё не выполнялась.")
                } else {
                    Text(
                        syncSummary.statusText,
                        color = if (syncSummary.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Hint("Время: ${syncSummary.completedAtText} · ${syncSummary.countsText}")
                    if (syncSummary.failed) Hint("Подробности последней ошибки доступны в техническом отчёте.")
                }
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
                    OutlinedButton(
                        onClick = {
                            onImportYandexArchive()
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Проверить JSON из архива данных Яндекса") }
                    Hint("Импортируются только события раньше дня, предшествующего самой ранней сохранённой API-дате. Этот день-буфер и все более поздние даты исключаются из-за возможной разницы часовых поясов. Нужна распакованная JSON-выгрузка.")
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
                Hint("Не вставляйте токены, личные записи, названия треков, исполнителей или содержимое CSV. Секреты и контактные данные маскируются.")
                OutlinedTextField(errorDescription, { errorDescription = it }, Modifier.fillMaxWidth(),
                    minLines = 4, label = { Text("Описание проблемы") })
            } }
            item {
                val report = runCatching { diagnostic(errorDescription) }.getOrElse {
                    "Не удалось сформировать технический отчёт. Попробуйте повторить действие."
                }
                Panel {
                    Subhead("Предпросмотр отчёта")
                    Hint(report)
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("MindsicTrakcer diagnostic report", report))
                            toast(context, "Технический отчёт скопирован.")
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Скопировать") }
                    OutlinedButton(
                        onClick = {
                            pendingDiagnosticReport = report
                            diagnosticFileLauncher.launch("mindsic-diagnostic-${java.time.LocalDate.now()}.txt")
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Сохранить TXT") }
                    Action("Поделиться", Icons.Outlined.Share, !busy) { onReportError(report) }
                }
            }
        }
        else -> error("Unknown tool $page")
    }
}



@Composable
internal fun DashboardEditor(settings: SettingsRepository) {
    val nav = LocalNav.current
    val current by settings.dashboardWidgets.collectAsState(initial = emptyList())
    if (current.isEmpty()) { BusyLine("Загружаем настройки"); return }
    var encoded by rememberSaveable { mutableStateOf(DashboardWidgetConfig.encode(current)) }
    val draft = DashboardWidgetConfig.decode(encoded)
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    GuardBack(draft != current) { if (!saving) discard = true }
    if (discard) Confirm("Выйти без сохранения?", "Прежний порядок останется на главной.",
        "Выйти", { discard = false }, nav::pop)
    Feed {
        item { Hint("Выберите хотя бы один блок. Стрелками можно изменить порядок на главной.") }
        items(draft + DashboardWidget.entries.filterNot { it in draft }, key = { it.id }) { widget ->
            val index = draft.indexOf(widget)
            Panel(Modifier.animateItem()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(index >= 0, {
                        encoded = DashboardWidgetConfig.encode(DashboardWidgetConfig.toggle(draft, widget, it))
                    }, enabled = !saving && (index < 0 || draft.size > 1),
                        modifier = Modifier.semantics { contentDescription = widget.title })
                    Text(widget.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    if (index >= 0) {
                        listOf(-1, 1).forEach { step ->
                            IconButton(enabled = !saving && index + step in draft.indices,
                                onClick = { encoded = DashboardWidgetConfig.encode(DashboardWidgetConfig.move(draft, widget, step)) }) {
                                Icon(if (step < 0) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                                    (if (step < 0) "Выше · " else "Ниже · ") + widget.title)
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                error?.let { Hint(it, MaterialTheme.colorScheme.error) }
                Action("Сохранить", enabled = !saving) {
                    saving = true
                    scope.launch {
                        runCatching { settings.setDashboardWidgets(draft) }
                            .onSuccess { nav.pop() }
                            .onFailure { error = "Не удалось сохранить настройки"; saving = false }
                    }
                }
                Action("По умолчанию", enabled = !saving, secondary = true) {
                    encoded = DashboardWidgetConfig.encode(DashboardWidgetConfig.DEFAULTS)
                }
            }
        }
    }
}


@Composable
private fun AnalyticsDetailScreen(
    page: Page,
    entries: List<MoodEntryEntity>,
    artistMoodInsights: List<com.mindsictrakcer.app.domain.analytics.ArtistMoodInsight>,
    crossDomainAnalysis: CrossDomainAnalysis,
    crossDomainLoading: Boolean,
    crossDomainError: String?,
    insights: List<InsightEntity>,
    onDismissInsight: (String) -> Unit
) {
    when (page) {
        Page.BASELINE -> {
            val baseline = remember(entries) { PersonalBaselineEngine.analyze(entries, LocalDate.now()) }
            Feed {
                item {
                    Subhead("Личный базовый уровень")
                    Hint("Сравнение недавних наблюдений с индивидуальной историей, а не с популяционной нормой.")
                }
                item { PersonalBaselineCard(baseline) }
                item { BaselineInsightsCard(insights.filter { it.status == "NEW" }.take(8), onDismissInsight) }
            }
        }
        Page.LINKS -> Feed {
            item {
                Subhead("Музыка и состояние")
                Hint("Описательные ассоциации по календарным дням и задержкам. Эти результаты не доказывают причинность.")
            }
            item {
                CrossDomainInsightsCard(
                    analysis = crossDomainAnalysis,
                    loading = crossDomainLoading,
                    error = crossDomainError
                )
            }
            item { ArtistMoodCorrelationCard(artistMoodInsights) }
        }
        else -> Unit
    }
}


@Composable
private fun YandexSyncScheduleStatus(info: YandexSyncScheduleInfo) {
    val message = when {
        info.isRunning -> "Фоновая синхронизация сейчас выполняется."
        info.nextEligibleAtEpochMs != null -> {
            val next = java.time.Instant.ofEpochMilli(info.nextEligibleAtEpochMs)
                .atZone(java.time.ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru")))
            "Следующее допустимое время по WorkManager: $next. Фактический запуск может быть позже."
        }
        info.isScheduled -> "Задача запланирована; ближайшее допустимое время пока не рассчитано."
        else -> "Фоновая синхронизация не запланирована."
    }
    Text(message, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
