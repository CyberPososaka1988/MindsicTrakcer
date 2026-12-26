# Mindsic Trakcer — уточнённая техническая спецификация (редакция 2)

Эта редакция уточняет реализуемость исходного ТЗ, но не отменяет и не сокращает его функциональный объём. Исходный документ остаётся первичным источником требований. Трассировка всех 29 разделов и 30 тестовых сценариев находится в docs/FINAL_AUDIT_AND_COMPLETION_PLAN.md.

## Нормативные формулировки и rationale

В этой уточняющей редакции ключевые слова **MUST**, **MUST NOT**, **SHOULD**, **SHOULD NOT** и **MAY** используются в нормативном смысле:

- **MUST / MUST NOT** — обязательное требование или прямой запрет; несовместимая реализация не соответствует этому документу.
- **SHOULD / SHOULD NOT** — рекомендуемое правило; отклонение допустимо только при документированной причине и без нарушения MUST.
- **MAY** — разрешённый вариант, а не обязательная функция.

Эта договорённость относится только к формулировкам данной уточняющей редакции и не переписывает, не отменяет и не понижает приоритет исходного пользовательского ТЗ. Разделы с пояснением причин, ограничений источника и текущей реализации описывают rationale; они не создают новых продуктовых требований сами по себе. При конфликте исходное ТЗ остаётся первичным, а неоднозначность нельзя разрешать молчаливым изменением scope.

## 1. Неизменяемые продуктовые принципы
- Android-only, Kotlin, Jetpack Compose, Room/SQLite, local-first.
- Источники независимы: Yandex Music history и официальный CSV export Mind Tracker.
- Из Mind Tracker сохраняются только настроение, энергия, стресс; исходные дополнительные поля не сохраняются.
- Не использовать облако, AI, рекламные SDK, внешнюю телеметрию, удалённые push или функции из исключённого раздела исходного ТЗ.
- Никаких фиктивных значений, жанров, длительности прослушивания, времён воспроизведения, корреляций или инсайтов.
- Секреты не помещаются в репозиторий, логи и backup по умолчанию.

## 2. Словарь музыкальных данных и точность
Каждая запись источника — history event, а не подтверждённое полное прослушивание. Счётчик imported events не переименовывается в «полные прослушивания».

Для каждого event хранятся track ID, title, artist credit; album/genre/duration только если источник действительно предоставил; source event ID/dedup key; occurred date/time и precision (EXACT_EVENT_TIME, DAY_ONLY, UNKNOWN); receive timestamp отдельно от occurred timestamp; played duration только при наличии прямого значения источника.

trackDurationMs — длительность трека из каталога, не длительность фактического прослушивания. Нельзя использовать её как время прослушивания. DAY_ONLY не допускает внутридневного порядка, session reconstruction, hour-of-day charts или lag менее одного полного календарного дня.

Yandex adapter остаётся изолированным. fullModelsCount=200 считается ограничением response model hydration, пока не доказана иная семантика endpoint. Нельзя заявлять полную историю и нельзя искусственно ставить hasMore=false как доказательство отсутствия следующих страниц.

При отсутствии стабильного source event ID и точного времени идентичность повторов в пределах одного дня имеет фундаментальную неопределённость. В этом режиме dedup key — эвристика, а UI/документация должны сообщать об ограничении. Запрещено дедуплицировать разные фактические повторы только по track ID.

## 3. CSV и эмоциональные данные
- CSV importer поддерживает share intent и SAF document picker.
- Распознаются кодировка, delimiter, quoted fields, headers and date formats.
- Preview показывает обнаруженные поля и диапазоны; ручное сопоставление добавляется, если auto mapping неоднозначен.
- Сохраняются только 3 метрики, raw value, local datetime, zone ID, source fingerprint и batch audit.
- Пустое значение остаётся null; строка без всех трёх метрик пропускается.
- Повторный импорт показывает inserted, updated, duplicates, skipped; обновление допускается только при однозначном стабильном source identity.
- Normalization допустима только при известных min/max для конкретного показателя и сохраняется отдельно от raw value.

Наблюдаемый min/max в файле — диапазон выборки, а не шкала приложения.

