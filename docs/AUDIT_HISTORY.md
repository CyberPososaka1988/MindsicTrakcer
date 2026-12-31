# История технических аудитов Mindsic Tracker

Этот реестр задаёт правила проверки и сохранения аудитов проекта. Аудит — это снимок конкретного состояния репозитория, привязанный к полному commit SHA. Он не заменяет исходное техническое задание и не меняет долгосрочную цель продукта.

## Реестр аудитов\n\n| 2026-12-30 | Continuity/state refresh and exact-head CI review | `feature/yandex-music-history` | `d72370ba851258a537baee9615d36030532ed777` | [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md) / [KNOWN_FAILURES.md](KNOWN_FAILURES.md) | Reconciled live PR #2 and exact-head CI. Runs #1131/#1132 both fail one API 36 UI navigation assertion for “Версия и диагностика”; current source contains the label. Root cause remains open; no app-code fix or APK claim. |\n

| Дата | Тип проверки | Ветка | Проверенный commit SHA | Документ | Статус |
| 2026-12-27 | Follow-up: marker-linked period comparisons | `feature/yandex-music-history` | `499783400a2473cabaf6320af93b6852f146aab2` | [TECHNICAL_AUDIT_2026-12-27_MARKER_PERIOD_COMPARISONS.md](TECHNICAL_AUDIT_2026-12-27_MARKER_PERIOD_COMPARISONS.md) | Calendar-day pre/post comparisons added without Room schema changes; unit tests and push #634 / PR #635 passed. Initial compile failure on commit `168c85e` corrected in `4997834`; recorded in KNOWN_FAILURES.md. |
|---|---|---|---|---|---|
| 2026-12-27 | Targeted follow-up: period analytics and configurable Dashboard status | `feature/yandex-music-history` | `d5790c1958ad4d95b8fc6891a7c001744d970a9b` | [TECHNICAL_AUDIT_2026-12-27_PERIOD_ANALYTICS_DASHBOARD_STATUS.md](TECHNICAL_AUDIT_2026-12-27_PERIOD_ANALYTICS_DASHBOARD_STATUS.md) | Проверены Room period queries, Music UI, DataStore dashboard config and tests; push #628 and PR #629 passed. Исправлены stale implementation claims; no source changes in this audit. |
| 2026-12-26 | Первый комплексный аудит | `feature/yandex-music-history` | `7e51f9fee8c81cdc76e748292a00980ad472daf1` | [TECHNICAL_AUDIT_2026-12-26.md](TECHNICAL_AUDIT_2026-12-26.md) | Сохранён; статический анализ и проверка доступного CI. Не является проверкой на физическом устройстве. |
| 2026-12-26 | Follow-up: целостность данных | `feature/yandex-music-history` | `8496f1c4eda3732cb814e2dc5cf96b6f24897309` | [TECHNICAL_AUDIT_2026-12-26_DATA_INTEGRITY_FOLLOW_UP.md](TECHNICAL_AUDIT_2026-12-26_DATA_INTEGRITY_FOLLOW_UP.md) | Исправления CSV, Room migration и backup/restore сохранены; push #218 и PR #219 прошли. Физическое устройство и Room instrumentation не проверялись. |
| 2026-12-26 | Follow-up: backup/restore integrity | `feature/yandex-music-history` | `d3e2048a2de1ff28d3d2d99bafee9434c113063a` | [TECHNICAL_AUDIT_2026-12-26_BACKUP_RESTORE_FOLLOW_UP.md](TECHNICAL_AUDIT_2026-12-26_BACKUP_RESTORE_FOLLOW_UP.md) | Симметричный лимит Export/Restore 512 MiB, rollback copy до Room validation; push #228 и PR #229 прошли. Runtime/crash instrumentation не проверялись. |
| 2026-12-27 | Targeted implementation/documentation consistency audit | `feature/yandex-music-history` | `acaa9314b80c2a133b50af4159295df9a2f72c27` | [TECHNICAL_AUDIT_2026-12-27_IMPLEMENTATION_STATUS_CORRECTIONS.md](TECHNICAL_AUDIT_2026-12-27_IMPLEMENTATION_STATUS_CORRECTIONS.md) | Исправлены устаревшие статусы CSV mapping, Insights/Music Eras, experiments, rules, notifications и saved reports. PR Run #447 passed; physical/runtime limits remain. |
| 2026-12-27 | Follow-up: Room migration and backup/restore instrumentation | `feature/yandex-music-history` | `f73ea95b40f7317f4fdd2bf41e2f34614e38f48d` | [TECHNICAL_AUDIT_2026-12-27_ROOM_BACKUP_VERIFICATION.md](TECHNICAL_AUDIT_2026-12-27_ROOM_BACKUP_VERIFICATION.md) | Android 36 emulator CI Runs #540/#541 passed; Room migration and backup/restore instrumentation passed. Authentic historical v1 schema fixture, API 26–28 runtime, exhaustive crash-injection and cross-device restore remain unverified. |
| 2026-12-27 | Follow-up: crash-safe restore settings recovery | `feature/yandex-music-history` | `63f73cd127e6341702f82e5c571b67c72051f60f` | [TECHNICAL_AUDIT_2026-12-27_RESTORE_SETTINGS_RECOVERY.md](TECHNICAL_AUDIT_2026-12-27_RESTORE_SETTINGS_RECOVERY.md) | Durable restore-settings marker and startup replay added; PR Run #584 passed JVM tests, Android 36 migration instrumentation, API 28/26 backup/restore instrumentation and Debug APK assembly. Push Run #583 was blocked by Maven Central HTTP 429 before tests. Exhaustive filesystem-boundary crash injection and cross-device restore remain open. |
| 2026-12-27 | Follow-up: direct APK release publication | `feature/yandex-music-history` | `0cdd52f6cfa3d88ee25cb693f72e97b573654115` | [TECHNICAL_AUDIT_2026-12-27_APK_DELIVERY_FOLLOW_UP.md](TECHNICAL_AUDIT_2026-12-27_APK_DELIVERY_FOLLOW_UP.md) | Run #448 exposed missing gh repo context; explicit --repo correction verified by successful push Run #450 and PR Run #451. Raw Debug APK release asset published and URL verified. |

