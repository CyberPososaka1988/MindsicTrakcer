# Follow-up: целостность данных, время, CSV и backup/restore

Дата: 2026-12-26  
Репозиторий: CyberPososaka1988/MindsicTrakcer  
Ветка: feature/yandex-music-history  
Проверенный code SHA: 8496f1c4eda3732cb814e2dc5cf96b6f24897309  
PR #2: Open, Draft, не объединён; base fix/androidx-api36-aar-metadata.

Этот документ дополняет первый комплексный аудит (TECHNICAL_AUDIT_2026-12-26.md). Предыдущий аудит не изменён. Проверялись исправления, относящиеся к сохранности записей, временной семантике и восстановлению базы; повторный полный аудит всего приложения не выполнялся.

## Результат по замечаниям

### 1. Временная модель

Подтверждённая семантика источников:
- CSV импортирует дату и время без гарантированного UTC offset. Парсер сохраняет LocalDateTime; он не конвертирует это значение в UTC и не разрешает неоднозначное локальное время в произвольный instant.
- Для импортированной mood-записи timeZoneId задаётся текущей системной зоной во время импорта. Это контекст импорта, а не доказательство исходной зоны, в которой пользователь создал запись.
- История Yandex Music в текущем адаптере имеет точность календарного дня. Точное время воспроизведения, порядок событий внутри дня и played duration не синтезируются.
- Сопоставление на уровне дня остаётся календарным, а не сравнением точных instant.

Внесено: добавлен parser unit test для offsetless значений на дате перехода к летнему времени (30.03.2025 02:30) и на осеннем overlap (26.10.2025 02:30). Тест проверяет неизменность wall-clock представления.

Ограничение остаётся: тест подтверждает парсер, но не разрешает неизвестную исходную timezone CSV и не доказывает переносимость календарной даты между разными зонами. Автоматическая конвертация старых записей в UTC намеренно не выполняется: исходных offset-данных нет. Сопоставление с day-only Yandex history не позволяет делать выводы о событиях внутри одного дня.

### 2. CSV identity / dedup

Изменено в MoodImportRepository.kt:
- При исправлении строки сохраняется существующее правило поиска по имени исходного файла, номеру строки и локальной дате-времени.
- Если fingerprint изменился, importer пытается обновить найденную запись через DAO UPDATE IGNORE.
- Если новый fingerprint уже занят другой записью, прежняя запись больше не удаляется. Конфликт учитывается как duplicate; старое наблюдение сохраняется.

Это намеренно консервативная политика: равенство времени и метрик не доказывает, что два наблюдения являются одним реальным событием.

Добавлен тест: MoodImportRepositoryTest.correctedFingerprintCollisionRetainsPreviousObservationWithoutDeleting. Он подменяет DAO proxy, имитирует результат UPDATE IGNORE = 0 и проверяет, что вызывается только update, без удаления.

Граница проверки: тест проверяет решение на DAO boundary, но не является полноценным импортом через настоящую Room-БД. Идентификаторы исходного экспорта по-прежнему не содержат универсальный стабильный ID события; неоднозначные строки нельзя дедуплицировать без риска.

### 3. Room migration 1→2

Подтверждённый дефект исходной миграции: SQL удалял строки с совпадающим deduplication_key, оставляя минимальный rowid. Совпадение ключа само по себе не доказывает идентичность событий.

Исправлено в MindsicDatabase.kt:
- вместо удаления дополнительных строк их ключи получают суффикс #migration-preserved:<rowid>;
- после сохранения всех строк создаётся уникальный индекс;
- destructive migration не добавлена.

Добавлен тест: MindsicDatabaseMigrationTest.migrationPreservesRowsWithCollidingLegacyKeys. Он проверяет сформированные SQL-команды и отсутствие DELETE.

Граница проверки: тест структурный и не запускает миграцию на Android SQLite/Room. Экспортированные Room schema snapshots и migration instrumentation matrix пока не добавлены.

### 4. Restore и прерванное восстановление

Изменено в MindsicDatabase.kt:
- если после прерывания операции остался .previous, старый файл сохраняется до фактического открытия новой базы через Room;
- на startup Room schema/identity validation выполняется на IO dispatcher только в recovery-сценарии;
- если Room не открывает восстановленную базу, код возвращает .previous;
- при обычном запуске без незавершённого Restore сохраняется прежняя ленивая инициализация БД.