## 4. Временная аналитика и статистические правила
Минимальные аналитические окна — 12 часов. Для day-only music events доступно только сопоставление календарных дней. Временные направления simultaneous, music precedes mood и mood precedes music разделяются. Day-only source не поддерживает within-day ordering; направленный лаг допустим только при достоверных временных метках либо на полном дневном интервале с lag не менее одного дня.

Политика выборки: n < 8 — не показывать численное корреляционное утверждение; n = 8–19 — предварительное наблюдение; n ≥ 20 — предварительный статистический анализ с методикой и ограничениями; n ≥ 30 — дополнительно оценивать устойчивость. Это не гарантии достоверности.

Pearson оценивает линейную ассоциацию, Spearman — монотонную ранговую. Для массового перебора гипотез применяется Benjamini–Hochberg correction. Не показывать p-value без корректной модели и предпосылок. Соседние даты зависимы; обычный iid p-value не является автоматическим подтверждением временного ряда. Учитывать weekday, missingness, сезонность и общую активность, когда данных достаточно.

## 5. Insights, baseline, eras
Все детекторы — локальные, детерминированные, объяснимые и воспроизводимые. Каждый результат сохраняет период, исходные агрегаты, n, метод, версию алгоритма, ограничения и дату расчёта. Personal Baseline рассчитывается только из собственной истории пользователя и не активируется до достаточного числа исторических периодов. Music Eras требуют измеримого сдвига профиля/активности; без genre field эпохи могут описывать только повторяемость, разнообразие и активность, но не жанр.

## 6. Rules и experiments
Пользовательские правила описываются типизированным AST с AND/OR/NOT и сравнительными предикатами. Не выполнять произвольный Kotlin/JavaScript/SQL из пользовательского ввода. Валидатор проверяет типы параметров, окна, n policy и доступность исходных полей. Rule evaluator — чистая функция с unit tests. Эксперимент сохраняет гипотезу, период, признаки, lag, критерий и результат; не объявляет подтверждение при недостатке наблюдений.

## 7. Уведомления
Локальные NotificationChannels, runtime permission, WorkManager trigger, quiet hours, dedup key, дневной rate limit (default max 3 substantive insights/day), category toggles и Notification Center (последние 25) работают офлайн. Template renderer разрешает только whitelist переменных в формате $переменная$; отсутствующая переменная заменяется fallback или опускает фрагмент, техническое имя не показывается. Нельзя отправлять аналитическое уведомление, если evidence policy не выполнена.

## 8. Reports, calendar, dashboards
Report engine строит только из persisted DB агрегатов и поддерживает day, 1–3 days, week, month, quarter, year, arbitrary range. Report хранит frozen snapshot + period + schema/algorithm version. Отчёт за 1–2 дня допускается как предварительный при доступных данных. Export — SAF. Calendar показывает per-day event counts, available mood metrics, markers and insights; отсутствие данных визуально остаётся отсутствием, а не нулём. Dashboard widgets сохраняют конфигурацию локально.

## 9. Backup and restore
Backup archive имеет format version, DB/schema version, SHA-256 per payload, manifest and bounded entry sizes. Password mode uses authenticated encryption (AES-GCM) with KDF and per-backup salt; password is never persisted. Restore validates archive, password, hashes, SQLite integrity and schema compatibility before touching active DB. Replacement is staged and rollback-capable. Yandex token is excluded by default. Device-specific Keystore keys are never copied. Backup must include every persisted user entity/config/report/rule/template/marker/experiment.

## 10. Android scheduling
WorkManager periodic work has a platform minimum interval of 15 minutes and is inexact; Doze and OEM battery management may delay execution. The app must display configured interval and last/next eligible run, not promise exact execution time. Retry uses bounded exponential backoff; no busy loops. User can always run manual sync. Background task checks token and network constraints and writes sync history. Notification delivery also uses local scheduling and respects Android 13+ notification permission.

## 11. Acceptance criteria
Function accepted only when reachable through actual navigation/action, reading/writing intended Room/DataStore data, implementing empty/loading/error/success states, having focused automated tests, passing corresponding original test scenario, and never inferring unsupported source data. Device-dependent behavior requires separate evidence from TECNO CL6 / Android 16.

No scope is removed from the original 29 sections. Any unavailable data source capability is recorded as a limitation, while all unrelated functions remain in scope.