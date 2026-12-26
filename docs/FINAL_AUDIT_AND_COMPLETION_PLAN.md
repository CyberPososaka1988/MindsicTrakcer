# Полный аудит и единый план завершения Mindsic Trakcer

Дата аудита и бета-укрепления: 2026-12-26. Проверяемая ветка: `feature/yandex-music-history`. Основа PR #2: `fix/androidx-api36-aar-metadata`. PR #1 не изменялся.

## Источники и метод

Проверены дерево репозитория, история последних коммитов, PR #1 и #2, исходники Room/DAO, CSV importer/repository, Yandex adapter/repository, TokenVault, backup manager, Compose entry point/screens/theme, manifest, Gradle configuration, workflow и имеющиеся unit tests. Исходный документ «MINDSIC TRAKCER. Полное техническое задание…» прочитан из предоставленного пользователем файла (29 функциональных разделов 1–29, плюс вводный раздел 0, 30 сценариев и критерии готовности).

Статусы оценивают не наличие имени класса, а проверяемую реализацию. «Выполнено» используется только для узких функций, чьё поведение подтверждено кодом и имеющимися тестами. Полная готовность приложения не подтверждена.

## Сводный вывод

Репозиторий — ранний Android MVP / инкремент музыкальной интеграции, а не завершённый продукт по исходному ТЗ. Реально реализованы локальная база Room v2, импорт трёх эмоциональных метрик из CSV с предварительным просмотром и дедупликацией, AES-GCM vault для токена, read-only адаптер Яндекс Музыки, ручная синхронизация, экран музыкальной статистики/истории, описательные эмоциональные метрики, базовый ZIP backup/restore и пользовательские маркеры с базовым CRUD в Records UI. Большинство сущностей расширенного продукта существуют только как Room Entity и не имеют полного DAO/use case/UI исполнения. Добавлены unique periodic WorkManager worker для Yandex sync с connected-network constraint, exponential retry, 24-hour default и DataStore-backed HH:MM:SS interval setting (max 336h); WorkManager clamps intervals below 15 minutes. Other DataStore settings are not implemented. Уведомления, календарь, отчёты, эксперименты, правила, инсайты и музыкальные эпохи не реализованы как работающие функции.

### Противоречия документации разрешены

- README ранее ошибочно заявлял, что Yandex API не подключён и синхронизация выключена. Это устаревшее описание: код содержит рабочий HTTP adapter, проверку `/account/status`, запрос `/music-history?fullModelsCount=200`, TokenVault, UI и Room import. Пользователь также подтвердил реальную проверку токена и синхронизацию на своём аккаунте. Поэтому ручная интеграция считается реализованной на уровне подтверждённого пользователем сценария, но автоматизация, полнота истории, устойчивость API и независимый повторный live-тест не подтверждены этим аудитом.
- README и IMPLEMENTATION_STATUS ранее называли часть функциональности реализованной шире фактического объёма. Ни Room Entity для insights/rules/experiments/notifications, ни наличие зависимостей WorkManager/DataStore не означают, что эти функции работают.
- Backup manager действительно создаёт ZIP с manifest, SHA-256 и SQLite integrity checks, использует временный файл и откат при неудачном открытии БД. Однако это не полная реализация требований: нет парольного шифрования, нет отдельного тестового набора восстановления, нет доказательства переноса на другое устройство и совместимости произвольных будущих версий.
- CSV importer реально поддерживает UTF-8/UTF-16 BOM/Windows-1251 fallback, несколько разделителей, кавычки/переносы строк, предварительный просмотр и импорт только mood/energy/stress. Ручного сопоставления произвольных колонок нет; шкалы не известны и не нормализуются.
- CI workflow runs AAR audit, unit tests and Debug APK. On code SHA d3e2048a2de1ff28d3d2d99bafee9434c113063a, push Run #228 and PR Run #229 both completed successfully, including artifact upload. This confirms a Debug CI build, not a signed Release APK or physical-device validation.
- В репозитории нет Gradle wrapper JAR/scripts. Для сборки требуется локальный Gradle/Android SDK либо успешный CI environment.

