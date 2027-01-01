# Полный аудит и единый план завершения Mindsic Trakcer

Дата исходного аудита и бета-укрепления: 2026-12-26. Проверяемая ветка: `feature/yandex-music-history`. Основа PR #2: `fix/androidx-api36-aar-metadata`. PR #1 не изменялся.

> **Исторический статус документа.** Исходная таблица соответствия ТЗ и матрица 30 сценариев ниже фиксируют baseline на 2026-12-26, а не текущее состояние реализации. Более поздние дополнения сохраняют историю проверок. Текущий статус функций ведётся в [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md), актуальные build/CI evidence — в [BUILD.md](BUILD.md) и [state.json](state.json). Старые строки и CI SHA нельзя трактовать как latest status.

## Источники и метод

Проверены дерево репозитория, история последних коммитов, PR #1 и #2, исходники Room/DAO, CSV importer/repository, Yandex adapter/repository, TokenVault, backup manager, Compose entry point/screens/theme, manifest, Gradle configuration, workflow и имеющиеся unit tests. Исходный документ «MINDSIC TRAKCER. Полное техническое задание…» прочитан из предоставленного пользователем файла (29 функциональных разделов 1–29, плюс вводный раздел 0, 30 сценариев и критерии готовности).

Статусы оценивают не наличие имени класса, а проверяемую реализацию. «Выполнено» используется только для узких функций, чьё поведение подтверждено кодом и имеющимися тестами. Полная готовность приложения не подтверждена.

## Сводный вывод

Репозиторий остаётся неполной реализацией Android-приложения относительно исходного ТЗ; успешный CI не означает feature-complete release. По более поздней матрице `IMPLEMENTATION_STATUS.md` реализованы и частично проверены Room v2, CSV preview/import с ручным mapping, AES-GCM token vault, read-only Yandex Music history sync, музыкальная статистика, описательная и cross-domain аналитика, Personal Baseline, Music Eras, marker comparisons/insight overlays, experiments, custom rules с периодической оценкой, notifications/history, reports с сохранёнными snapshots, календарные overlays, конфигурируемые dashboard cards и ZIP backup/restore. Эти функции имеют разные уровни полноты и проверки: ряд сценариев требует проверки на физическом устройстве; остаются ограничения Yandex API, source-file identity в CSV, производительность больших наборов, полная dashboard/widget-модель, дополнительные experiment/rule scenarios, Room schema snapshots, физический перенос backup между устройствами и проверки низкоуровневых filesystem failures. См. актуальную матрицу `IMPLEMENTATION_STATUS.md`; не трактовать наличие реализации как доказательство полного соответствия ТЗ.

### Историческая сверка противоречий документации — baseline 2026-12-26

- README ранее ошибочно заявлял, что Yandex API не подключён и синхронизация выключена. Это устаревшее описание: код содержит рабочий HTTP adapter, проверку `/account/status`, запрос `/music-history?fullModelsCount=200`, TokenVault, UI и Room import. Пользователь также подтвердил реальную проверку токена и синхронизацию на своём аккаунте. Поэтому ручная интеграция считается реализованной на уровне подтверждённого пользователем сценария, но автоматизация, полнота истории, устойчивость API и независимый повторный live-тест не подтверждены этим аудитом.
- README и IMPLEMENTATION_STATUS ранее называли часть функциональности реализованной шире фактического объёма. Ни Room Entity для insights/rules/experiments/notifications, ни наличие зависимостей WorkManager/DataStore не означают, что эти функции работают.
- Backup manager действительно создаёт ZIP с manifest, SHA-256 и SQLite integrity checks, использует временный файл и откат при неудачном открытии БД. Однако это не полная реализация требований: нет парольного шифрования, нет отдельного тестового набора восстановления, нет доказательства переноса на другое устройство и совместимости произвольных будущих версий.
- CSV importer реально поддерживает UTF-8/UTF-16 BOM/Windows-1251 fallback, несколько разделителей, кавычки/переносы строк, предварительный просмотр и импорт только mood/energy/stress. Ручного сопоставления произвольных колонок нет; шкалы не известны и не нормализуются.
- CI workflow runs AAR audit, AndroidX/Compose audit, unit tests, Android 36 SQLite migration instrumentation and Debug APK. Push Run #506 (`52020497367`) and PR Run #507 (`52020504993`) passed on source SHA `5fda106bee1d075c9ef2e5a300353bd7b6986a00`, including APK upload and beta prerelease publication. This confirms a Debug CI build and SQLite-backed migration SQL test, not a signed Release APK, full Room schema migration validation or physical-device validation.
- В репозитории нет Gradle wrapper JAR/scripts. Для сборки требуется локальный Gradle/Android SDK либо успешный CI environment.

## Таблица соответствия первоначальному ТЗ

