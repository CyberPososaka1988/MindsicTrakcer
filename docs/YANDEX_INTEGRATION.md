# Yandex Music integration decision

The branch contains a read-only HTTP adapter for Yandex Music. The API is unofficial and undocumented by Yandex; community-maintained API descriptions are implementation references, not a stability guarantee.

## Current adapter behavior

- `HttpYandexMusicDataSource` validates the saved OAuth token through `GET /account/status`.
- History is loaded through `GET /music-history?fullModelsCount=200`.
- The response is organized into day tabs and groups. Track items may contain `data.itemId` and/or `data.fullModel`.
- A track item without a usable inline full model is hydrated through `POST /music-history/items` when `itemId.trackId` and `itemId.albumId` are available. Requests are deduplicated by track/album pair and sent in batches of 100.
- Resolved models are joined to the original items by track/album IDs. Original tab/group/item order is retained, so repeated occurrences in an unchanged response remain separate.
- Non-track items are not imported as track events. Unresolved track items are counted and surfaced in the sync result.
- The immediate sync message now includes the source description, so completeness and unresolved-item warnings are visible instead of being hidden in sync history.
- The OAuth token is sent only in the Authorization header. It is not logged or copied into history records.

## Snapshot coverage diagnostics

Each parsed response now reports:
- number of day tabs in the response;
- number of unique valid calendar dates and the observed earliest/latest date;
- number of track items in the response;
- number of successfully resolved track records;
- number of ignored non-track items and unresolved track items.

These are observations about the response received in this sync, not proof of complete account history. `YandexHistoryPage.hasMore` remains `null`; the UI must not infer completeness from an empty result, a date range, or the absence of an explicit pagination signal.

## Pagination and endpoint semantics

The community API reference documents `music_history(full_models_count=0, ...)`; `full_models_count` is the number of full models returned, not a documented history page size or cursor. Its `music_history_items(...)` method resolves supplied entity identifiers and is not documented as a next-page operation. No verified cursor, offset, page-size, or `hasMore` contract for `GET /music-history` was found in the referenced API documentation.

Therefore the adapter deliberately does not send guessed `page`, `offset`, or `cursor` parameters. `fullModelsCount=200` is not treated as an event limit, page boundary, or completeness guarantee. Any future pagination implementation requires captured upstream evidence or a maintained, tested contract fixture.

## Identity and time semantics

The community API model documents a track history item identifier as `trackId` plus `albumId`. This identifies a track/album pair, not an individual play occurrence. The reference does not document an immutable play-event ID.

The local event key remains an occurrence-derived SHA-256 key built from the day, track identity/model fields and the item's ordinal among matching occurrences in the response. It preserves repeated tracks in an unchanged response and makes an unchanged re-import idempotent. It is not a stable upstream event identity: source reordering or metadata changes can change the key. Do not deduplicate distinct same-day repeats by track ID alone.

The history endpoint provides day tabs, not guaranteed per-play timestamps:
- `occurred_date` comes from the tab date.
- `occurred_at_epoch_ms` remains NULL.
- `event_time_precision` is `DAY_ONLY` when the tab date is valid, otherwise `UNKNOWN`.
- `played_duration_ms` remains NULL.
- `track_duration_ms` is catalogue track duration and is never treated as actual played duration.

## Personal-data archive investigation

Yandex ID provides a user-requested, password-protected ZIP archive of service data. Public Yandex help documents archive creation/download but does not publish a stable Yandex Music history JSON schema. A community-posted example of an extracted history JSON entry has the shape `id`, `link`, `type: "own-track"`, `title`, and ISO `timestamp`; that example does not include artist metadata and is not an official schema.

The archive is a recovery source for events no longer present in the API's day history, but it is not evidence of a complete lifetime ledger. Community reports describe varying and limited archive contents.

A preview-first JSON importer is now implemented:
- The user selects an extracted JSON history file; ZIP/password extraction is not implemented. Files larger than 64 MiB are rejected.
- Only the community-observed `own-track` shape with non-empty `id`, `title` and ISO-8601 `timestamp` is accepted. Unknown types and malformed rows are counted, not guessed.
- Exact event instants are retained in epoch milliseconds; the UTC calendar date is stored separately. Artist, album, genre and duration remain empty/null when the archive does not provide them.
- Archive event IDs are deterministic SHA-256 values over the archive namespace, track ID and normalized instant. Archive rows are stored under the separate source `YANDEX_MUSIC_ARCHIVE`; the API source and its occurrence-derived deduplication keys are unchanged.
- The preview reports total, recognized, malformed, unsupported, duplicate, overlap-excluded and importable rows, plus the observed UTC date range.
- Import is allowed only when a valid earliest API date already exists in Room. Events on or after one UTC calendar day before that API date are excluded. The extra day is a conservative timezone buffer because the API's day-tab timezone is not documented. If no API date exists, the preview is read-only and import is disabled.
- The DAO's latest-Yandex-sync query includes both API and archive sources. No Room schema or CSV import/export contract changed.

