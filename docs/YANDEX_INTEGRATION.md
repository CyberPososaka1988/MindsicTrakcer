# Yandex Music integration decision

The Yandex adapter is a contract, not an active integration.

The researched reverse-engineered client describes its interface as unofficial/undocumented. Its history response is organized into day tabs (`YYYY-MM-DD`) containing grouped tracks. It does not expose a guaranteed timestamp for each individual play in the documented model.

Consequences:

- Do not infer exact play time from the order of tracks in a day group.
- Do not infer actual played duration from track duration.
- Do not treat refetching the same track as another listen event.
- Do not fabricate event IDs, timestamps or listen events.
- Only enable music correlations after the account response exposes sufficient temporal granularity and a stable deduplication basis.

The `YandexMusicDataSource` interface and `TimePrecision` enum keep the application model ready to distinguish exact event time, day-only history and unknown precision. `UnverifiedYandexMusicDataSource` deliberately reports the source unavailable until an account-level test is possible.