| Пункт ТЗ | Компоненты / файлы | Статус | Фактически работает | Недостающее / дефект | Исправление и критерий готовности |
|---|---|---|---|---|---|
| 1. Исходные условия, local-first, перенос | Room, backup manager, manifest | Частично выполнено | Локальная SQLite, экспорт/восстановление DB | Перенос и полная проверка не доказаны; backup не содержит данные, хранимые вне DB, если они появятся | Версионированный backup всего пользовательского состояния; успешный round-trip и перенос на чистую установку |
| 2. Дизайн-система | Theme.kt, MindsicApp.kt, MusicScreen.kt | Частично выполнено | Палитра и system light/dark theme | Нет ручного выбора/сохранения темы; нет шрифтов/полной визуальной системы; не проверена адаптивность на устройстве | Полный UI review на целевом размере, доступность, темы system/light/dark, screenshot/UI tests |
| 3. Технологический стек | Gradle, Compose, Room, WorkManager/DataStore dependencies | Частично выполнено | Kotlin, Compose, Material3, Room, Coroutines; зависимости WorkManager/DataStore | WorkManager worker/scheduler подключены для периодического Yandex sync, DataStore HH:MM:SS interval UI реализован; прочие settings не завершены; нет wrapper | Настройки DataStore, worker, wrapper и воспроизводимая сборка |
| 4. Источники данных | Yandex adapter, CSV importer | Частично выполнено | Независимые ручные пути импорта | Нет fallback archive import Yandex; нет полной диагностики источников | Отдельные адаптеры/контракты, обработка ошибок и независимые тесты |
| 4.1. Яндекс Музыка | YandexMusicDataSource.kt, YandexSyncRepository.kt, TokenVault.kt | Частично выполнено | Проверка токена, получение day-based history, Keystore, ручной Room import, журнал sync; недостающие fullModel для track items разрешаются через POST /music-history/items по trackId+albumId пакетами по 100; исходные повторные occurrences сохраняются; unresolved count отражается в sync description; hasMore=null | API unofficial; нет pagination/cursor/reconciliation и immutable play-event ID; occurrence-derived key зависит от порядка; exact time/played duration недоступны; synthetic fixtures есть, live response fixture и повторный live sync не выполнены в этой сессии | Live contract fixture, устойчивый event identity если upstream предоставит его, retry/backoff, token-expired recovery, bounded overlapping sync; не объявлять историю полной |
| 4.2. Mind Tracker CSV | MindTrackerCsvImporter.kt, MoodImportRepository.kt, MainActivity.kt | Частично выполнено | Share/OpenDocument, preview, сохраняются только 3 метрики, null values, batch audit, duplicate insert-ignore | Нет ручного mapping; нет нормализации по подтверждённым шкалам; формат реального экспорта покрыт одним предоставленным образцом, не всеми версиями | Mapping UI, scale metadata, preview mapping, import diff с inserted/updated/skipped; тесты реальных fixtures |
| 5. Хранение данных | Entities.kt, Daos.kt, MindsicDatabase.kt | Частично выполнено | Room v2, индексы, миграция 1→2, transactional imports; Android 36 instrumentation test executes migration SQL against real SQLite and verifies colliding legacy rows are preserved before unique-index creation | Большинство сущностей не имеют полноценных DAO; full Room schema/identity-hash validation and exported schema snapshots remain unverified; history list not paged | DAO paging, full Room migration/schema tests, destructive migration prohibition, backup restore round-trip tests |
| 6. Архитектура | data/domain/ui packages | Частично выполнено | Разделение data/domain/ui | UI напрямую управляет DB/repositories, нет полноценных ViewModel/use-case для потоков; некоторые большие Compose функции | Инкрементально вынести use cases/ViewModels без переписывания работающего data layer |
| 7. Dashboard | MindsicApp.kt HomeScreen | Частично выполнено | Базовый обзор эмоций, count music, connection state | Нет объединённого интерактивного графика, динамического приветствия, preview insight, short reports | Реальные daily series, period selection, no-data gaps, navigation details |
| 8. Музыкальная аналитика | MusicScreen.kt, ListeningEventDao | Частично выполнено | Counts, unique track/artist, top artists/tracks, daily activity, paged history | Нет total listening time (duration is track length, not played duration); albums/genres top, fingerprint, diversity and period filters absent; query full dataset tops unfiltered | SQL-backed period queries, genre only if supplied, explicit unknown counts, filters, comparisons |
| 9. Эмоциональная аналитика | DescriptiveAnalytics.kt, AnalyticsScreen | Частично выполнено | Mean/median/min/max/latest, latest 7 vs previous 7 records | No calendar period controls, normalization, missingness display, time trend chart; comparisons by row count not fixed time period | Time-window-aware summaries, normalized only when scale metadata known |
| 10. Correlations | StatisticalAnalysis.kt, MusicCorrelation.kt, MindsicApp.kt | Частично выполнено | Analytics screen now displays same-day Pearson/Spearman between imported event counts and mean mood/energy/stress; coefficients suppressed for n<8; evidence labels reflect n bands | No p-value/time-series inference or confounder adjustment; day-only data cannot establish within-day order | Keep descriptive limits visible; add inference only when data granularity and tests support it |
| 11. Insights Engine | InsightEntity, PersonalBaselineEngine | Частично выполнено | A descriptive personal baseline compares recent 7 calendar days with the preceding 30-day reference period, uses daily means/median/quartiles, requires 14 reference and 3 recent observed days, and suppresses classification when baseline IQR is zero; Analytics UI and unit tests exist | No insight detector, insight persistence workflow, status transitions, scheduler, confidence calibration or multiple-comparison-aware insight selection | Deterministic insight detectors with sample guards, persisted provenance and tests; keep baseline separate from causal claims |
| 12. Music Eras | Listening data only | Не выполнено | No feature | No segmentation or timeline | Rule-based period segmentation with change thresholds, sample adequacy and manual review |
| 13. Markers | MarkerEntity, MarkerDao, MarkerInputValidator, MindsicApp.kt RecordsScreen and RecordsCalendarView | Частично выполнено | Records UI supports create/edit/delete; local date/time and title validation are tested; the calendar day drilldown includes markers alongside mood entries and dated music events | Period comparisons and marker lines on long-range metric timelines are implemented. Marker comparison cards show active persisted insights whose explicit periods overlap the selected before/after windows. The Records calendar marks days covered by active persisted insight periods and shows their descriptions on day selection; malformed, reversed and dismissed periods are excluded. | Add period comparison/overlays without changing imported observation semantics |
| 14. Experiments | ExperimentEntity | Не выполнено | Entity only | No configuration parser, execution engine, lifecycle or result report | Validated experiment configuration and reproducible analysis |
| 15. Custom correlations/rules | CustomRuleEntity + RuleEvaluator | Не выполнено | Entity only | Typed deterministic AND/OR/NOT evaluator with numeric/percent-change/personal-baseline predicates and unit tests; no editor, serialization, persistence or execution scheduler | Rule editor, serialization/persistence, scheduling, integration with real DB metrics and deterministic tests |
| 16. Notifications | Notification entities only, permission in manifest | Не выполнено | Entity models and POST_NOTIFICATIONS permission | No channel creation/delivery scheduler, quiet hours, rate limiting, dedupe or notification center; pure variable renderer now exists | Local notifications pipeline and 25-item inbox with end-to-end tests; renderer has unit tests |
| 17. Reports | PeriodReportEngine, PeriodReportCsvExporter, ReportsScreen | Частично выполнено | Reports destination supports arbitrary date range, 7/30-day presets, date-bounded queries, summary, top artists/tracks, daily mood/energy/stress with missing-day gaps and UTF-8 CSV export through Android SAF; engine/exporter have unit tests | No saved report history, immutable snapshots, report scheduling or shareable report archive | Add saved report snapshots/history and verify SAF export on device |
| 18. Calendar | RecordsCalendarEngine, RecordsCalendarView, Room date-bounded music query | Частично выполнено | Month grid with month navigation and selected-day drilldown; mood entries, markers and music history with an explicit source date are aggregated per day; leap-month and missing/unknown-date behavior tested | No separate calendar destination, scheduled reminders or insight overlays; events with no known source date are not assigned an inferred day | Extend calendar with period summaries/insight overlays only when those workflows are implemented |
| 19. Custom dashboards | No matching implementation | Не выполнено | — | No widget configuration or ordering | Persisted dashboard config and working editor |
| 20. Settings | MoreScreen, SettingsRepository, TokenVault | Частично выполнено | CSV, Yandex token, backup actions and DataStore-backed sync interval controls | Manual theme and other preferences absent | Continue settings only as needed by beta features |
| 21. Device transfer | DatabaseBackupManager.kt, MindsicDatabase.kt, SettingsRepository.kt | Частично выполнено | ZIP database v1, manifest, SHA-256 and SQLite integrity; `VACUUM INTO` snapshot on API 29+; API 26–28 DB+WAL snapshot under Room transaction with held read cursor and verified checkpoint; same 512 MiB DB limit on Export and Restore; `.previous` retained until Room validates recovered copy; old manifests preserve current sync interval; token excluded | No password encryption, cross-device round-trip, API 26–28 runtime or restore crash-injection matrix | Add focused Room/restore instrumentation and cross-device compatibility tests; decide optional archive encryption only if beta use warrants it |
| 22. Performance/stability | DAO page, Room indexes, Coroutines | Частично выполнено | Music history page limit 50; indexes; IO dispatcher for sync/import | Mood entries and top aggregates are not paged; no benchmark/load/worker retry tests; sync API response limited | Paging for all large lists, DB query plans, synthetic large-db benchmark |
| 23. Privacy/security | TokenVault, manifest, backup | Частично выполнено | AES-GCM Android Keystore token; no INTERNET logging; allowBackup=false; no AI/ads SDK in dependencies inspected | Token decrypt key invalidation path not handled explicitly; backup unencrypted; security review not completed | Vault corruption recovery, encrypted backup, manifest/data extraction audit |
| 24. Excluded functionality | Gradle/manifest | Выполнено | No AI/ads/cloud/player integrations identified in inspected source/dependencies | Keep exclusion checks in release audit | Dependency and manifest review on every release |
| 24a. Error diagnostics | MindsicApp.kt | Частично выполнено | More screen share action prepares a user-reviewed text report with optional user description, app/device/Android version, counts and latest sync state; excludes token, track details and emotional values | No automatic crash-log capture or remote endpoint; share action needs physical-device check | Verify share sheet on target device and keep user-controlled sending |
| 25. Navigation | MindsicApp.kt navItems | Частично выполнено | Home, Music, Records, Analytics, Reports and More; calendar is reachable as a mode inside Records; marker CRUD is in Records | Insights, Notification Center, Music Eras, Experiments, Rules editor and configurable Dashboard remain absent | Add destinations only alongside complete user workflows |
| 26. Development process | Repository/docs/CI | Частично выполнено | Source structure, README, original-spec audit, implementation status and CI workflow are maintained; PR #2 description reflects current implementation | Full automated mapping from every acceptance criterion to an executable UI test remains outstanding | Keep existing spec/status/audit synchronized with validated code and tests |
| 27. Test scenarios | app/src/test and app/src/androidTest | Частично выполнено | CSV parser/correction-collision tests; offsetless DST wall-clock test; real SQLite-backed Android 36 migration instrumentation preserving colliding legacy rows; bounded backup snapshot unit tests; Yandex synthetic fixtures for inline/resolved track models, optional response itemId, unresolved counts, repeated occurrences, non-track filtering and DAY_ONLY/UNKNOWN precision; marker validation; descriptive statistics/Pearson/Spearman; typed rules; period report engine/CSV exporter; personal baseline thresholds/missingness; calendar month aggregation including leap February and unknown event dates | Full Room schema/identity-hash migration validation, backup export/restore round-trip and interrupted-restore instrumentation, API 26–28 runtime, live Yandex response fixture, WorkManager/notification delivery, full UI/device tests remain outstanding | Complete the existing test matrix; automate data-integrity scenarios that do not require a physical device |
| 28. Completion criteria | Entire app | Не выполнено | Several foundation/data paths and Music MVP exist | Most product functions absent/unverified; no target device verification; no confirmed release artifact | Every applicable requirement verified; limitations documented; three planned device sessions |
| 29. Work format/deliverables | README/docs/workflow | Частично выполнено | Basic README, integration guide, workflow | No complete architecture/data docs, install guide, complete tests, release artifact | Docs synced with code, reproducible APK and checksums |

## Проверка 30 обязательных сценариев

Статусы ниже описывают текущее покрытие репозитория, а не предполагаемый будущий результат.

| № | Сценарий | Текущее покрытие | Тип проверки | Итог |
|---:|---|---|---|---|
| 1 | Первичная синхронизация Яндекс Музыки | User-confirmed live flow; repository has adapter/import; no reproducible integration fixture | Real account + integration | Не подтверждено в текущем аудите |
| 2 | Получение новых прослушиваний | Insert-ignore + sync counters | Repository test missing | Частично |
| 3 | Повторная синхронизация без дублей | Unique dedup key in Room | Room test missing | Частично |
| 4 | Длительное отсутствие интернета | Exception + FAILED sync audit | Integration/retry test missing | Частично |
| 5 | Истечение/потеря авторизации | HTTP 401 -> NeedsAuthorization | Mock API test missing | Частично |
| 6 | Импорт CSV | Parser + preview + repository | Unit tests | Частично (repo import untested) |
| 7 | Повторный импорт файла | Source fingerprint + unique key | Room test missing | Частично |
| 8 | Импорт новых записей | Batch inserted count | Room test missing | Частично |
| 9 | Файл без показателя | Missing metric remains null; other metrics accepted | Unit tests | Частично (all mapping cases) |
| 10 | Разные числовые шкалы | Raw values retained, ranges observed; no normalization | Unit tests | Частично |
| 11 | Пустая история музыки | UI empty state; DAO queries | Unit/UI test missing | Частично |
| 12 | Пустая эмоциональная история | UI empty state and null summaries | Unit test | Частично |
| 13 | Недостаточно наблюдений | UI now suppresses numeric coefficients for n<8 and labels evidence bands; automated test coverage added | Unit test | Не выполнено по критерию ТЗ |
| 14 | Отчёт за 1–2 дня | Pure period aggregator exists; no UI/persistence/export | Unit test covers inclusive date bounds and gaps | Частично |
| 15 | Трёхдневная сводка | Pure period aggregator exists; no UI/persistence/export | Unit test covers three-day range | Частично |
| 16 | Создание собственной корреляции | No editor/evaluator | — | Не выполнено |
| 17 | Срабатывание пользовательского уведомления | No Android delivery pipeline | Device/integration | Не выполнено |
| 18 | Отсутствующая переменная уведомления | Template renderer is implemented/tested; no delivery pipeline | Unit test | Не выполнено |
| 19 | Дедупликация уведомлений | Unique key column only, no send workflow | Room/integration | Не выполнено |
| 20 | Тихие часы | No scheduler/policy | Unit/device | Не выполнено |
| 21 | Работа после перезапуска | Room persistence exists; no restart instrumentation | Device/instrumentation | Не подтверждено |
| 22 | Фоновая синхронизация | Worker/scheduler implemented for periodic Yandex sync, but no settings control or device validation | Worker/device | Не выполнено |
| 23 | Энергосбережение | No device tests; Android scheduling constraints not modeled | Device | Не подтверждено |
| 24 | Экспорт полной базы | ZIP DB export, manifest, SHA-256 | Instrumentation test missing | Частично |
| 25 | Восстановление на другом устройстве | Restore code exists; no clean-install device test | Device | Не подтверждено |
| 26 | Изменение интервала синхронизации | SyncInterval parser exists; no UI/settings/worker | Unit + device | Не выполнено |
| 27 | Light/dark switch | Follows system setting; no manual switch | UI/device | Частично |
| 28 | Большой объём истории | Music page limit 50; other lists unpaged; no benchmark | Benchmark/device | Частично |
| 29 | Часовые пояса | LocalDateTime + stored zone ID; Yandex day key | Unit/device | Не подтверждено |
| 30 | Отсутствие фиктивной статистики | Empty/null guards; day-level disclaimers; n threshold is too low | Unit/UI | Частично |

