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

The archive is a promising recovery source for events no longer present in the API's day history, but it is not evidence of a complete lifetime ledger. Community reports describe varying and limited archive contents. No archive importer is enabled yet because:
- no real, anonymized archive fixture from this project has been validated;
- archive entries may overlap API-imported events, but their exact timestamps cannot be safely matched to API's day-only occurrence keys;
- silently merging or dropping such overlaps could lose genuine repeated plays or create duplicate events.

Next safe step: validate an anonymized archive fixture, then implement a preview-first importer that reports source range, unsupported rows and potential API overlap. It must not change the existing Room identity, API deduplication, or CSV import/export contracts.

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

- Community `music_history` method and `music_history_items`: https://ym.marshal.dev/yandex_music._client.music_history/
- Community MusicHistory / MusicHistoryTab / MusicHistoryGroup models: https://ym.marshal.dev/yandex_music.music_history/
- Community MusicHistoryItem / MusicHistoryItemData / MusicHistoryItemId models: https://ym.marshal.dev/yandex_music.music_history.music_history_item/
- Yandex ID personal-data archive help: https://yandex.ru/support/id/ru/personal-data
- Yandex common data-download help: https://yandex.ru/support/common/ru/security/data
- Public community report with an extracted `own-track` JSON example: https://4pda.to/forum/index.php?showtopic=933289&st=4400
- Public overview of Yandex Music history/archive limitations: https://t-j.ru/how-to-find-listening-history-on-yandex-music/
