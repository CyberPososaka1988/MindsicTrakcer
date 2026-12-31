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


## 12. Readable music-and-state analytics (A-01/A-02)

The existing `Page.LINKS` destination MUST present the artist analysis as **«Музыка и состояние»**. Do not use causal titles such as «Влияние музыки». Reuse the existing `ArtistMoodAnalysisEngine`, `CrossDomainInsightsEngine`, Room data flow, Compose navigation and Material 3 theme. Do not add a new route, database table, field, migration, dependency or analytics storage layer for this presentation task.

### 12.1. Required reading order
1. A concise neutral overview and observation-period/sample summary.
2. Per-artist cards: artist name; imported event count; distinct active days; matched mood-observation days.
3. Per metric (mood, energy, stress): plain-language comparison first; mean on days with an artist record; mean on days without an artist record; signed difference in original units; separate day counts for both groups.
4. Optional compact artist-by-metric summary matrix using only already-computed values. It is descriptive, not a ranking or pairwise test.
5. Expandable technical details: Pearson r, Spearman rho, matched-day n and evidence level. P-values/CI are prohibited unless the statistical method, assumptions, temporal dependence, multiple-testing family and end-to-end calculation have been justified and tested.

### 12.2. Data semantics and display safeguards
- Keep the artist-presence analysis (binary indicator: at least one record for that artist on a date) separate from the overall music-activity analysis (daily event count). They have different predictors and must have separate labels, denominators and interpretations.
- The effective sample unit is the matched calendar day, not an individual event. Show event count and distinct active-day count separately. A per-card union of metric days MUST NOT replace the per-metric matched-day n.
- Label the comparison group «дни без записи исполнителя». An absent imported record does not prove non-listening because history may be incomplete. Never label this group «дни без музыки».
- Missing/undated days are not zero. Do not fabricate dates, event order, complete history, precise listening time or causal direction.
- Follow §4 sample policy for each metric independently: n<8 suppresses numeric correlation coefficients and shows an insufficient-evidence state; n=8–19 is preliminary; n≥20 is preliminary statistical analysis with method/limitations; n≥30 permits an additional stability assessment. Valid group means may be shown as descriptive data below n=8 only with separate group counts and an explicit warning; they are not correlation claims.
- Distinguish missing metric, numeric zero, no variation, no matched days and insufficient sample. Do not replace one state with another.
- Raw metric scales remain authoritative. Never assume 0–8 or another fixed scale. Observed min/max are not scale endpoints. Use normalized bars only when true metric-specific min/max are known; otherwise show numeric means and signed deltas without misleading bars.
- Interpret direction neutrally. A higher/lower value is not inherently beneficial; do not claim that an artist improves mood or reduces stress.

### 12.3. Day-lag explanation
Explain lag 0 as same-calendar-day comparison. Explain positive lag as the music date preceding the mood date by the stated number of complete calendar days. Show matched n and source coverage for each lag. Missing dates are omitted, not imputed as zero. With DAY_ONLY timestamps, never infer within-day order or sub-day delay. Keep lag, Pearson/Spearman, sample size and method available in secondary details.

### 12.4. Visual design tokens
The implementation MUST use the existing `MaterialTheme.colorScheme` and `LocalTones` defined in `app/src/main/java/com/mindsictrakcer/app/ui/theme/Theme.kt`; no new palette or screen-specific hardcoded colors.

Light tokens: primary `#19383D`, onPrimary `#FFFFFF`, primaryContainer `#E1EFE9`, secondary `#245F55`, tertiary `#366095`, tertiaryContainer `#E4EFFB`, background `#F4F7F4`, surface `#FFFFFF`, onSurface `#172F35`, onSurfaceVariant `#4F6566`, outline `#758883`, error `#AA343B`, warning `#845015`, positive `#286745`, rose `#95516B`.

Dark tokens: primary `#A7E2D1`, onPrimary `#103730`, primaryContainer `#263D39`, secondary `#96DACA`, tertiary `#A5C9FF`, tertiaryContainer `#223B54`, background `#101B1C`, surface `#1B2B2B`, onSurface `#EAF4F0`, onSurfaceVariant `#A8BFBB`, outline `#829B95`, error `#FFB4B2`, warning `#FFCC83`, positive `#90DBAD`, rose `#F4AFC7`.

Use primary for hierarchy/actions, primaryContainer for restrained summary surfaces, tertiary for neutral information, warning for insufficient evidence, error only for errors and positive only for operational success. Never use green/red to judge association direction. Every color-coded state also needs a text label. Reuse the existing typography and shape scale (12/20/24/28 dp corners) and an 8 dp spacing rhythm (8/12/16/20/24 dp). Maintain contrast in light and dark modes.

### 12.5. UI states and acceptance
Provide loading, empty history, no matched days, insufficient sample, partial metric and error states. All user-facing strings are Russian. Automated tests and UI evidence MUST cover: n=2–7 coefficient suppression; n=8/19/20/30 labels; separate per-metric n; repeated events on one day versus distinct days; missing artist record wording; means/deltas and group denominators; unknown metric scales; zero versus missing versus no variation; neutral non-causal wording; lag 0/positive lag and missing-day alignment; light/dark theme contrast; empty/loading/error states.

The current `StatisticalAnalysis` utility calculates Pearson/Spearman coefficients and evidence levels; it does not calculate p-values or confidence intervals. The UI MUST NOT display fabricated p-values or confidence intervals. Do not change the statistical model merely to fill a visual slot.