## Выявленные технические дефекты и риски

1. **Документация Yandex устарела.** README описывал отключённую интеграцию, хотя она уже реализована и пользователь подтвердил live sync.
2. **Порог корреляции был дефектом предыдущего инкремента и исправлен.** Текущая Analytics screen использует `StatisticalAnalysis` и не показывает Pearson/Spearman при n<8; при n=8–19 результат помечается как предварительный. Корреляции остаются описательными, без причинных и p-value утверждений.
3. **Yandex event identity не гарантирует стабильную идентичность между изменившимися ответами.** occurrence index для повторяющихся треков вычисляется по порядку элементов одного дня. Synthetic fixtures теперь проверяют получение недостающих моделей через POST /music-history/items, включая отсутствие itemId в ответной модели; это не создаёт immutable play-event ID. Если API изменит порядок, ключи могут измениться/сдвинуться. Нужен anonymized live response fixture; без timestamp или event ID нельзя гарантированно отличить отдельные реальные повторы от повторной выдачи API.
4. **API response truncation.** Код всегда возвращает hasMore=false, хотя параметр fullModelsCount=200 может ограничивать детализацию. UI/документация не должны называть импорт полной историей.
5. **Аналитические DAO не фильтруют период.** Top lists и дневные агрегаты относятся ко всей сохранённой истории/фиксированному последнему окну, а не к пользовательскому диапазону.
6. **Mood DAO и UI загружают все эмоциональные записи.** Это не соответствует длительному накоплению больших историй; требуется Paging/limit.
7. **Нормализация эмоциональных оценок не выполнена.** CSV parser сохраняет сырые значения, scale endpoints null. Сравнение между метриками/экспортами с разными шкалами запрещено до определения диапазонов.
8. **Отсутствует ViewModel/use-case orchestration для экранов.** UI непосредственно получает DAO и вызывает репозитории; это увеличивает сложность жизненного цикла и тестирования.
9. **WorkManager/DataStore только в зависимостях.** Ни Worker, ни настройки расписания, ни фоновые повторы не реализованы.
10. **Уведомления только в модели данных/manifest permission.** Нет NotificationChannel, NotificationManager pipeline, template renderer, quiet-hours engine.
11. **Backup v1 не шифруется паролем.** SHA-256 проверяет целостность, но не конфиденциальность; restore code требует тестирования аварийных сценариев.
12. **Нет Gradle wrapper.** CI использует установленный Gradle 8.13; локальная воспроизводимость ограничена.
13. **Текущий workflow не публикует отдельный APK Release asset.** Он загружает APK как Actions artifact с ограниченным сроком хранения.
14. **Тема следует системной настройке, но не предоставляет manual light/dark/system setting.**
15. **Yandex token state и история — разные факты.** UI должен отдельно показывать доступность сохранённой истории и действительность текущего токена; импортированная история не доказывает, что токен всё ещё валиден.

## Единый конечный план реализации

Порядок обусловлен зависимостями данных. Реализовывать инкрементально в текущей ветке, не менять PR #1 и не сливать PR #2 автоматически.

| Приоритет | Блок | Работы | Выходной критерий |
|---|---|---|---|
| P0 | A — целостность данных | Real SQLite migration instrumentation (added and passing); full Room schema/identity-hash migration test and schema snapshot; backup export→restore round-trip; interrupted-restore recovery/rollback tests; paging; корректные ключи; транзакции; импортные отчёты | История не теряется; повторный импорт детерминирован; Room schema migration and restore rollback are covered by executable tests |
| P0 | B — источники/синхронизация | Synthetic Yandex fixtures for model hydration and incomplete responses (implemented); live response fixture; API error states; bounded retries; worker + DataStore HH:MM:SS interval (implemented, default 24h); no false completeness | Ручной и фоновый sync безопасны, токен не логируется, ограничения API видны |
| P0 | C — основные экраны | Complete Dashboard timeline/period controls; Music filters/tops; saved report snapshots | Каждый экран читает реальные DB данные, empty/error/loading states работают |
| P1 | D — статистика | Finish validated Personal Baseline integration into insight detectors; anomaly/insight engine; Music Eras; robust period analytics | Нет количественных выводов при n<8; provenance/limitations сохраняются |
| P1 | E — пользовательские функции | Marker period comparison; typed rule AST AND/OR/NOT editor/persistence/scheduler; experiments; saved studies; dashboard config | Configurations execute against real data and have tests |
| P1 | F — уведомления/отчёты | Local notification worker; quiet hours; rate limit; dedupe; 25-item inbox; saved report snapshots/history | Отправка и история воспроизводимы; лимит 3/day; отсутствующие переменные не показываются |
| P0 | G — безопасность/надёжность | Password-encrypted backup; format migration; vault invalidation recovery; load/performance tests | Restore validated before swap, backup roundtrip, token excluded by default |
| P0 | H — выпуск | Full unit/instrumented/UI test matrix; Android 16 device sessions; CI; APK release asset/checksum | Successful latest commit CI, installable APK, device checks documented |

### Ограничения, которые нельзя «исправить» программным кодом

- Неофициальный Yandex API может измениться или перестать предоставлять историю.
- При дневной точности невозможно восстановить время конкретного воспроизведения, длительность фактического прослушивания, порядок событий внутри дня и лаги короче дневной гранулярности.
- Параметр fullModelsCount=200 ограничивает полноту доступных полных моделей. Пока нет подтверждённой пагинации/архива, нельзя гарантировать полноту всей истории.
- Без стабильного event ID/timestamp невозможно математически безошибочно отличить все повторные выдачи API от повторного реального прослушивания одной композиции в один день.
- WorkManager не гарантирует выполнение в заданную секунду; Doze/OEM battery management могут отложить задачу.
- Для теста на TECNO CL6, Android 16, для проверки уведомлений и реального фонового запуска нужен физический девайс. Эмуляция не доказывает поведение прошивки TECNO.
- Для релизной подписи нужен приватный signing key владельца; debug APK можно собрать без него.

## Правила принятия результата

- «Сборка прошла» не равнозначно «функция работает».
- Статус «Выполнено» присваивается только после теста соответствующего поведения.
- При n<8 correlation engine не выдаёт численную корреляцию/утверждение.
- 8–19 — только предварительное наблюдение; 20+ — предварительный статистический анализ; 30+ — дополнительно оценка устойчивости. Временная зависимость и смешивающие факторы учитываются отдельно.
- День API не может служить точным временем события.
- Никаких искусственных музыкальных жанров, длительности прослушивания, инсайтов или эмоциональных оценок.
- Никакого AI, облака, рекламных SDK, телеметрии или внешних push сервисов.

## Контрольные сессии с пользователем

Сохранить ровно три плановые сессии: (1) установка, навигация, темы; (2) существующий Yandex token, sync, CSV preview/import/reimport, dashboard/music/history/report; (3) background sync, notifications, backup integrity and restore. Только при блокирующем дефекте — одна объединённая повторная проверка. Все доступные unit/Room/UI/CI checks выполнять автономно.

## Итог повторного аудита и интеграции UI — 2026-12-28

Проверяемая функциональная ветка: `feature/yandex-music-history`. Проверенный application/source SHA после выборочной UI-интеграции: `06dcae0d88ab443a1fc34d758a437cc894f9b62f`. Repository HEAD на момент CI-сверки: `3ba56e4d3a794b16a3b77ff5551291e09e8639c8`; на тот момент compare подтверждал 21 последующий commit без изменений `app/` source (изменялись workflow, агентские инструкции и документация). Последующие коммиты этой документационной сессии также не меняли app source. Runs #696/#697 завершились success на application/source SHA; runs #739/#740 завершились success на текущем repository HEAD. Оба последних запуска — `pull_request` events; push run для точного HEAD не обнаружен.

### Принятое решение по UI-ветке