| 2026-12-28 | Follow-up: cross-domain Insights Engine | `feature/yandex-music-history` | `4cb4bf85a69089edcaa99ce2f942218b6546eca7` | [TECHNICAL_AUDIT_2026-12-28_CROSS_DOMAIN_INSIGHTS.md](TECHNICAL_AUDIT_2026-12-28_CROSS_DOMAIN_INSIGHTS.md) | Cross-domain daily music/mood analysis with dated-event provenance and lag 0–3 added; push #640 and PR #641 passed; beta Debug APK published and hash verified. No Room schema changes. |

## 1. Назначение и главный принцип

Аудит нужен, чтобы безопасно развивать Mindsic Trakcer, выявлять реальные дефекты и проверять качество уже реализованного. Он не должен превращаться в повод остановить разработку до завершения всего исходного ТЗ.

Обязательные принципы:

1. **Сохранение цели.** Исходное техническое задание остаётся источником продуктовых требований. Не сокращать его, не исключать функции и не подменять полноценное приложение урезанным MVP.
2. **Сохранение существующего.** Не предлагать переписывание работающих компонентов или смену архитектуры без доказанной необходимости. Предпочитать минимальные совместимые изменения.
3. **Сначала факты.** Перед выводом изучить текущий код, документы, историю изменений и доступные тесты. Не переносить автоматически выводы старого аудита на новый commit.
4. **Разделение статусов.** Дефект, риск, ограничение источника данных, непроверенная область и ещё не реализованная функция — разные категории.
5. **Проверяемость.** Существенный вывод должен иметь доказательства, привязанные к проверенному commit SHA. Предположение не выдавать за установленный факт.
6. **Безопасность изменений.** Аудит по умолчанию read-only. Он не даёт разрешения менять код, архитектуру, настройки, исходное ТЗ или другие документы. Изменения выполняются только по отдельному явному поручению.
7. **Разработка продолжается.** Рекомендации должны учитывать зависимости и реальные риски. Не блокировать всю разработку из-за задач, которые можно безопасно выполнять параллельно.