Таким образом, одного PRAGMA integrity_check больше недостаточно для удаления rollback-копии: новую базу должна открыть Room.

Граница проверки: код и автоматическая сборка проверены; end-to-end restore, аварийное завершение процесса в каждой точке file swap и повторное открытие на физическом устройстве не проверялись.

### 5. Backup API 26–28 и настройки DataStore

Изменено в DatabaseBackupManager.kt:
- Android 10+ продолжает использовать VACUUM INTO;
- API 26–28 теперь создают временную копию пары SQLite DB+WAL внутри Room-транзакции;
- перед копированием фиксируется SQLite read snapshot;
- WAL объединяется только во временной копии;
- проверяются отсутствие busy, полное количество checkpointed frames и PRAGMA integrity_check;
- live database не заменяется этим временным снимком.

Подход учитывает WAL end-mark/checkpoint semantics SQLite: checkpoint не может произвольно пройти за границу активной read transaction. Справка SQLite: https://www.sqlite.org/wal.html.

Совместимость старых архивов: если в manifest format v1 отсутствует syncInterval, Restore использует текущее значение DataStore, а не перезаписывает его значением по умолчанию. На чистой установке применяется прежний default.

Граница проверки: API 26–28 runtime/эмулятор, нагрузка параллельной записи и crash-injection tests не выполнялись. Это не заявление о полной end-to-end проверке резервного копирования.

## CI и APK

На code SHA 8496f1c4eda3732cb814e2dc5cf96b6f24897309:

| Запуск | Событие | Результат |
|---|---|---|
| #218 | Push | Success |
| #219 | Pull request | Success |

Оба запуска прошли AAR metadata, AndroidX/Compose audit, unit tests, Debug APK assembly и upload. Push run #218 загрузил:
- MindsicTrakcer-debug, artifact ID 17928067017, размер 19,562,385 bytes;
- MindsicTrakcer-build-diagnostics, artifact ID 17928740237, размер 10,676 bytes.

Артефакты GitHub Actions имеют ограниченный срок хранения (до 2027-01-09). Это Debug APK, не подписанный Release APK.

## Что остаётся непроверенным или неполным

- Полноценные Room migration instrumentation tests и schema snapshots.
- Полный CSV import/Room round-trip на повторных и исправленных файлах.
- Backup/restore round-trip и аварийное прерывание на каждой стадии, особенно на API 26–28.
- Перенос резервной копии на другое устройство.
- Физические сессии TECNO CAMON 30 / Android 16; этот follow-up не является проверкой устройства.
- Исходный полный пользовательский документ ТЗ не находится в текущем дереве Git. Сверка выполнена по сохранённой технической спецификации V2, completion plan и traceability, без восстановления отсутствующего текста по догадкам.
- Парольное шифрование backup, описанное в V2, в этой серии не реализовано; пользовательская настройка последнего распоряжения — не раздувать общую security-модель. Это отдельный функциональный пункт, а не доказательство утечки или дефект текущей целостности архива.
- Остальные неполные функции исходной концепции (Insights Engine, Personal Baseline, Music Eras, markers CRUD, rules editor/runner, experiments, notifications, reports UI/export, calendar, configurable dashboard и прочее) остаются частью основного плана разработки.

## Коммиты исправлений

- 00549e813986d71c90d7a656a8b313a650cd2925 — collision-preserving migration, DST parser coverage, Room validation before rollback cleanup.
- f6131fb40e88da7b0ab17f5b4a7b3cdc30f59386 — Room validation on IO.
- 1393915a4eb489ed53582ee9a661893620169ae0 — preserve sync interval for old manifests.
- ca679bb70c713759a1166f21ec972b07f000cde1 — API 26–28 DB+WAL snapshot.
- b3af6ca199ee2866208b77e92b3d39747b186fc2 — verify complete WAL checkpoint.
- c2848bf60978dc1bff44d5ebad1cbf47e1f51420 — retain lazy normal Room startup.
- 4f598c748715f8ef7b9a557e8c76a9484993a35b — preserve prior CSV row on corrected-key collision.
- 8496f1c4eda3732cb814e2dc5cf96b6f24897309 — targeted unit test for CSV collision policy.