Сравнение текущей функциональной ветки с `feature/full-ui-ux-redesign` на repository HEAD `3ba56e4d...` показывает, что UI-ветка содержит 3 уникальных коммита и существенно отстаёт; перед интеграцией обязательно заново выполнить live compare. Её полный merge/rebase поверх функциональной ветки небезопасен: MindsicApp.kt и MusicScreen.kt были переработаны под более ранние контракты и отличаются от текущих реализаций, в которых уже присутствуют более поздние аналитические, календарные, backup/restore и Yandex-функции.

В функциональную ветку перенесены совместимые части UI:
- Navigation.kt: новая навигационная оболочка с четырьмя корневыми направлениями, вложенными маршрутами, кнопками уведомлений/настроек и адаптивной компоновкой;
- theme/Theme.kt: обновлённые светлая/тёмная палитры, типографика и формы;
- MindsicApp.kt: существующие рабочие экраны подключены к новой оболочке; бизнес-логика импорта, синхронизации, аналитики, отчётов, правил, уведомлений и резервного копирования сохранена; из Analytics добавлен переход к Reports.

Полный перенос отдельных UI-экранов (Home.kt, Journal.kt, Analysis.kt, Reports.kt, Settings.kt, Tools.kt, нового MusicScreen.kt) не выполнен намеренно. Их нужно портировать по одному, сохраняя актуальные data/domain-контракты и проверяя каждый этап. UI-ветка оставлена без изменений. Её исходный CI Run #607 на SHA 83b7426b8627255dfc392cc9326ce4eb7a367dd6 завершился успешно: unit tests, Android 36 migration, UI review на эмуляторе, API 28/26 backup/restore и Debug APK.

### Результаты проверки кода

| ID | Область | Вывод | Приоритет / статус |
|---|---|---|---|
| D-01 | CSV source identity | Коррекция сопоставляет наблюдение по имени файла, номеру строки и локальной дате/времени. Имя файла не является уникальным идентификатором: два разных CSV с одинаковым basename и совпадающими строкой/временем могут быть ошибочно приняты за одну запись. Это подтверждённый риск логики идентификации, но фактическая потеря данных в пользовательской базе не воспроизводилась. | P1 — не исправлено |
| D-02 | Yandex event identity | Upstream не предоставляет подтверждённый immutable play-event ID и точное время. Текущий event ID формируется локально из даты, идентификатора/названия трека, альбома, исполнителей и порядкового номера одинакового occurrence. Это детерминировано для одного и того же состава ответа, но не является гарантированным upstream ID. | Ограничение источника — неустранимо на текущем API-контракте |
| D-03 | Yandex completeness | Ответ не даёт надёжного сигнала полноты/пагинации; hasMore = null намеренно не трактуется как отсутствие следующих страниц. История по датам имеет точность DAY_ONLY, а события без даты остаются UNKNOWN. | Ограничение источника — полнота не подтверждена |
| D-04 | Large dataset performance | В MindsicApp ряд коллекций по-прежнему читается через observeAll(); музыкальная история использует страницы по 50 записей. Нагрузочный тест на большой базе и измерения памяти/времени отсутствуют. | P1 — риск масштабирования, не подтверждённая регрессия |
| D-05 | Analytics | В просмотренных движках сохранены ограничения: пропущенные дни не интерполируются как нулевые, undated music events не назначаются календарным датам, длительность трека не выдаётся за время прослушивания, корреляции не описываются как причинность, малые выборки подавляются. Подтверждённого критического дефекта в просмотренных расчётах не выявлено. | Проверенные guardrails — сохранены |
| D-06 | Backup/restore | Ранее внесённые recovery-механизмы и проверки не переоткрывались как дефекты: durable restore marker, recovery на старте, .previous до подтверждения, repeatable settings apply и API 26/28/36 instrumentation остаются в текущей ветке. | Ранее исправлено; последующее CI подтверждение — #696/#697 на source SHA `06dcae0...` и #739/#740 на repository SHA `3ba56e4...` |
| D-07 | UI integration | Выборочная интеграция навигации и темы выполнена. Полный перенос устаревших UI-экранов не выполнен, чтобы не откатить текущие функции. | Частично выполнено |

### Почему CSV-идентификатор не менялся

Полноценное устранение D-01 требует стабильного идентификатора исходного файла, сохраняемого между повторными импортами и изменениями содержимого. Текущая модель хранит только отображаемое имя файла и batch ID; batch ID меняется при каждом импорте. Надёжное решение, вероятно, потребует расширить persistence-контракт и миграцию Room. В рамках этого прохода схема БД и семантика коррекции не менялись: нельзя безопасно подменять отсутствие устойчивой идентичности эвристикой, которая сама способна создать ложные совпадения. До отдельного решения по модели идентичности этот риск остаётся открытым.

### CI и границы проверки

Историческая заметка о кандидате `ab627dcad711c1417393cdc251f3e2a96d41768f` и PR Run #688 относится к промежуточному состоянию и больше не является текущим CI-статусом. Более поздняя проверка source SHA `06dcae0d...` завершилась success в #696/#697; repository HEAD `3ba56e4d...` прошёл #739/#740. В обоих последних PR runs build job завершил успешно AAR metadata audit, AndroidX/Compose dependency audit, JVM unit tests, Android 36 migration instrumentation, API 28/26 backup/restore instrumentation, Debug APK assembly и artifact upload. Publish job был skipped для pull_request event. Физическая установка на TECNO CAMON 30 / TECNO CL6 и проверка на Android 16 остаются непроверенными.

### Репозиторий и PR

- main и PR #1 не изменялись.
- PR #2 остаётся Open + Draft; base: fix/androidx-api36-aar-metadata. Он не сливался.
- feature/full-ui-ux-redesign оставлена без изменений.
- Изменения внесены только в feature/yandex-music-history; force push и destructive Git operations не выполнялись.

---

## Дополнение: единый реестр устранения дефектов и технических рисков — 2026-12-28

### 1. Решение по структуре документации

Это дополнение является **инженерным планом реализации**, а не новой редакцией продуктового ТЗ.

- Исходное пользовательское ТЗ остаётся единственным первичным источником продуктовых требований.
- `TECHNICAL_SPECIFICATION_V2.md` остаётся уточняющим нормативным документом; его требования не ослабляются и не переписываются этим дополнением.
- Настоящий файл уже является единым аудитом и планом завершения проекта, поэтому реестр добавлен сюда, а не вынесен в отдельный параллельный backlog.
- `IMPLEMENTATION_STATUS.md` и `state.json` продолжают выполнять свои прежние роли: доказательный статус реализации и машинный operational snapshot. Не копировать сюда их полные CI/state таблицы.
- Старые номера D-xx/A-xx сохранены как идентификаторы происхождения находок. Это не означает, что их статус автоматически актуален на новом HEAD.

**Важно:** часть исходных D-xx была проверена на SHA `8c8ed425453107dda556615ccf1eb5de1fce9109`, а часть сведений в актуальных README/status документах уже описывает более позднюю реализацию. Поэтому перед исправлением исполнитель обязан повторно проверить live HEAD и конкретный участок кода. Старый finding — основание для проверки, но не разрешение менять код и не доказательство того, что дефект всё ещё существует.

### 2. Сводный реестр проблем

Статусы в колонке «исходное свидетельство» относятся к ранее проведённым аудитам/документации. Они не являются подтверждением текущего состояния всех веток.

