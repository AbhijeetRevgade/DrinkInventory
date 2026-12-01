# Interview Notes: Drink Inventory & Pickup App

## 1. 30-second pitch
> "It's a Kotlin Multiplatform app with Android as the target. You add a drink, the app makes an item code `HSN:ITEM_ID` and shows it as a QR. Scanning that QR with CameraX + ML Kit deducts one unit and writes a pickup record **in a single Room transaction**. All business logic, validation, Room and ViewModels live in the shared module; Android only owns the UI, camera and QR rendering. Screens talk to a `DrinkRepository` interface, so an API can be added later without touching the UI."

## 2. Architecture (MVVM)
```
Compose Screen ──events──▶ ViewModel ──suspend/Flow──▶ DrinkRepository (interface)
      ▲                        │                              │
      └──── StateFlow ◀────────┘                    LocalDrinkRepository
                                                             │
                                                  InventoryDao (Room, @Transaction)
                                                             │
                                                     SQLite (bundled driver)
```
- **shared/commonMain** (platform-independent): models, `DrinkValidator`, `ItemCode`, `Price`, Room entities/DAO/database, repository, 4 ViewModels.
- **shared/androidMain**: only `createAppDatabase(context)`, because the file path needs an Android Context.
- **androidApp**: Compose screens, navigation, CameraX, ML Kit analyzer, ZXing QR generator, `AppContainer` (manual DI).

**Why MVVM?** The ViewModel survives rotation, exposes state as `StateFlow`, and has no Android View references. That means it can live in common code (androidx `lifecycle-viewmodel` is KMP).

**Why manual DI and not Hilt/Koin?** There is one database and one repository. A 10-line `AppContainer` is simpler to read and has no annotation processing. I'd move to Koin if the graph grew, because Koin is KMP-friendly and Hilt is Android-only.

## 3. Key decisions & the "why" (most likely questions)

### Q: How do you guarantee stock and history stay consistent?
`InventoryDao.recordPickup()` is `@Transaction`:
1. `SELECT` the drink by item code. Not found → `UnknownItem`, nothing written.
2. `UPDATE drinks SET quantity = quantity - 1 WHERE id = ? AND quantity > 0`. If 0 rows changed → `OutOfStock`.
3. `INSERT` the pickup.

If step 3 throws, Room rolls back step 2. The `quantity > 0` condition in SQL means stock **can't go negative** even under concurrent writes, because the check and the decrement happen atomically. That is better than read-check-write in Kotlin.

### Q: The camera reads the same QR 30 times a second. How do you count it once?
`ScanViewModel` is a state machine: `Ready → Processing → Result → (user taps "Scan next") → Ready`.
- Only `_state.compareAndSet(Ready, Processing)` accepts a code. It is atomic, so two frames arriving together can't both pass.
- The analyzer also has an `AtomicBoolean enabled` that drops frames when the state is not Ready. That saves battery and CPU.
- "Deliberate scan" = the user explicitly re-arms the scanner. Trade-off: if you tap *Scan next* while still pointing at the same QR, it counts again, which is intended. An alternative is a cooldown or "same code within N seconds" rule, but an explicit button is more predictable for a demo.

### Q: Why is the item code `HSN:ITEM_ID`, and why is it unambiguous?
- HSN is validated as digits only (2–8). Item ID allows only `[A-Za-z0-9_-]`, so **neither part can contain `:`**. The code splits at exactly one `:`, and `ItemCode.parse()` re-validates both parts.
- The same object builds and parses the code, so the format is defined in one place.
- Scanned text that doesn't parse → `InvalidCode`. It parses but isn't in the DB → `UnknownItem`. These are two separate error messages, as the spec requires.

### Q: Why store HSN as text?
HSN codes like `0402` have meaningful leading zeros. An `Int` would turn them into `402`, and the QR would stop matching. It is also an identifier, not a number: you never do math on it.

### Q: How do you store price?
As `Long` **minor units (paise)**. `40.50` → `4050`. Floating point can't represent 0.1 exactly, so you get errors like `0.1 + 0.2 = 0.30000000000000004`. The regex `^[0-9]{1,9}(\.[0-9]{1,2})?$` rejects negatives, letters, more than 2 decimals and commas.

### Q: How is item ID uniqueness enforced?
In two layers:
1. A friendly pre-check (`getDrinkByItemId`) gives a clear "already exists" message.
2. The real guarantee is a `UNIQUE` index on `item_id` with `COLLATE NOCASE`. If a race slips past the pre-check, the insert throws and I map that to `DuplicateItemId`.

`item_code` also has a unique index, which makes lookup on scan an indexed query.

### Q: What happens to the QR when HSN or item ID is edited?
`itemCode` is **never typed by the user**. It is derived (`DrinkInput.itemCode`) and re-saved on every update. QR images are generated on demand from the saved code (`remember(itemCode)`), so a new code means a new QR automatically. Old printed QRs then scan as *Unknown item*, which is correct: they no longer represent the item. `createdAt` is preserved on edit.

### Q: How does history stay readable after an item is deleted?
The `pickups` table **snapshots** `drinkName`, `itemId` and `itemCode` at scan time. There is deliberately **no foreign key with cascade**. `drinkId` is nullable and only informational. This is the same reason an invoice keeps the price you paid, not today's price. The "View QR" on history shows the code that was *actually scanned*.

