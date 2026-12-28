# Yandex Music integration decision

The branch contains an active, read-only HTTP adapter for Yandex Music. The API is unofficial and undocumented by Yandex; community-maintained API descriptions are useful implementation references, not a stability guarantee.

## Current adapter behavior

- HttpYandexMusicDataSource validates the saved OAuth token through GET /account/status.
- History is loaded through GET /music-history?fullModelsCount=200.
- The history response is organized into day tabs and groups. Each track item has a type and optional data.itemId / data.fullModel.
- When a track item has no usable inline full model but has itemId.trackId and itemId.albumId, the adapter requests the model through POST /music-history/items. Requests are deduplicated by track/album pair and sent in batches of 100.
- Resolved models are joined back to the original history items by track/album IDs. The original tab/group/item order is retained, so repeated occurrences remain separate events.
- Non-track items are not imported as track events.
- Unresolved track items are counted and included in the sync source description rather than silently treated as imported.
- The adapter sends the OAuth token only in the Authorization header. It does not log or persist the token in the history model.

## Identity and time semantics

The community API model documents MusicHistoryItemId for tracks as trackId plus albumId. These identify a track/album pair, not an individual play occurrence. The API reference does not document an immutable play-event ID.

The local event key therefore remains an occurrence-derived SHA-256 key built from the day, track identity/model fields and the item's ordinal among matching occurrences in the response. It preserves repeated tracks in an unchanged response and makes an unchanged re-import idempotent. It is not a stable upstream event identity: source reordering or metadata changes can change the key.

The history endpoint provides day tabs, not guaranteed per-play timestamps:

- occurred_date comes from the tab date.
- occurred_at_epoch_ms remains NULL.
- event_time_precision is DAY_ONLY when the tab date is valid, otherwise UNKNOWN.
- played_duration_ms remains NULL.
- track_duration_ms is catalogue track duration and is never treated as actual played duration.

YandexHistoryPage.hasMore is null because the upstream endpoint does not provide a verified pagination/completeness signal. fullModelsCount=200 controls the number of full models returned; it is not a claim that the history contains at most 200 items and is not a pagination cursor. The additional item-resolution endpoint hydrates models for listed items; it does not prove that the history response itself is complete.

## Known limitations

- The API is unofficial; endpoints, field casing and response shapes can change.
- No pagination or complete historical export is currently implemented or guaranteed.
- Items without a usable full model and without a resolvable track/album item ID cannot be imported. The adapter reports their count.
- The occurrence-derived identity is heuristic and order-sensitive.
- Exact playback times and played duration are not available from the documented history model.
- Token refresh is not implemented; a revoked token requires reauthorization.
- WorkManager execution is inexact and may be deferred by Android Doze/OEM battery management.

## Verification state

- Existing user-confirmed token validation and manual synchronization are recorded in prior project history.
- JVM fixtures cover day-only precision, repeated occurrences, missing full-model lookup by trackId/albumId, unresolved-item accounting, non-track filtering and invalid dates. These are deterministic synthetic fixtures based on the community API model, not a newly captured live account response.
- Live account comparison, real endpoint behavior for large batches, token revocation/rate-limit recovery and physical-device periodic execution remain unverified.

## References

- Unofficial music_history method: https://ym.marshal.dev/yandex_music._client.music_history/
- MusicHistory / MusicHistoryTab / MusicHistoryGroup models: https://ym.marshal.dev/yandex_music.music_history/
- MusicHistoryItem / MusicHistoryItemData / MusicHistoryItemId models: https://ym.marshal.dev/yandex_music.music_history.music_history_item/
- HTTP OpenAPI specification: https://ym.marshal.dev/api/openapi.json
- Community reference implementation: https://github.com/MarshalX/yandex-music-api