| ID | Область и проблема | Исходное свидетельство | Предполагаемое направление решения |
|---|---|---|---|
| R-01 / D-01 | CSV source identity: два разных файла с одинаковым basename, номером строки и local timestamp могут быть ошибочно сопоставлены как один источник; риск перезаписи наблюдения. | Подтверждено на прежнем functional HEAD; в `KNOWN_FAILURES.md` также отражено. | Спроектировать устойчивую идентичность источника между повторными импортами. Сначала определить доступные URI/document identity, поведение после перемещения/копирования и изменения содержимого; затем согласовать persistence contract и миграцию Room. Не заменять basename другой неустойчивой эвристикой. |
| R-02 / A-01 | CSV и смежные действия могут вести не на тот экран/route либо терять выбранный URI, permission grant, preview или mapping при навигации/Back/recreation. | CSV routing не был доказан в прежнем дополнении Astra; требуется трассировка call chain. | Проследить action → callback → route ID → route resolution → экран → Back/повторный вход. Сохранить URI permission и явное состояние import flow; проверить аналогично backup, restore, export, sync и settings. Исправлять только подтверждённые разрывы маршрута. |
| R-03 / D-02 | OAuth token input мог сохраняться через `rememberSaveable` и попадать в SavedState/Bundle вне защищённого TokenVault. | Подтверждено на прежнем functional HEAD; текущий код требует перепроверки. | Не сохранять секрет в saveable state, Bundle, navigation arguments или logs. Очищать поле после успешной передачи в TokenVault; проверить Activity recreation/process death и диагностические артефакты. |
| R-04 / D-03 / A-02 | Выбор ZIP мог сразу запускать restore без отдельного пользовательского подтверждения; ошибочный архив способен заменить текущую БД. | Подтверждено на прежнем functional HEAD. Более поздние документы описывают staging/recovery/rollback и instrumentation, но это само по себе не доказывает наличие UI confirmation. | Разделить выбор архива и destructive action: показать имя/сводку архива и последствия, дать явные Confirm/Cancel. До подтверждения активная БД не меняется. Проверить повреждённый архив, hash/schema mismatch, несовместимую версию, отмену, rollback и сохранность исходной БД на тестовой базе. |
| R-05 / D-07 / A-02 | Возможная гонка Room/Worker/DAO с заменой DB/WAL/SHM во время restore. | Ранее классифицировано как риск, не воспроизведённая порча; поздние документы подтверждают recovery stages, но требуют проверки общего maintenance gate. | Определить единый lifecycle/maintenance barrier: остановка или блокировка фоновых writers/readers на весь критический интервал, закрытие Room, staged swap, reopen/validation, settings apply и release gate. Добавить детерминированные конкурентные тесты. Не менять backup protocol без доказанного сценария и migration/recovery plan. |
| R-06 / D-05 | Backup ZIP имеет checksum, но SHA-256 не обеспечивает конфиденциальность; экспортируемая SQLite БД читаема при доступе к архиву. | Подтверждённый gap относительно технической спецификации; README также указывает, что password encryption не реализовано. | Добавить password mode только по требованиям спецификации: authenticated encryption AES-GCM, KDF, уникальная соль/nonce, versioned manifest, проверка пароля до DB swap. Пароль не сохранять. Обеспечить backward compatibility/понятный отказ для старых архивов; не включать Yandex token или device Keystore key. |
| R-07 / D-04 / A-03 | Графики могли удалять null-точки и соединять данные через пропущенные дни. | Подтверждено для Sparkline на прежнем functional HEAD; более поздний Implementation Status уже описывает timeline с gap-preserving поведением. Остальные графики не подтверждены. | Инвентаризировать Dashboard, Analytics, Reports и экспортные datasets. Сохранять календарную координату и разрыв при null/отсутствующей дате; не заменять пропуск нулём и не интерполировать без отдельной явно обозначенной методики. Сверить визуализацию с расчётами и CSV export. |
| R-08 / D-17 / A-04 | Статус автоматизации/уведомлений может сообщать о доставке, хотя код подтвердил только вызов notify(); channel может быть заблокирован/иметь низкую importance. | Частично подтверждено статическим аудитом; фактический показ ОС и OEM/Doze не подтверждены. | Проверить всю цепочку DataStore → scheduler/WorkManager → Worker/service → runtime permission → channel enabled/importance → notify → notification history/UI. Различать disabled, permission denied, channel blocked, scheduled, pending, attempted/posted и фактически подтверждённый ОС показ (если его можно достоверно получить). Проверить reboot, reschedule, Doze и TECNO/OEM; не обещать точное время запуска. |
| R-09 / D-11 / A-05 | Draft order карточек Dashboard мог не совпадать с порядком, показанным в редакторе/на Dashboard; сохранение после перезапуска не было полностью доказано. | Draft-order issue подтверждён на прежнем functional HEAD; persistence/restart требовали проверки. | Единый порядок visible/hidden cards должен использоваться editor, save, Dashboard и reset. Проверить reorder, add/remove, неизвестные IDs, cancel, navigation, Activity recreation и force-stop/relaunch. Сохранение должно быть атомарным и покрыто round-trip UI/domain тестами. |
| R-10 / A-06 | В Astra заявлено 67 явных размеров 9–11sp; число и влияние на доступность не были независимо подтверждены. | NOT VERIFIED; 67 — исходное утверждение, не установленный факт. | Пересчитать occurrences на каждом актуальном HEAD, включая константы/wrappers. Для каждого проверить роль текста и контекст. Не увеличивать все размеры механически: оценить иерархию, fontScale 100/130/200%, узкие экраны, clipping/overlap и touch targets. |
| R-11 / A-07 | Слишком много UI/state/navigation/side effects сосредоточено в одном Kotlin-файле (в частности, исторически крупный `MindsicApp.kt`). | Архитектурный риск; размер и coupling на текущих HEAD ещё требуется измерить. | Составить карту composables, state ownership, route handling, repository calls и side effects. Выделять компоненты по ответственности и тестируемым границам небольшими шагами. Не проводить массовый рефакторинг ради числа строк и не менять domain/data contracts. |
| R-12 / D-06 | `main` ранее не проходил Android AAR metadata/build gate; PR #1 содержал совместимый dependency fix. | Подтверждено для исторического SHA/run #57; актуальность требует live CI проверки. | Проверить live main SHA, dependency catalog, PR #1 и terminal CI. Если проблема сохраняется, согласовать минимальный dependency/AGP/compileSdk путь; не обновлять toolchain или protected branch без отдельного разрешения. |
| R-13 / D-08 | Gear и bell могли вести в общий MoreScreen вместо самостоятельных Settings/Inbox routes. | Подтверждено на прежнем functional HEAD; новая AppShell требует повторной проверки. | Проверить route mapping и фактически открываемые экраны; Settings и Notification Center должны иметь однозначные entry points, Back и state restoration. |
| R-14 / D-09 | Music screen: History-first, локальный поиск и фильтры могли отсутствовать в функциональной реализации. | Подтверждено на прежнем functional HEAD; UI prototype не считать автоматически интегрированным. | Сопоставить функциональный экран с утверждённым UX-планом; переносить нужные UI элементы выборочно, сохраняя актуальные Room/domain contracts и пагинацию. |
| R-15 / D-10 | Повторный tap активной вкладки мог не возвращать список к началу. | Подтверждено на прежнем functional HEAD. | Проверить reselect event end-to-end и scroll state каждого корневого списка; добавить navigation/UI regression test. |
| R-16 / D-12 | Journal/Records мог не иметь единой фильтруемой ленты «Все / Оценки / Метки». | Подтверждено на прежнем functional HEAD; календарный day detail уже объединял несколько источников. | Сначала сверить с исходным UX requirement и текущим UI. Если требование остаётся, построить единый read-only presentation feed, не смешивая ownership/CRUD импортированных оценок и пользовательских markers. |
| R-17 / D-13 | GuardBack/dirty-form confirmation мог быть определён, но не подключён ко всем functional screen call sites. | Подтверждено на прежнем functional HEAD. | Инвентаризировать все формы с несохранёнными изменениями; подключить общий guard только там, где есть реальное dirty state. Тестировать system Back, toolbar Back, route change и discard/save. |
| R-18 / D-14 | Выбор нового CSV мог заменять текущий preview без подтверждения. | Подтверждено на прежнем functional HEAD; новый Astra пункт CSV navigation смежен, но не дублирует эту проблему. | Сохранять текущий preview до подтверждения замены; корректно обрабатывать Cancel, повторный picker, rotation/process recreation и URI permission. |
| R-19 / D-15 / D-21 | CSV и крупные локальные коллекции могли создавать memory/performance pressure: readBytes/full preview, observeAll и отсутствие benchmark. | Риск; OOM/ANR не воспроизведены, нагрузочные измерения отсутствовали. | Измерить реалистичные размеры CSV и БД, heap/time/scroll latency. При подтверждении вводить лимиты/streaming/chunking или Paging; не ухудшать parser correctness и import transactionality. |
| R-20 / D-16 | Backup мог восстанавливать только часть DataStore preferences, оставляя quiet hours/rule interval/другие настройки вне backup contract. | Было выявлено на прежнем HEAD; README позднее описывает sync interval в manifest, поэтому текущий scope нужно сверить с полным SettingsRepository. | Составить матрицу persisted user settings: backup-owned, intentionally device-local, intentionally excluded. Явно версионировать manifest и восстановление; не перезаписывать локальные настройки без согласованной семантики. |
| R-21 / D-18 | Отдельный сценарий редактирования существующего custom rule мог отсутствовать. | Не найден в проверенном UI path прежнего HEAD; текущий редактор требует повторной проверки. | Проверить create/edit/save/cancel/duplicate/delete и сохранение AST/version. Если edit отсутствует и входит в исходное ТЗ — добавить без изменения evaluator semantics. |
| R-22 / D-19 | Для широких экранов 840dp+ мог отсутствовать list/detail two-pane режим. | Не обнаружено на прежнем HEAD; требование сверить с оригинальным UX spec. | Проверить адаптивность на ширинах 600/840dp+, определить обязательность по исходному ТЗ, затем реализовывать отдельными экранами и UI tests. |
| R-23 / D-20 | Pagination order мог не иметь уникального tie-breaker при равных occurred/received timestamps. | LIKELY, не воспроизведено на прежнем HEAD. | Проверить SQL ORDER BY и стабильность offset/cursor pages при одинаковых ключах; при подтверждении добавить стабильный unique tie-breaker и regression test. |
| R-24 / D-22 / A-08 | Документация могла расходиться с кодом, ветками, CI и друг с другом. | Расхождения подтверждались на прежнем snapshot; текущие README/status/state уже содержат более поздние данные, но сами документы также должны быть сверены между собой. | Один источник истины для каждого типа данных: оригинальное ТЗ — требования; TECH SPEC V2 — уточнения; FINAL_AUDIT — findings/plan; IMPLEMENTATION_STATUS — feature evidence; state.json — operational snapshot; BUILD — toolchain/build evidence. Обновлять статусы только с точными SHA, ссылками и terminal CI. |

### 3. Отдельный статус восьми замечаний Astra

| Astra ID | Тема | Статус по доступному свидетельству | Что должно считаться закрытием |
|---|---|---|---|
| A-01 | CSV routing/navigation | Не подтверждено полностью | Пройдена трассировка всех entry points, routes, Back, URI/preview/mapping lifecycle и соответствующие UI/navigation tests. |
| A-02 | Restore confirmation/safety | Подтверждение UI не доказано; crash-recovery механизмы описаны поздними документами | Отдельный Confirm/Cancel до DB mutation плюс destructive-path, corruption, rollback и concurrency tests. |
| A-03 | Missing chart data | Подтверждён исторический дефект Sparkline; более поздний timeline описан как gap-preserving; все графики не инвентаризированы | Все Dashboard/Analytics/Reports/export paths сохраняют пропуски, тесты на null и missing calendar days. |
| A-04 | Notifications/automation truthfulness | Частично проверено; фактическая доставка и OEM-поведение не доказаны | Проверенная цепочка состояния и честные UI статусы; emulator/device evidence для permission/channel/reboot/Doze где возможно. |
| A-05 | Dashboard ordering | Исторический draft-order defect подтверждён; round-trip persistence не доказан | UI отображает один и тот же порядок после save, navigation, recreation и restart. |
| A-06 | 67 × 9–11sp | Не подтверждено | Повторный подсчёт и accessibility review с измеренными font-scale сценариями. |
| A-07 | Большой Kotlin UI файл | Архитектурный риск, не функциональный дефект | Coupling/ownership map и согласованный поэтапный план; рефакторинг принимается только с неизменными поведением и тестами. |
| A-08 | Documentation drift | Исторически подтверждено; новые README/status/state содержат более поздние значения | Согласованные SHA/status/evidence во всех канонических документах без дублирующих operational ledgers. |

