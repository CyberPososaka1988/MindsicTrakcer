# Полный аудит и единый план завершения Mindsic Trakcer

Дата аудита и бета-укрепления: 2026-12-26. Проверяемая ветка: `feature/yandex-music-history`. Основа PR #2: `fix/androidx-api36-aar-metadata`. PR #1 не изменялся.

## Источники и метод

Проверены дерево репозитория, история последних коммитов, PR #1 и #2, исходники Room/DAO, CSV importer/repository, Yandex adapter/repository, TokenVault, backup manager, Compose entry point/screens/theme, manifest, Gradle configuration, workflow и имеющиеся unit tests. Исходный документ «MINDSIC TRAKCER. Полное техническое задание…» прочитан из предоставленного пользователем файла (29 функциональных разделов 1–29, плюс вводный раздел 0, 30 сценариев и критерии готовности).

Статусы оценивают не наличие имени класса, а проверяемую реализацию. «Выполнено» используется только для узких функций, чьё поведение подтверждено кодом и имеющимися тестами. Полная готовность приложения не подтверждена.

## Сводный вывод

Репозиторий остаётся неполным Android MVP относительно исходного ТЗ, но в нём уже работают локальная база Room v2, CSV preview/import, AES-GCM token vault, ручная Yandex Music history sync, музыкальная статистика/история, описательная аналитика, ZIP backup/restore, пользовательские маркеры, аналитическая Personal Baseline, отчёты с CSV export и календарный просмотр датированных записей. Reports UI поддерживает выбор периода и 7/30-дневные пресеты; календарь встроен в Records и показывает по дню импортированные оценки, маркеры и музыкальные события с известной датой. Большинство оставшихся расширенных сущностей всё ещё не имеют полного DAO/use case/UI исполнения. Уведомления, Insights Engine, Music Eras, эксперименты, редактор/исполнитель правил и настраиваемый Dashboard не завершены.

### Противоречия документации разрешены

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

Проверяемая функциональная ветка: feature/yandex-music-history. Исходный код после выборочной UI-интеграции: ab627dcad711c1417393cdc251f3e2a96d41768f. Этот SHA является кандидатом на проверку; PR CI Run #688 (52247907672) на момент фиксации документации ещё выполнялся. Успешное завершение этого запуска не предполагается и не заявляется.

### Принятое решение по UI-ветке

Сравнение текущей функциональной ветки с feature/full-ui-ux-redesign показывает, что UI-ветка содержит 3 уникальных коммита, но отстаёт на 46 коммитов. Её полный merge/rebase поверх функциональной ветки небезопасен: MindsicApp.kt и MusicScreen.kt были переработаны под более ранние контракты и отличаются от текущих реализаций, в которых уже присутствуют более поздние аналитические, календарные, backup/restore и Yandex-функции.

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
| D-06 | Backup/restore | Ранее внесённые recovery-механизмы и проверки не переоткрывались как дефекты: durable restore marker, recovery на старте, .previous до подтверждения, repeatable settings apply и API 26/28/36 instrumentation остаются в текущей ветке. | Ранее исправлено; повторное CI подтверждение ожидается |
| D-07 | UI integration | Выборочная интеграция навигации и темы выполнена. Полный перенос устаревших UI-экранов не выполнен, чтобы не откатить текущие функции. | Частично выполнено |

### Почему CSV-идентификатор не менялся

Полноценное устранение D-01 требует стабильного идентификатора исходного файла, сохраняемого между повторными импортами и изменениями содержимого. Текущая модель хранит только отображаемое имя файла и batch ID; batch ID меняется при каждом импорте. Надёжное решение, вероятно, потребует расширить persistence-контракт и миграцию Room. В рамках этого прохода схема БД и семантика коррекции не менялись: нельзя безопасно подменять отсутствие устойчивой идентичности эвристикой, которая сама способна создать ложные совпадения. До отдельного решения по модели идентичности этот риск остаётся открытым.

### CI и границы проверки

На SHA ab627dcad711c1417393cdc251f3e2a96d41768f PR Run #688 (52247907672) уже завершил успешно AAR metadata audit, AndroidX/Compose dependency audit и JVM unit tests. На момент записи продолжался шаг Android 36 Room migration instrumentation; API 28/26 backup/restore и Debug APK assembly ещё не завершились. Не заявлять этот запуск как успешный до получения terminal conclusion. Физическая установка на TECNO CAMON 30 / TECNO CL6 и проверка на Android 16 в этой сессии не выполнялись.

### Репозиторий и PR

- main и PR #1 не изменялись.
- PR #2 остаётся Open + Draft; base: fix/androidx-api36-aar-metadata. Он не сливался.
- feature/full-ui-ux-redesign оставлена без изменений.
- Изменения внесены только в feature/yandex-music-history; force push и destructive Git operations не выполнялись.
## Addendum — final UI resource port and CI rerun, 2026-12-28

After the first selective UI port, the compatible visual resources were also brought into feature/yandex-music-history: adaptive launcher icon (record_mark.xml + mipmap-anydpi-v26/launcher.xml), day/night MindsicWindow styles, manifest icon/theme binding and adjustResize soft-input behavior. These files were taken from the UI branch without replacing the current data/business screens.

The functional branch now stands at source candidate SHA 06dcae0d88ab443a1fc34d758a437cc894f9b62f. The UI branch feature/full-ui-ux-redesign is 52 commits behind and 3 commits ahead. Its remaining standalone screens and UI-review scripts are still not merged; the decision remains to adapt them incrementally rather than replace current feature screens.

PR Run #688 (52247907672) on earlier candidate ab627dc was cancelled after PR head advanced: unit tests, API 36 migration and API 28 backup/restore had passed; API 26 was cancelled and APK assembly was skipped. This was a cancellation, not a test failure. A new full PR Run #697 (52249146788) is running on 06dcae0. At the time of this addendum, AAR metadata and AndroidX/Compose dependency audits had passed, JVM unit tests had passed, and Android 36 migration instrumentation was in progress. Do not report final success or an APK artifact until Run #697 is terminal.