**Import-time overlap revalidation:** the repository re-reads `getEarliestYandexApiDate()` inside the same Room transaction used to insert archive rows, then filters previewed rows using the current one-day-buffer boundary. If the boundary is missing or malformed, the transactional re-check imports no archive rows. This excludes newly overlapping rows when an API sync has already committed an updated boundary before archive insertion. It does not prove that a later API snapshot cannot extend history beyond the observed boundary after archive insertion; with day-only API dates and no stable upstream play-event ID, lossless future cross-source reconciliation is not established. The change does not modify Room schema, API/archive event IDs, or CSV contracts. JVM tests cover a moved boundary and missing/invalid current boundary.

The parser is based on a public community example, not a real archive fixture from this project. A real anonymized archive is still required to validate the observed schema, actual field coverage and the 64 MiB limit. The current importer intentionally does not infer artist metadata or claim lifetime completeness.

Next safe step: validate against a real anonymized Yandex ID archive. No such fixture is currently present in the repository, so do not expand accepted fields, infer artist metadata, or change event identity from the community example alone. The community API reference documents `full_models_count` as the number of full models; an independent endpoint catalogue lists `GET /music-history` and `POST /music-history/items` without pagination parameters. This does not prove that undocumented server-side parameters do not exist; it means no cursor/offset pagination contract is verified. Keep `hasMore` unknown and do not claim lifetime completeness. Do not merge API/archive events by track ID alone or alter the existing API deduplication contract.

## Known limitations

- The API is unofficial; endpoints, field casing and response shapes can change.
- No verified pagination or complete historical coverage is available from the documented API method.
- No immutable upstream play-event ID exists in the documented history model; occurrence-derived identity is heuristic and order-sensitive.
- Items without a usable full model and without a resolvable track/album item ID cannot be imported.
- Exact playback times and played duration are unavailable from the documented API history model.
- Token refresh is not implemented; a revoked token requires reauthorization.
- WorkManager execution is inexact and may be deferred by Android Doze/OEM battery management.

## Verification state

- Synthetic JVM fixtures cover inline/resolved models, repeated occurrences, unresolved items, non-track filtering, invalid dates and response-coverage diagnostics. These are deterministic fixtures based on community API models, not a newly captured live account response.
- Push Run #1001 (`52583298786`) and PR Run #1002 (`52583310166`) both reached terminal success on application/source SHA `bf13f756c94a42f1784c851f40b2826610d20f37`. Both passed the JVM unit-test task, API 36 migration instrumentation, API 28/26 backup/restore instrumentation (16 tests per environment), Debug APK assembly and artifact upload. Push #1001 published a Debug beta APK; this is not a production-signed Release. Full artifact and APK digests are recorded in `docs/BUILD.md`.
- Live account comparison, real endpoint behavior for large batches, archive-format validation, token revocation/rate-limit recovery and physical-device periodic execution remain unverified.

## References

- Community `music_history` method and `music_history_items` (full_models_count semantics): https://ym.marshal.dev/yandex_music._client_async.music_history/
- Independent endpoint catalogue showing `musicHistory` / `musicHistoryItems` and no documented pagination parameters: https://github.com/thedvxch/yandex-music/blob/main/docs/guides/03-endpoints.md
- Community `music_history` method and `music_history_items`: https://ym.marshal.dev/yandex_music._client.music_history/
- Community MusicHistory / MusicHistoryTab / MusicHistoryGroup models: https://ym.marshal.dev/yandex_music.music_history/
- Community MusicHistoryItem / MusicHistoryItemData / MusicHistoryItemId models: https://ym.marshal.dev/yandex_music.music_history.music_history_item/
- Yandex ID personal-data archive help: https://yandex.ru/support/id/ru/personal-data
- Yandex common data-download help: https://yandex.ru/support/common/ru/security/data
- Public community report with an extracted `own-track` JSON example: https://4pda.to/forum/index.php?showtopic=933289&st=4400
- Public overview of Yandex Music history/archive limitations: https://t-j.ru/how-to-find-listening-history-on-yandex-music/