### 4. Рекомендуемая последовательность реализации

Порядок ниже — инженерная рекомендация по снижению риска, а не изменение приоритета исходного ТЗ. Перед каждым этапом исполнитель обязан перепроверить live branch HEAD и статус finding.

#### Этап 0 — Revalidation и выбор target branch

1. Зафиксировать live HEAD и CI для `main`, `feature/yandex-music-history`, `feature/full-ui-ux-redesign`.
2. Проверить каждую проблему только на той ветке, где находится соответствующий код; не переносить статус между ветками.
3. Сопоставить findings с исходным ТЗ, `TECHNICAL_SPECIFICATION_V2.md`, `KNOWN_FAILURES.md`, `IMPLEMENTATION_STATUS.md` и последними commits.
4. Для каждого пункта выбрать: `OPEN`, `FIXED + evidence`, `NOT REPRODUCED`, `NOT APPLICABLE`, `BLOCKED`. Отдельно пометить тестовые пробелы.
5. Рабочая ветка реализации по repository policy — `feature/yandex-music-history`. UI prototype остаётся отдельной; допускается только согласованный selective port. Не делать merge/rebase/cherry-pick веток без отдельного решения.

#### P2 — Очистка завершённой UI-ветки после подтверждения интеграции

**Задача:** удалить устаревшую исходную ветку `feature/full-ui-ux-redesign` из GitHub после заключительной проверки, чтобы она больше не воспринималась агентами как самостоятельная активная линия разработки или кандидат на повторное слияние.

**Основание:** на проверке 2026-12-30 GitHub compare `main...feature/full-ui-ux-redesign` показал `ahead_by=0`, `behind_by=196`, а `merge_base_commit` совпал с HEAD исходной UI-ветки `83b7426b8627255dfc392cc9326ce4eb7a367dd6`. Это подтверждает, что история исходной UI-ветки является предком `main`; это не означает, что каждый старый UI-экран из неё остаётся активной реализацией приложения. Текущая активная рабочая ветка и её дальнейшие изменения должны проверяться отдельно. PR #10 закрыт без merge, поэтому его нельзя представлять как способ интеграции; сохранённая история PR остаётся отдельным свидетельством.

**Порядок выполнения и защитные проверки:**
1. Непосредственно перед удалением повторно получить live HEAD `main`, HEAD `feature/full-ui-ux-redesign`, compare result и список всех открытых PR, использующих эту ветку как head или base.
2. Убедиться, что HEAD исходной UI-ветки остаётся предком `main` (или другой явно утверждённой сохраняемой интеграционной цели) и что между ними нет уникальных коммитов, отсутствующих в целевой истории. Не полагаться на старые SHA или этот исторический пункт плана.
3. Проверить, что нужные UI-изменения не были позднее отменены/revert-нуты в целевой ветке. Для ключевых перенесённых компонентов сверить актуальные файлы/поведение, а не только ancestry.
4. Проверить PR #7, #8, #10 и любые новые PR/ссылки на ветку. Не закрывать, не редактировать и не сливать PR в рамках этой задачи. Если открытый PR, автоматизация или другой процесс всё ещё зависит от ветки, сначала определить последствия и запросить отдельное решение.
5. Сохранить в этом документе точный последний SHA исходной UI-ветки, SHA целевой ветки, compare result, дату проверки и подтверждение, что незаменимых коммитов/артефактов не осталось. При необходимости сохранить ссылку на закрытый PR и исторический diff; удаление ref не должно уничтожать единственное свидетельство происхождения.
6. Только после всех проверок удалить исключительно `feature/full-ui-ux-redesign`. Не удалять `beta/artist-mood-exploration`, `feature/yandex-music-history`, другие ветки или теги.
7. После удаления повторно запросить список веток и убедиться, что удалён только указанный ref, а `main`, активная рабочая ветка, PR и CI не изменились.

**Подсказки исполнителю:**
- Удаление Git branch ref не удаляет коммиты, уже достижимые из `main`, и не отменяет состоявшуюся интеграцию; однако оно убирает удобный указатель на исходную линию и может затруднить сравнение. Поэтому сначала зафиксируй точный SHA и provenance.
- Не путай «вся история ветки входит в main» с «весь старый UI-прототип по-прежнему используется приложением». После интеграции часть экранов могла быть адаптирована, заменена или выборочно перенесена.
- Не путай исходную UI-ветку с активной рабочей веткой. Состояние и прогресс `feature/yandex-music-history` оценивай по её собственному HEAD и истории.
- Не делай merge, rebase, cherry-pick, force-push или массовый перенос файлов ради очистки веток.
- Не удаляй ветку, если сравнение неоднозначно, GitHub не вернул полный результат, обнаружены уникальные коммиты, открытые зависимости или неизвестные потребители. В таком случае зафиксируй точный блокер и остановись.

**Критерий завершения:** ветка `feature/full-ui-ux-redesign` удалена после доказательства её полной интеграции/ненужности; точный исходный SHA и результаты проверок сохранены в документации; активная рабочая ветка, `main`, PR и CI не затронуты.

**Граница полномочий:** включение этой задачи в план не является разрешением на удаление ветки. Удаление — отдельная destructive Git operation и требует явного разрешения владельца на момент исполнения, согласно `AGENTS.md`.


#### Этап 1 — Data integrity, destructive operations и security (первые по риску)

1. R-01: утвердить устойчивую модель source identity для CSV и миграционный план.
2. R-04/R-05: завершить безопасный restore UX и доказать отсутствие конкурентного доступа на критическом интервале.
3. R-03: исключить сохранение token в SavedState/Bundle и проверить очистку секрета.
4. R-06: реализовать совместимое password-encrypted backup согласно технической спецификации.
5. R-20: зафиксировать полный backup contract для DataStore preferences.
6. Для каждого изменения: migration/rollback strategy, regression tests, backup compatibility tests; никаких destructive тестов на пользовательской БД.

#### Этап 2 — Корректность пользовательских сценариев и данных

1. R-02/R-18: CSV navigation, URI lifecycle, сохранность preview и подтверждение замены файла.
2. R-07: единая gap policy для всех графиков и экспортируемых наборов.
3. R-08: корректная семантика статусов уведомлений и rescheduling.
4. R-09: dashboard order round-trip.
5. R-13/R-14/R-15/R-16/R-17/R-21: навигация, Music/Journal UX, reselect, dirty forms и редактирование правил — только в объёме подтверждённых исходных требований.
6. R-23: стабильная сортировка pagination при доказанной проблеме.

#### Этап 3 — Accessibility, архитектура и производительность

1. R-10: пересчитать малые text sizes и проверить font scaling; исправлять контекстно.
2. R-11: согласовать component extraction plan по реальным coupling boundaries; выполнять инкрементально.
3. R-19: benchmark CSV и больших БД; вводить streaming/Paging/limits только по измерениям.
4. R-22: проверить wide-screen UX и реализовать two-pane только если оно требуется исходным spec.

#### Этап 4 — Documentation and release gates

1. R-24: синхронизировать документы по единой иерархии authority; удалять/переименовывать документы только после проверки ссылок.
2. R-12: отдельно проверить и закрыть build gate `main`, если он остаётся актуальным; успешный feature CI не доказывает исправность main.
3. На каждом этапе прикреплять точный source SHA, список изменённых файлов, тесты, terminal CI, ограничения emulator/device и migration/backup evidence.
4. Не отмечать задачу завершённой по одному факту наличия класса, composable или unit test: должен быть проверен полный пользовательский сценарий и критерии приёмки.

### 5. Общие критерии приёмки и запреты

- **Не ослаблять** исходное ТЗ, технические MUST требования, проверки целостности данных, backup recovery или privacy boundaries ради упрощения реализации.
- Не превращать ограничения Yandex API (day-only timestamps, отсутствие immutable event ID/pagination guarantee) в фиктивные данные или обещания.
- Не трактовать отсутствующий день как нулевую активность; не соединять график через null; не подменять отсутствующие значения.
- Не считать `notify()` доказательством того, что ОС показала уведомление.
- Не считать выбор ZIP согласием на замену БД.
- Не менять DB schema, import identity, backup format, security boundary или dependency/toolchain без явного плана миграции/совместимости и требуемого разрешения.
- Не объединять три ветки и не переносить целые UI экраны из прототипа без проверки актуальных data/domain contracts.
- Не выполнять большой рефакторинг только ради уменьшения размера Kotlin файла.
- Для каждого исправления нужны: reproduce-before (или доказательство сценария), минимальное изменение, regression test, соответствующий integration/UI test, terminal CI на exact SHA и обновлённый evidence status.
- Device-only проверки (TECNO CAMON 30 / CL6, Android 16, OEM background restrictions, реальные notification display и физический cross-device restore) маркировать отдельно; CI/emulator не заменяют физическую приёмку.