### Q: How would you add an API later?
- ViewModels depend only on the `DrinkRepository` **interface**.
- `DrinkRemoteDataSource` is already defined (fetch, upsert, delete, uploadPickup).
- Plan: a `SyncingDrinkRepository` that is **offline-first**. It writes to Room (the single source of truth for the UI), then queues the sync, for example with a `sync_status` column plus WorkManager. Swap it in `AppContainer`, and the UI doesn't change.
- I'd use Ktor for the client because it is multiplatform.
- Conflicts: the server should own stock. A pickup is sent as an event ("picked 1 of X at T"), not as "set stock = N", so offline scans from 2 devices merge correctly.

### Q: Why Kotlin Multiplatform here if only Android ships?
The brief requires it, and the split is real. All the logic (validation, DB, transaction logic, ViewModels) is in `commonMain` and could serve iOS by adding `iosArm64()` plus an iOS `createAppDatabase`. Platform-only parts: camera, ML Kit and QR rendering. On iOS those would be AVFoundation/Vision.

### Q: How does Room work in KMP?
Room 2.7+ supports KMP. You need:
- `@ConstructedBy(AppDatabaseConstructor::class)` with an `expect object`. The Room compiler generates the `actual`, which is why `-Xexpect-actual-classes` is set.
- KSP per target (`kspAndroid`).
- `BundledSQLiteDriver`, so the same SQLite version runs on every platform.
- DAOs use `suspend` and `Flow`. No `LiveData`, because that is Android-only.

### Q: How does the UI update when data changes?
DAO queries return `Flow<List<…>>`. Room re-emits on every table change. The ViewModel converts with `stateIn(viewModelScope, WhileSubscribed(5000), null)`, and Compose reads with `collectAsStateWithLifecycle()`. `null` means loading, as opposed to an empty list. `WhileSubscribed(5000)` keeps the flow alive through rotation but stops it when the screen is gone.

### Q: State vs one-time events?
- **State** (`StateFlow`): form fields, errors, scan state. It is re-rendered and survives recomposition.
- **Events** (`Channel` → `receiveAsFlow`): snackbars like "Saved" or "Duplicate". They are shown once and not replayed on rotation.

### Q: Camera details?
- `PreviewView` inside `AndroidView`. `ProcessCameraProvider.bindToLifecycle`, so the camera releases automatically on pause or leave.
- `ImageAnalysis` with `STRATEGY_KEEP_ONLY_LATEST`: if ML Kit is slow, old frames are dropped.
- ML Kit is restricted to `FORMAT_QR_CODE`, which is faster and gives fewer false reads.
- **Always `imageProxy.close()`** in `addOnCompleteListener`. Otherwise CameraX stops delivering frames, a classic bug.
- **Scan sound:** `ToneGenerator` (built in, no audio file). There is a short beep on success and a lower "NACK" tone on errors. The ViewModel emits a one-time `scanCompleted` event through a `Channel`, so the beep plays exactly once per scan and doesn't replay when you return to the screen. That's why it isn't driven by state.
- Permission: `rememberLauncherForActivityResult(RequestPermission())`. If denied, show a message with *Allow* and *Open settings*. The app re-checks on resume, for when the user comes back from Settings.

### Q: How is the form reused for Add and Edit?
There is one `DrinkFormScreen` and one `DrinkFormViewModel(repository, drinkId: Long?)`. `null` = add, otherwise it loads and edits. The ViewModel key is `drink-form-$id`, so add and edit don't share an instance. Validation is the same code path for both.

### Q: Testing?
- `DrinkValidatorTest` (commonTest, 8 tests): required fields, price and quantity rules, leading zeros, item code parse/build.
- `PickupFlowTest` (androidTest, in-memory Room): the exact demo script (2 → 1 → 0, then out of stock, 2 history records, newest first), unknown and invalid codes leave everything unchanged, case-insensitive duplicate, edit regenerates the code, and history survives delete.
- `clock: () -> Long` is injected into the repository, so tests control timestamps.

## 4. Known limitations / what I'd do next (say these proactively)
- No database migrations yet (version 1, schema exported to `shared/schemas`). The next schema change needs a `Migration` or an auto-migration.
- Quantity per pickup is always 1. The schema already has a `quantity` column, so a multi-unit pickup is easy to add.
- No search or filter in the inventory, and no paging (fine for a demo, so I'd add Paging 3 for large lists).
- Sharing or printing the QR (export a PNG through a share intent) would be useful for real use.
- Haptic or sound feedback on a successful scan.
- UI tests with Compose testing, and a fake `DrinkRepository` to unit test ViewModels with `kotlinx-coroutines-test`.
- Optional: a torch toggle and tap-to-focus in the scanner.

## 5. Quick vocabulary cheat sheet
| Term | One-liner |
|---|---|
| KMP | Share Kotlin code across platforms; `expect`/`actual` for platform bits |
| `@Transaction` | Room runs the whole method in one SQLite transaction (all or nothing) |
| `StateFlow` | Hot flow that always has a current value; ideal UI state |
| `Channel` | One-time events, consumed once |
| `compareAndSet` | Atomic "if the value is X, set it to Y". Used to make scanning idempotent |
| `collectAsStateWithLifecycle` | Collects only while the screen is at least STARTED |
| CameraX `ImageAnalysis` | Delivers frames to an analyzer on a background executor |
| HSN | Harmonized System of Nomenclature: Indian GST product classification code |
| Minor units | Store money as integer paise/cents |
| Snapshot / denormalization | Copy data into history so it doesn't depend on mutable rows |
