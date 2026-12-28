# Yandex Music integration — implementation notes

## Implemented in branch `feature/yandex-music-history`

- `HttpYandexMusicDataSource` sends HTTPS requests to `api.music.yandex.net`.
- Token validation uses `GET /account/status`.
- History uses `GET /music-history?fullModelsCount=200`.
- The OAuth token is sent only as `Authorization: OAuth <token>`.
- HTTP 401, 403, 404, 429 and 5xx are distinguished and surfaced as user-readable errors.
- The token UI uses the existing `TokenVault`; no token is embedded in source or logged.
- The existing Room `listening_events` table stores imported items.
- Room schema v2 adds a unique index on `deduplication_key`; migration 1→2 preserves one copy of any already duplicated event.
- Sync attempts are recorded in the existing `sync_history` table.

## Data precision and deduplication

The community-maintained API reference documents history as day tabs (`MusicHistoryTab.date`) containing groups and track items. It does not guarantee a timestamp for each listen. Imported events therefore use:

- `occurred_date`: API day value (`YYYY-MM-DD`).
- `occurred_at_epoch_ms`: `NULL`.
- `event_time_precision`: `DAY_ONLY`.
- `played_duration_ms`: `NULL`.

A per-day occurrence ordinal is combined with the date, track ID, album ID and artist list to produce a SHA-256 event key. The `itemId` track/album pair is an entity lookup key, not a unique play-event ID. This retains repeated plays of the same track within a day when they appear as separate ordered items, and makes re-import of an unchanged response idempotent. If Yandex changes the order or contents of a history tab, this key cannot guarantee perfect event identity; the API does not expose a documented immutable play-event ID. Track items that remain unresolved after lookup are counted and included in the sync source description rather than silently treated as imported.

## Known constraints

- The Yandex Music API is unofficial and undocumented by Yandex. Endpoints and JSON fields may change.
- `music-history` is a day-grouped history endpoint, not a timestamped playback ledger.
- `fullModelsCount=200` controls how many full models are inlined; it is not a history-page size or pagination cursor. Track items without an inline full model are looked up through `POST /music-history/items` using `data.itemId.trackId` + `data.itemId.albumId`, deduplicated and sent in batches of 100. Returned models are joined to the original occurrences, preserving the history order and repeated plays.
- Pagination or a complete historical export is not guaranteed by the documented endpoint. `YandexHistoryPage.hasMore` is `null` because the API exposes no verified has-more signal; the adapter does not claim completeness.
- Refresh-token handling is not implemented. The current UI accepts an access token; a 401 requires the user to replace it.
- A unique periodic WorkManager worker/scheduler is implemented. The interval is stored in DataStore (default 24 hours, configurable up to 336 hours), constrained to a connected network, and uses exponential retry. Android may defer execution because of Doze and OEM battery management; exact execution time is not guaranteed.

## Verification still required

The user previously confirmed successful token validation and manual history synchronization with a real account. Independent live API validation was not performed during the source audit. Remaining checks:

1. Confirm current `music-history` JSON field casing and model nesting using an anonymized live response fixture. Current JVM fixtures are synthetic and based on the community OpenAPI model.
2. Compare imported count against Yandex's visible history for the same date tabs, accounting for the full-model limit.
3. Repeat sync and verify unchanged rows are reported as duplicates.
4. Test invalid/revoked tokens, rate limits, server errors and recovery.
5. Verify periodic worker behavior on a physical Android device; WorkManager is inexact.
6. Install the current beta APK on the target Android device.

## References

- Yandex ID: [OAuth token guidance](https://www.yandex.com/dev/id/doc/en/access) and [mobile SDK](https://yandex.com/dev/mobileauthsdk).
- Community API docs: [music history method](https://ym.marshal.dev/yandex_music._client_async.music_history/), [MusicHistory](https://ym.marshal.dev/yandex_music.music_history.music_history/), [MusicHistoryTab](https://ym.marshal.dev/yandex_music.music_history.music_history_tab/), [MusicHistoryGroup](https://ym.marshal.dev/yandex_music.music_history.music_history_group/).
- Community reference implementation: [MarshalX/yandex-music-api](https://github.com/MarshalX/yandex-music-api).