## 2. Виды проверок

Не требуется выполнять полный аудит после каждого изменения.

- **Точечная проверка** — после изменения конкретного рискованного компонента: импорта, синхронизации, временной модели, БД, backup/restore, аналитики, безопасности.
- **Контрольная проверка этапа** — после завершения связанного набора функций; проверяет регрессии и соответствующие требования ТЗ.
- **Комплексный аудит** — перед крупным этапом, существенным изменением основы приложения или подготовкой релиза. Проверяет проект шире и сверяет реализацию с исходным ТЗ.
- **Follow-up** — проверка конкретных замечаний предыдущего аудита после исправлений.

Объём проверки должен соответствовать изменению и риску. Не повторять полный аудит без причины; не пропускать критичные проверки только ради скорости.

## 3. Порядок проведения и сохранения

1. Зафиксировать дату, репозиторий, ветку, полный SHA проверяемого commit, PR и базовую ветку, если применимо.
2. Уточнить тип и границы аудита: что проверяется и что сознательно не проверяется.
3. Изучить предыдущий аудит и изменения после него. Проверить актуальность старых замечаний на новом SHA.
4. Сверить реализацию с исходным ТЗ и актуальной документацией. Не считать отсутствие функции дефектом работающего кода.
5. Для каждого вывода сохранить доказательства и уровень проверки.
6. Составить приоритетный план: что действительно требует исправления до зависимых работ, что разумно проверить в ближайшем цикле, что можно оставить на соответствующий этап ТЗ.
7. Сохранить отдельный файл `docs/TECHNICAL_AUDIT_YYYY-MM-DD.md`. Старые отчёты не перезаписывать.
8. Добавить строку в реестр. Отчёт и запись реестра сохранять одним логическим изменением в рабочей ветке.
9. Не отправлять изменения напрямую в `main`, не объединять PR автоматически и не менять другие ветки без отдельного разрешения.
10. После исправлений зафиксировать результат в новом follow-up или следующем аудите со ссылками на commit и тесты. Не редактировать старый отчёт задним числом.

Если в один день проводится несколько самостоятельных проверок, использовать понятное различие в названии или типе проверки, не перезаписывая файл.

## 4. Классификация результатов

Использовать следующие категории:

- **Подтверждённый дефект** — текущее поведение нарушает требование или приводит к воспроизводимой ошибке; указаны доказательства.
- **Потенциальный риск** — есть технически обоснованный сценарий ущерба, но его проявление не подтверждено.
- **Ограничение** — объективное ограничение API, платформы, формата данных или окружения; это не обязательно дефект приложения.
- **Не проверено** — данных или доступного окружения недостаточно для вывода.
- **Не реализовано / частично реализовано** — требование исходного ТЗ ещё не выполнено полностью. Само по себе это не дефект уже работающей функции.
- **Документация не соответствует коду** — утверждение в документах расходится с проверенным состоянием реализации.
- **Исправлено** — подтверждённое изменение присутствует в указанном commit. Отдельно указать, прошёл ли проверочный тест.

Не смешивать классификацию с уровнем приоритета. Не называть риск подтверждённым дефектом только потому, что его последствия потенциально серьёзны.

## 5. Приоритеты действий

- **P0 — немедленно:** подтверждённая угроза потери/повреждения пользовательских данных, раскрытия секретов, критическая уязвимость или дефект, делающий невозможной проверяемую сборку/работу текущего целевого этапа. Требуется объяснить, почему дальнейшая работа именно сейчас небезопасна.
- **P1 — высокий:** существенная проблема корректности или надёжности, которую нужно устранить до развития непосредственно зависящих от неё функций.
- **P2 — плановый:** важное улучшение качества, тестового покрытия или устойчивости, которое следует включить в ближайшие подходящие этапы.
- **P3 — отложенный:** низкий риск, полировка или задача, не мешающая текущей разработке.

Не присваивать P0/P1 только за то, что крупная функция из исходного ТЗ ещё не реализована. Отсутствие функции отражать в карте готовности и плане этапов. Приоритет должен учитывать подтверждённость, последствия и зависимости.

## 6. Требования к доказательствам

Для каждого существенного вывода указывать:

- путь к файлу и, где возможно, диапазон строк или конкретный символ/метод;
- проверенный commit SHA;
- способ проверки: чтение кода, команда, unit test, integration test, instrumentation/UI test, CI, эмулятор, физическое устройство или пользовательское подтверждение;
- точный результат, ссылку, Run ID или воспроизводимые шаги;
- что именно доказательство подтверждает и чего оно не подтверждает.

Не смешивать уровни доказательств:

- успешная сборка подтверждает сборку, но не корректность runtime;
- unit-тест подтверждает проверенный сценарий, но не весь компонент;
- CI подтверждает только запущенные в нём проверки на конкретном SHA;
- запуск на эмуляторе не доказывает поведение на конкретной прошивке устройства;
- сообщение пользователя фиксировать как пользовательское подтверждение, а не как автоматически воспроизведённый тест.

Если два раздела аудита расходятся по статусу одной функции, устранить противоречие до публикации. Если факт нельзя проверить — явно оставить его непроверенным.

## 7. Сверка с исходным ТЗ и планирование

- Сохранять полный объём исходного ТЗ и его долгосрочные функции.
- Для крупных областей указывать статус: реализовано и проверено; реализовано, но проверено частично; частично реализовано; не реализовано; не применимо; не проверено.
- Не выдавать дорожную карту за обязательный блокирующий список.
- Разделять задачи по целостности данных и безопасности, задачи текущего этапа и будущие продуктовые функции.
- Предлагать тесты для конкретных рисков и инвариантов, а не увеличивать их количество ради отчётности.
- Учитывать, что аналитика должна честно отражать точность и полноту исходных данных; не создавать фиктивные значения и не делать причинных выводов из одной корреляции.
- Не объявлять интеграцию невозможной, если установлено только отсутствие её проверки или нестабильность конкретного способа доступа.

## 8. Документация и изменения

В рамках аудита можно выявлять устаревшие документы и готовить минимальные предложения по синхронизации с кодом. Исходное ТЗ не сокращать и не переписывать. Не создавать новые системы управления требованиями, базы задач, метаданные или архитектурные слои без необходимости.

По умолчанию изменения не вносить: сначала показать конкретный файл, фрагмент и предлагаемую правку, затем дождаться отдельного разрешения. Это правило распространяется и на тесты, если пользователь не поручил их добавить.

## 9. Приватность и безопасность аудита

- Не включать токены, ключи, пароли, персональные данные, пользовательские CSV, музыкальную историю и эмоциональные оценки.
- Использовать обезличенные fixtures и синтетические примеры, не выдавая их за реальные пользовательские данные.
- Не выводить секреты в логи, CI-артефакты или диагностические отчёты.
- Сохранять ссылки на CI и идентификаторы запусков, а не копии секретных логов.
- Реестр не является мониторингом и не запускает проверки автоматически; он хранит воспроизводимую историю проверок в Git.

## 2026-12-31 — P1 human-readable music correlations

- Branch: `fix/p1-human-readable-correlations-2026-12-31`
- Application/test SHA: `b6a6bedad8388d3631c67257a38290e667ee1480`
- PR #17: https://github.com/CyberPososaka1988/MindsicTrakcer/pull/17 (open, not merged).
- Follow-up report: [TECHNICAL_AUDIT_2026-12-31_CORRELATION_UX_FOLLOW_UP.md](TECHNICAL_AUDIT_2026-12-31_CORRELATION_UX_FOLLOW_UP.md).
- Exact-SHA GitHub Actions Run #1228 (`52996246064`) passed: JVM unit tests, API 36 migration instrumentation, API 28/API 26 backup/restore instrumentation, Debug APK build and artifact upload.
- Debug APK artifact #18343207111; extracted APK size 21,245,428 bytes; SHA-256 `bfacb42837a1dd79d877e5ba5d3071d46f012b427ff9d46d8fef28ca7386945d`.
- Workflow signature-verification and UI-review steps were skipped for this PR event. APK ZIP integrity and signing-block marker were checked locally; no independent apksigner verification or physical-device visual test is claimed.
- No Room schema, migrations, source identity, backup format or CI workflow policy changes. Main remains unchanged.