**Итог:** дополнение объединяет замечания Astra и предыдущего аудита в одном существующем документе плана завершения. Оно не меняет продуктовый scope, не переписывает исходное ТЗ и не объявляет исторические findings актуальными без revalidation.


## 2026-12-30 verified follow-up — R-07, R-18 and R-23

- R-18 — CSV preview replacement: both OpenDocument and incoming share-intent CSV selection now pass through one replacement policy. A different source URI prompts before replacement; the current preview is retained until the new CSV parses successfully, including when parsing fails. Four JVM policy tests cover the decision cases. This closes the identified replacement-loss path without changing CSV row identity or storage.
- R-23 — deterministic pagination: the Room history page query now sorts by occurred date descending, receive timestamp descending and unique event ID descending. An Android instrumentation test proves the final tie-breaker when two events have the same date and receive time. No schema change.
- R-07 — chart gaps: the identified Sparkline implementation previously removed nulls and connected the remaining values, visually bridging missing observations. It now draws separate contiguous segments and excludes non-finite values. Three JVM tests cover null gaps, NaN and isolated points. The dashboard timeline and marker overlay already require adjacent indices/dates. This resolves the confirmed Sparkline path; it does not claim an exhaustive audit of every future chart or export.
- CSV syntax: malformed quote sequences are rejected rather than silently parsed; three parser regression tests cover quotes inside unquoted fields, trailing characters after a closing quote and unclosed quotes.
- Exact-SHA verification on application/source SHA 61b37b48ae136aa4945d425c381d24678a953564: Push Run #1057 and PR Run #1058 succeeded. Both passed 175 JVM tests, 17 Android instrumentation tests, API 36 migration and API 28/26 backup/restore. Push published the Debug beta APK.
- No Room schema/migration, CSV source identity, archive identity, backup format, Yandex deduplication, security boundary or dependency changed.
- Still approval-gated: R-05 Room/WorkManager restore maintenance barrier; R-01 stable CSV source-identity migration; R-06 backup encryption/format changes. Do not implement these by inference. Yandex archive field coverage still requires a real anonymized archive fixture.


## 2026-12-30 — Analytics UX and statistical reliability follow-up

**Scope:** improve user-facing interpretation and statistical reliability of correlation/cross-domain analysis, and make day-lag analysis understandable. This is a product/analytics task, not a claim that the current implementation is defective. Revalidate current code and tests before changing anything.

### A-01 — Human-readable correlation insights and evidence display

**User-facing goal:** replace raw-first coefficient rows with concise, neutral interpretations while retaining underlying statistics. Example presentation (only when supported by actual computed data):

- Artist / predictor name.
- Headline such as **«Возможная связь со снижением стресса»**.
- Evidence note such as **«Предварительное наблюдение · 9 разных дней с прослушиванием»**.
- Separate metric rows:
  - Mood — **«Без заметной связи»**, then r = −0.02.
  - Energy — **«Без заметной связи»**, then r = +0.01.
  - Stress — **«Наблюдается обратная связь»**, then r = −0.29.
- If a group comparison is genuinely computed, show its exact basis separately, e.g. mean stress on listening days versus non-listening days. Never infer or fabricate the illustrative values 1.1 and 3.2.
- A persistent limitation note: **«Гипотеза, не доказанный эффект»** / association is not causation.

**Required data and UX rules:**
1. Show the plain-language interpretation first and the coefficient beneath it; do not make users decode r before understanding the result.
2. Do not hide weak or near-zero correlations merely because their magnitude is small. Render a clear neutral result such as «Без заметной связи» when the estimate is valid to display. Keep insufficient-sample and invalid-data safeguards: a weak estimate is not the same as an adequately supported estimate.
3. Distinguish **number of listening events** from **number of distinct calendar days**. Show matched days / eligible days and number of events separately. Never imply that 198 events are 198 independent daily observations.
4. Explain the sample unit for every statistic. If correlation is calculated over daily aggregates, the effective observational unit is the matched day, not the individual event.
5. Show uncertainty and evidence depth. Add confidence intervals where statistical assumptions and method are justified; label the method and confidence level. Avoid confident wording for small samples.
6. Verify p-value calculation and display end-to-end. A p-value is a probability in [0, 1] and cannot be negative. Values such as p = −0.02 or p = −0.28 are invalid and must not be relabelled or cosmetically formatted. Trace the source field, formula, sign/rounding/formatting and UI binding. If no valid inferential p-value is implemented, omit it and state that inference is unavailable.
7. Before adding p-values or confidence intervals, account for data structure: daily time series can be autocorrelated; Pearson/Spearman assumptions, ties, missing days, lag selection and multiple comparisons matter. Do not use a naive independent-observations test without justification. Assess a suitable approach (e.g. a justified block/permutation or bootstrap procedure) and document limitations. Existing Benjamini–Hochberg utility must be checked for correct family definition and actual use before claiming multiplicity control.
8. Keep weak associations visible, but separate effect estimate, uncertainty, sample adequacy and evidence label. Do not turn a threshold into a claim of statistical significance or causality.

**Acceptance evidence:** unit tests for positive/negative/zero/near-zero correlations, p-value bounds and invalid values, confidence-interval edge cases, low and sparse samples, missing days, repeated events within a day, distinct-day/event counters, lagged comparisons and multiple-testing correction; UI tests or equivalent evidence for interpretation labels and sample disclosure; exact-SHA CI. No numerical output is to be presented as inferentially valid until its calculation is verified.

### A-02 — Make cross-domain day-lag analysis understandable

**User-facing goal:** explain in ordinary language what is compared, how days are aligned, and what a lag result means.