## Таблица соответствия первоначальному ТЗ

| Пункт ТЗ | Компоненты / файлы | Статус | Фактически работает | Недостающее / дефект | Исправление и критерий готовности |
|---|---|---|---|---|---|
| 1. Исходные условия, local-first, перенос | Room, backup manager, manifest | Частично выполнено | Локальная SQLite, экспорт/восстановление DB | Перенос и полная проверка не доказаны; backup не содержит данные, хранимые вне DB, если они появятся | Версионированный backup всего пользовательского состояния; успешный round-trip и перенос на чистую установку |
| 2. Дизайн-система | Theme.kt, MindsicApp.kt, MusicScreen.kt | Частично выполнено | Палитра и system light/dark theme | Нет ручного выбора/сохранения темы; нет шрифтов/полной визуальной системы; не проверена адаптивность на устройстве | Полный UI review на целевом размере, доступность, темы system/light/dark, screenshot/UI tests |
| 3. Технологический стек | Gradle, Compose, Room, WorkManager/DataStore dependencies | Частично выполнено | Kotlin, Compose, Material3, Room, Coroutines; зависимости WorkManager/DataStore | WorkManager worker/scheduler подключены для периодического Yandex sync, DataStore HH:MM:SS interval UI реализован; прочие settings не завершены; нет wrapper | Настройки DataStore, worker, wrapper и воспроизводимая сборка |
| 4. Источники данных | Yandex adapter, CSV importer | Частично выполнено | Независимые ручные пути импорта | Нет fallback archive import Yandex; нет полной диагностики источников | Отдельные адаптеры/контракты, обработка ошибок и независимые тесты |
| 4.1. Яндекс Музыка | YandexMusicDataSource.kt, YandexSyncRepository.kt, TokenVault.kt | Частично выполнено | Проверка токена, получение day-based history, Keystore, ручной Room import, журнал sync | API unofficial; fullModelsCount=200; hasMore=false; нет pagination/cursor/reconciliation; exact time/duration недоступны; ключ occurrence зависит от порядка элементов; повторный live test не выполнен в этой сессии | Contract fixtures, устойчивый event identity, retry/backoff, token-expired recovery, bounded overlapping sync; не объявлять историю полной |
| 4.2. Mind Tracker CSV | MindTrackerCsvImporter.kt, MoodImportRepository.kt, MainActivity.kt | Частично выполнено | Share/OpenDocument, preview, сохраняются только 3 метрики, null values, batch audit, duplicate insert-ignore | Нет ручного mapping; нет нормализации по подтверждённым шкалам; формат реального экспорта покрыт одним предоставленным образцом, не всеми версиями | Mapping UI, scale metadata, preview mapping, import diff с inserted/updated/skipped; тесты реальных fixtures |
| 5. Хранение данных | Entities.kt, Daos.kt, MindsicDatabase.kt | Частично выполнено | Room v2, индексы, миграция 1→2, transactional imports | Большинство сущностей не имеют полноценных DAO; schema export/migration tests не подтверждены; история эмоций грузится целиком | DAO paging, migration tests, destructive migration prohibition, backup restore tests |
| 6. Архитектура | data/domain/ui packages | Частично выполнено | Разделение data/domain/ui | UI напрямую управляет DB/repositories, нет полноценных ViewModel/use-case для потоков; некоторые большие Compose функции | Инкрементально вынести use cases/ViewModels без переписывания работающего data layer |
| 7. Dashboard | MindsicApp.kt HomeScreen | Частично выполнено | Базовый обзор эмоций, count music, connection state | Нет объединённого интерактивного графика, динамического приветствия, preview insight, short reports | Реальные daily series, period selection, no-data gaps, navigation details |
| 8. Музыкальная аналитика | MusicScreen.kt, ListeningEventDao | Частично выполнено | Counts, unique track/artist, top artists/tracks, daily activity, paged history | Нет total listening time (duration is track length, not played duration); albums/genres top, fingerprint, diversity and period filters absent; query full dataset tops unfiltered | SQL-backed period queries, genre only if supplied, explicit unknown counts, filters, comparisons |
| 9. Эмоциональная аналитика | DescriptiveAnalytics.kt, AnalyticsScreen | Частично выполнено | Mean/median/min/max/latest, latest 7 vs previous 7 records | No calendar period controls, normalization, missingness display, time trend chart; comparisons by row count not fixed time period | Time-window-aware summaries, normalized only when scale metadata known |
| 10. Correlations | StatisticalAnalysis.kt, MusicCorrelation.kt, MindsicApp.kt | Частично выполнено | Analytics screen now displays same-day Pearson/Spearman between imported event counts and mean mood/energy/stress; coefficients suppressed for n<8; evidence labels reflect n bands | No p-value/time-series inference or confounder adjustment; day-only data cannot establish within-day order | Keep descriptive limits visible; add inference only when data granularity and tests support it |
| 11. Insights Engine | InsightEntity only | Не выполнено | Table model only | No detector, persistence workflow, status transitions, UI or scheduler | Deterministic detectors with personal baseline, sample guards, persisted provenance and tests |
| 12. Music Eras | Listening data only | Не выполнено | No feature | No segmentation or timeline | Rule-based period segmentation with change thresholds, sample adequacy and manual review |
| 13. Markers | MarkerEntity, MarkerDao, MarkerInputValidator, MindsicApp.kt RecordsScreen | Частично выполнено | Records UI supports create/edit/delete of user-managed markers; local date/time and title validation have unit tests; CSV-imported observations remain separate | No marker timeline integration or period comparison/insight overlays | Complete timeline/day drilldown integration and period comparison without changing imported observation semantics |
| 14. Experiments | ExperimentEntity | Не выполнено | Entity only | No configuration parser, execution engine, lifecycle or result report | Validated experiment configuration and reproducible analysis |
| 15. Custom correlations/rules | CustomRuleEntity + RuleEvaluator | Не выполнено | Entity only | Typed deterministic AND/OR/NOT evaluator with numeric/percent-change/personal-baseline predicates and unit tests; no editor, serialization, persistence or execution scheduler | Rule editor, serialization/persistence, scheduling, integration with real DB metrics and deterministic tests |
| 16. Notifications | Notification entities only, permission in manifest | Не выполнено | Entity models and POST_NOTIFICATIONS permission | No channel creation/delivery scheduler, quiet hours, rate limiting, dedupe or notification center; pure variable renderer now exists | Local notifications pipeline and 25-item inbox with end-to-end tests; renderer has unit tests |
| 17. Reports | SavedReportEntity, PeriodReportEngine | Частично выполнено | Pure date-bounded report aggregates event counts, unique tracks/artists, top lists and daily mood/energy/stress with missing-day gaps; unit tests | No report UI, persistence, export, saved snapshots or period presets | Add Room report DAO, period presets, immutable report snapshots and SAF export tests |
| 18. Calendar | Date fields in entities | Не выполнено | Dates can be queried | No calendar screen/day drilldown | Month grid from actual DB aggregates, marker/insight overlays |
| 19. Custom dashboards | No matching implementation | Не выполнено | — | No widget configuration or ordering | Persisted dashboard config and working editor |
| 20. Settings | MoreScreen, SettingsRepository, TokenVault | Частично выполнено | CSV, Yandex token, backup actions and DataStore-backed sync interval controls | Manual theme and other preferences absent | Continue settings only as needed by beta features |
| 21. Device transfer | DatabaseBackupManager.kt, MindsicDatabase.kt, SettingsRepository.kt | Частично выполнено | ZIP database v1, manifest, SHA-256 and SQLite integrity; `VACUUM INTO` snapshot on API 29+; API 26–28 DB+WAL snapshot under Room transaction with held read cursor and verified checkpoint; same 512 MiB DB limit on Export and Restore; `.previous` retained until Room validates recovered copy; old manifests preserve current sync interval; token excluded | No password encryption, cross-device round-trip, API 26–28 runtime or restore crash-injection matrix | Add focused Room/restore instrumentation and cross-device compatibility tests; decide optional archive encryption only if beta use warrants it |
| 22. Performance/stability | DAO page, Room indexes, Coroutines | Частично выполнено | Music history page limit 50; indexes; IO dispatcher for sync/import | Mood entries and top aggregates are not paged; no benchmark/load/worker retry tests; sync API response limited | Paging for all large lists, DB query plans, synthetic large-db benchmark |
| 23. Privacy/security | TokenVault, manifest, backup | Частично выполнено | AES-GCM Android Keystore token; no INTERNET logging; allowBackup=false; no AI/ads SDK in dependencies inspected | Token decrypt key invalidation path not handled explicitly; backup unencrypted; security review not completed | Vault corruption recovery, encrypted backup, manifest/data extraction audit |
| 24. Excluded functionality | Gradle/manifest | Выполнено | No AI/ads/cloud/player integrations identified in inspected source/dependencies | Keep exclusion checks in release audit | Dependency and manifest review on every release |
| 24a. Error diagnostics | MindsicApp.kt | Частично выполнено | More screen share action prepares a user-reviewed text report with optional user description, app/device/Android version, counts and latest sync state; excludes token, track details and emotional values | No automatic crash-log capture or remote endpoint; share action needs physical-device check | Verify share sheet on target device and keep user-controlled sending |
| 25. Navigation | MindsicApp.kt navItems | Частично выполнено | Home, Music, Records, Analytics, More | Missing Correlations, Reports, Calendar, Insights, Notification Center, Eras, Markers, Experiments, Rules | Add destinations only alongside functional implementations |
| 26. Development process | Repository/docs/CI | Частично выполнено | Source structure, README, CI workflow | Technical discovery docs stale; no unified requirement traceability; CI result not proven | This audit + clarified spec + requirement-linked tests |
| 27. Test scenarios | app/src/test | Частично выполнено | CSV parser and correction-collision tests; offsetless DST wall-clock test; structural Room migration SQL preservation test; bounded backup snapshot size tests; marker input validator tests; analytics/Pearson and rule/report unit tests | No Room migration/restore instrumentation, API 26–28 runtime, Yandex API fixtures, worker, notification delivery, full UI/device tests | Complete the existing test matrix; automate data-integrity scenarios that do not require a physical device |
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
3. **Yandex event identity не гарантирует стабильную идентичность между изменившимися ответами.** occurrence index для повторяющихся треков вычисляется по порядку элементов одного дня. Если API изменит порядок или ограничит набор full models, ключи могут измениться/сдвинуться. Необходимо fixture-driven исследование фактического ответа; без timestamp или event ID нельзя гарантированно отличить отдельные реальные повторы от повторной выдачи API.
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
| P0 | A — целостность данных | Room migration tests; paging; корректные ключи; транзакции; импортные отчёты; backup tests | История не теряется; повторный импорт детерминирован; restore rollback покрыт тестами |
| P0 | B — источники/синхронизация | Yandex fixtures; API error states; bounded retries; worker + DataStore HH:MM:SS interval (implemented, default 24h); no false completeness | Ручной и фоновый sync безопасны, токен не логируется, ограничения API видны |
| P0 | C — основные экраны | Dashboard combined timeline; period filters; Music filters/tops; Reports; calendar | Каждый экран читает реальные DB данные, empty/error/loading states работают |
| P1 | D — статистика | Pearson/Spearman; n policy; lag semantics; multiple testing; baseline; anomaly/insight engine; music eras | Нет количественных выводов при n<8; provenance/limitations сохраняются |
| P1 | E — пользовательские функции | Marker timeline/period integration; typed rule AST AND/OR/NOT editor/persistence; experiments; saved studies; dashboard config | Configurations execute against real data and have tests |
| P1 | F — уведомления/отчёты | Template variables/fallback; local notification worker; quiet hours; rate limit; dedupe; 25 inbox; saved/exported reports | Отправка и история воспроизводимы; лимит 3/day; отсутствующие переменные не показываются |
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
