# Data model and import rules

## Room entities

- `MoodEntryEntity`: timestamp and only mood, energy, stress; source fingerprint, import batch and timezone at import.
- `ListeningEventEntity`: reserved for verified listening events; event time precision is explicitly recorded.
- `SyncHistoryEntity`, `ImportBatchEntity`: sync/import audit trail.
- `InsightEntity`, `CustomRuleEntity`, `SavedReportEntity`: future analytics/rule/report persistence.
- `NotificationTemplateEntity`, `NotificationHistoryEntity`: future local notification center.
- `MarkerEntity`, `ExperimentEntity`: user-defined markers and experiments.
- `AppSettingEntity`: key/value settings.

## CSV source mapping

| Source column | Stored field | Rule |
|---|---|---|
| `Дата` | `occurred_at_local` | Required; `dd.MM.yyyy` in supplied export |
| `Время` | `occurred_at_local` | Required; `HH:mm` in supplied export |
| `Настроение` | `mood` | Numeric nullable |
| `Энергия` | `energy` | Numeric nullable |
| `Стресс` | `stress` | Numeric nullable |
| All other columns | — | Ignored and not persisted |

A row with all three target metrics blank is skipped. A row with at least one target metric is retained; missing metrics remain SQL `NULL`.

## Deduplication

`source_key = SHA-256(local timestamp | mood | energy | stress)`. This is a practical fallback because the CSV does not provide a stable record ID. It avoids collapsing two entries recorded in the same minute with different evaluations. Exact equal fingerprints from subsequent imports are ignored by a unique Room index.

## Time interpretation

The supplied file has local date/time values without an explicit UTC offset. They are stored as a local datetime string and the device timezone ID captured at import. This must not be interpreted as a verified UTC timestamp. A later source format with explicit offsets should retain those separately.

## Unresolved format feature

The specification requires manual column mapping when automatic header detection fails. This first increment currently requires recognized date/time and target metric headers; the manual mapping UI is pending.