The screen should make clear:
- which two domains/metrics are compared (for example, music activity and stress);
- what one observation represents (calendar-day aggregate);
- what lag 0, 1, 2, 3 means;
- the direction convention (positive lag means music precedes the measured mood/stress day, if that remains the implementation's verified convention);
- how many matched days and source days contribute at each lag;
- what missing/undated days do (they are not silently treated as zero);
- that day-level data cannot establish within-day event order or sub-day delay;
- that an observed association is not proof that one domain caused the other.

Replace unexplained technical labels with a short explanatory sentence, a simple timeline/example and a clearly labelled result. Preserve access to technical details (lag, r, sample size, coverage and method) in secondary text/details rather than removing them.

**Acceptance evidence:** tests for lag direction and day alignment (including boundary/missing/undated cases); UI review showing that a user can correctly explain the two compared domains, lag direction and sample basis; exact-SHA CI. Do not claim a precise delay in hours/minutes when source data has day-only precision.


### Required readable screen composition (merged UX specification)

The dedicated existing `Page.LINKS` destination is the primary user-facing surface. Keep its navigation route and data flow; do not create a second analytics destination. Its visible title MUST be **«Музыка и состояние»**. Do not title it «Влияние музыки»: the calculations establish associations, not causal effects.

1. **Opening summary.** Start with one short, neutral sentence describing what the current data can and cannot show, followed by the observation period and a compact sample summary. Do not generate a universal conclusion if the data do not support one. Distinguish event count, distinct dates with at least one artist record, and dates with valid mood/energy/stress observations.
2. **Artist cards.** Render one readable card per existing `ArtistMoodInsight`, in the existing engine order. Each card shows artist name, imported event count, distinct active days and matched mood-observation days. For each of Mood, Energy and Stress, put the plain-language comparison first, then the mean on days with an artist record, the mean on days without an artist record, signed difference (with the metric's original unit), and the two group day counts. Use the exact existing per-metric sample counts; do not substitute the card-level union count.
3. **Comparison overview.** A compact artist-by-metric matrix MAY summarize the already-computed signed differences and evidence labels to make scanning easier. It MUST NOT calculate or imply pairwise statistical differences between artists, rank artists by beneficial effect, or conceal missing/insufficient metrics. A matrix is a navigation/reading aid, not a new statistical model.
4. **Technical details.** Put Pearson r, Spearman rho, exact matched-day n, and evidence level in a secondary expandable/details area. Explain that Pearson/Spearman here describe the association between the binary day-level artist-record indicator and the daily metric. Show p-values or confidence intervals only after the model, assumptions, temporal dependence, calculation and tests have been verified. The current `StatisticalAnalysis` utility returns coefficients and evidence level, not p-values or confidence intervals; the UI MUST NOT invent or derive them from r.
5. **Keep different analyses separate.** The existing overall music-activity analysis uses daily event count as its predictor; the artist analysis uses whether at least one record for that artist exists on a date. These are different predictors and MUST have separate headings, sample descriptions and interpretations. Never mix their coefficients or denominators.
6. **No false scale.** Do not hardcode a 0–8 or any other assumed mood/energy/stress scale. Display raw means and signed differences in their original units. A normalized bar/progress visualization is allowed only when authoritative min/max endpoints for that specific metric are known and available; observed sample min/max are not scale endpoints. If metric scales differ, use separate scales. If scale endpoints are unavailable, prefer a clean numeric comparison and a signed delta over a misleading bar.
7. **Evidence and sample policy.** Apply §4 of this specification to each metric's matched-day n: n < 8 — suppress numeric correlation coefficients and show an insufficient-evidence explanation; n = 8–19 — preliminary observation; n ≥ 20 — preliminary statistical analysis with method and limitations; n ≥ 30 — assess stability. Descriptive group means MAY remain visible below n=8 only when both group means and their separate day counts are valid, clearly labelled as descriptive, and accompanied by an insufficient-evidence warning. Never describe n<8 coefficients as ordinary correlation results. A missing metric, a zero value, no variation, and insufficient sample are distinct states.
8. **Date and source limitations.** Count unique calendar dates separately from imported events. Multiple events on one date do not create multiple independent daily observations. A missing artist record is not proof that the user did not listen to that artist; label the comparison group «дни без записи исполнителя», not «дни без музыки». Missing/undated days are not silently converted to zero. Show the actual eligible/matched day counts and disclose that imported history may be incomplete.
9. **Interpretation language.** Use neutral phrases such as «значение выше/ниже в дни с записью исполнителя», «без заметного линейного направления», «недостаточно данных». Never say that an artist improves mood, reduces stress, causes an effect, or is best for the user. A positive/negative coefficient is a direction, not a value judgement.
10. **States and accessibility.** Provide distinct loading, empty-history, no-matched-days, insufficient-sample, partial-metric, and recoverable-error states. All user-facing strings MUST be Russian. Keep readable text contrast in both light and dark themes; do not encode meaning by color alone.

### Existing application palette — use exact theme tokens, do not invent a second palette

The current source of truth is `app/src/main/java/com/mindsictrakcer/app/ui/theme/Theme.kt`. The screen MUST use `MaterialTheme.colorScheme` and `LocalTones` from that file. The following HEX values document the existing tokens; they are not permission to hardcode new screen-specific colors or change the global theme.

**Light theme**
- Primary / deep teal: `#19383D`; on-primary: `#FFFFFF`.
- Primary container: `#E1EFE9`; on-primary-container / secondary: `#245F55`.
- Tertiary / information blue: `#366095`; tertiary container: `#E4EFFB`; on-tertiary-container: `#284D7D`.
- Background: `#F4F7F4`; surface: `#FFFFFF`; on-background / on-surface: `#172F35`.
- Surface variant: `#EBF1ED`; on-surface-variant: `#4F6566`; outline: `#758883`; outline variant: `#DDE6E1`.
- Error: `#AA343B`; warning tone (`LocalTones.warning`): `#845015`; positive tone (`LocalTones.positive`): `#286745`; rose accent (`LocalTones.rose`): `#95516B`.

**Dark theme**
- Primary: `#A7E2D1`; on-primary: `#103730`; primary container: `#263D39`; on-primary-container: `#B4E8D8`.
- Secondary: `#96DACA`; tertiary: `#A5C9FF`; tertiary container: `#223B54`; on-tertiary-container: `#C3DEFF`.
- Background: `#101B1C`; surface: `#1B2B2B`; on-background / on-surface: `#EAF4F0`.
- Surface variant: `#253838`; on-surface-variant: `#A8BFBB`; outline: `#829B95`; outline variant: `#334744`.
- Error: `#FFB4B2`; warning tone (`LocalTones.warning`): `#FFCC83`; positive tone (`LocalTones.positive`): `#90DBAD`; rose accent (`LocalTones.rose`): `#F4AFC7`.

**Color-use rules**
- Use primary/deep teal for the screen's main hierarchy and primary actions; primary-container for a restrained summary surface; tertiary for informational accents and neutral data visualization.
- Use warning for low-sample/uncertain states, error only for actual errors, and positive only for operational success/valid state. Do not use green/red to label a correlation as good or bad: direction is not benefit.
- Never rely on color alone; pair every state with text/icon/label. Use the theme's corresponding `on*` color for text on a colored container.
- Do not introduce gradients, per-artist arbitrary colors, or a new palette. Preserve legibility in both theme modes.

**Layout and typography**
- Reuse existing Material 3 typography from `Theme.kt`; use clear screen title, section headings, body text and secondary evidence text rather than custom font styles.
- Use the existing shape scale: 12 dp small, 20 dp medium, 24 dp large and 28 dp extra-large. Prefer medium/large rounded surfaces for artist cards.
- Use a consistent 8 dp spacing rhythm (8/12/16/20/24 dp). Keep summary compact, metric rows aligned, and technical statistics visually secondary.
- Avoid dense raw coefficient rows as the first thing the user sees. The default reading order is interpretation → group values and day counts → evidence label → expandable technical details.

**Implementation priority and sequence**
- This combined A-01/A-02 work package is **P1 and the next product implementation task**. Begin it immediately after confirming the active branch/working tree; do not defer it for the unrelated Yandex archive-fixture blocker.
- First resolve the verified §4 display-policy mismatch: `StatisticalAnalysis.assess` can calculate coefficients from n=2, and the current `MusicScreen` renders non-null coefficients even for n<8 while showing a warning. The user-facing policy in §4 says not to show numerical correlation claims below n=8. Bring rendering into compliance without weakening the calculation utility unless source-level review justifies a domain change.
- Implement A-01's readable artist analysis first, then A-02's lag explanation within the same existing Analytics destinations. Preserve existing Room entities, DAO contracts, source precision, navigation and storage architecture. No schema/migration, import identity or backup changes are in scope.

### Implementation guidance for the agent

1. Start read-only: inspect current Analytics UI, CrossDomainInsightsEngine, ArtistMoodAnalysisEngine, statistical utilities, callers, tests and current IMPLEMENTATION_STATUS.md. Identify exact calculation and rendering paths before proposing code changes.
2. Produce a short evidence-based implementation design first: current behaviour, concrete gaps, affected files, data contract, statistical method, edge cases, tests and migration impact (if any).
3. Do not invent statistical semantics from UI labels. Trace each displayed value to its source and formula. In particular, investigate the reported negative p-values as a defect candidate; do not assume the backend actually computes p-values until verified.
4. Preserve existing raw data and daily aggregation semantics. Do not reinterpret missing days as zero, and do not count events as independent days.
5. Avoid adding statistical inference merely to make the UI look more scientific. If sample/assumptions do not support inference, show descriptive association with explicit limitations.
6. Keep the first implementation focused: readable interpretation + event/day sample disclosure + understandable lag explanation. Add inferential statistics only with a justified method and tests.
7. Do not weaken existing sample guards or hide low/near-zero correlations. Do not use causal language.
8. After a separately authorized implementation, require regression tests, UI verification, exact-SHA CI and updated evidence in IMPLEMENTATION_STATUS.md. This plan entry itself is not an implementation authorization.

**Priority: P1 — next product implementation task.** Source-level audit has confirmed a §4 display-policy mismatch: the current `StatisticalAnalysis.assess` returns coefficients from n=2, and `MusicScreen` renders any non-null coefficient, including n=2–7, while adding an insufficient-sample warning. §4 explicitly says numerical correlation claims are not to be shown for n<8. Resolve this first, then deliver the combined readable A-01/A-02 UX described above. This task is independent of the unrelated Yandex archive-fixture blocker. The priority reflects a verified user-facing policy mismatch plus the user's request to make the analytics readable; it is not a claim that the app is globally release-blocked. No code has been changed by this documentation update.


## Music fingerprint and diversity follow-up — 2026-12-31

### Implemented

- MusicFingerprintEngine derives a descriptive music profile from existing dated ListeningEventEntity rows and is integrated into the existing Music destination.
- Genre counts are grouped case-insensitively after trimming. The denominator is every valid dated event in the selected period, including rows whose genre is null/blank. Unknown genre is shown separately, with separate track and artist lists for events lacking genre metadata; no genre is guessed from track or artist metadata.
- The UI displays the eight most frequent known genres and aggregates any remaining known genres into a visible remainder.
- Diversity includes unique track identity, unique artists, active dates, repeated event rows beyond each track's first occurrence, top-five artist-credit share, and normalized Shannon evenness. Artist credits use the current comma-separated artist representation already used by MusicEraEngine.
- For 7/30/90-day filters, the preceding comparison window is the immediately previous, equal-length calendar range. All-time mode has no previous window. Comparisons are descriptive and include both periods' event and active-day counts.
- The implementation uses existing Room flows and Material 3 theme tokens. No persistence schema, import/dedup identity, backup contract, route, dependency or CI workflow was changed.

### Focused tests and limits

- Added eight JVM tests covering genre denominator/unknown handling, case-insensitive grouping, repeated track identity, multiple artist credits, blank track fallback, undated rows, missing comparison data and all-time behavior.
- Isolated MusicFingerprintEngine.kt passed a local Kotlin/JVM compiler check with a minimal data-entity stub. This does not prove Android/Compose compilation or JUnit execution.
- Exact-SHA Android CI is not yet available for this branch: PR #18 targets feature/yandex-music-history, but .github/workflows/android.yml runs pull-request CI only for main and fix/androidx-api36-aar-metadata. The workflow supports manual dispatch, but the connected GitHub toolset exposes no dispatch action and no authenticated GitHub browser session is available. Changing workflow triggers requires explicit approval. No APK or populated-screen emulator review is claimed.
- PR #18: https://github.com/CyberPososaka1988/MindsicTrakcer/pull/18 (open, unmerged). Application source SHA: d41d0f92e4b71671008b6a27106cf152a0d8cf8c. Main HEAD remains e296d10ce615dfbea46bfe2c445cc72b3f00cf5f.


## New P0 — encrypted Yandex credential backup (2026-12-31)

The original technical specification was amended to replace the former default-exclusion rule. A normal full backup must now include the Yandex Music API/OAuth credential (and refresh token if the app uses one) in an authenticated encrypted payload. Portable encryption must be password-based, using a versioned KDF with random salt and AES-256-GCM with a unique nonce; an Android Keystore key bound to one device cannot be the only encryption key. The backup password is never persisted. Restore authenticates the encrypted credential before database swap, then stores the recovered credential in the local Keystore-backed vault. A secret-free archive is allowed only by explicit user choice and warning; old archives without credentials remain compatible.

**Status:** specification/priority update only; implementation is outstanding. Current backup v1 remains unencrypted and excludes Yandex credentials. Do not claim this P0 is implemented. Required validation includes wrong-password and tamper rejection, no plaintext secret in archive/manifest/log/temp files, rollback safety, legacy archive compatibility, and transfer to a separate Android device.
