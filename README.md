# Drink Inventory & Pickup

A four-screen Kotlin Multiplatform app (Android demo target). You add drinks, generate a QR code for each one, and scan the code with the camera to record a pickup, which takes one unit off stock. All data is stored in a local Room database.

| Screen | What it does |
|---|---|
| **Add Drink** | A validated form: name, item ID (unique), price, HSN code (text), quantity. The item code `HSN:ITEM_ID` is generated automatically. |
| **Inventory** | Lists drinks with their stock. You can view, edit (same form), delete (with confirmation) and show each drink's QR code. |
| **Scan QR** | CameraX live preview plus ML Kit. Each deliberate scan takes off 1 unit and saves a pickup record in **one transaction**. |
| **Pickup History** | Newest first: drink name, item ID, scanned code, quantity and time. You can open the QR code of any record. |

## Tech stack
- Kotlin Multiplatform: the `shared` module holds models, validation, Room, the repository and ViewModels.
- Jetpack Compose with Material 3, in the `androidApp` module.
- Room 2.7 (KMP) with the bundled SQLite driver.
- CameraX and Google ML Kit Barcode Scanning (QR only).
- ZXing, used to generate QR images.
- MVVM: Compose screens → ViewModels (StateFlow) → `DrinkRepository` interface → Room DAO.

## Project layout
```
shared/src/commonMain/kotlin/com/example/drinkinventory/
  model/        Drink, Pickup, DrinkInput, results, ItemCode, Price, DrinkValidator
  data/local/   Room entities, InventoryDao (transactional pickup), AppDatabase
  data/repository/ DrinkRepository (interface) + LocalDrinkRepository (Room)
  data/remote/  DrinkRemoteDataSource: interface for a future API
  viewmodel/    DrinkForm / Inventory / Scan / PickupHistory ViewModels
shared/src/androidMain/  createAppDatabase(context)
androidApp/src/main/kotlin/com/example/drinkinventory/android/
  camera/  CameraPreview (CameraX) + QrCodeAnalyzer (ML Kit)
  qr/      QrCodeGenerator (ZXing)
  ui/      screens + shared components
  navigation/ bottom-nav graph
  DrinkApp.kt  AppContainer (manual DI)
```

## Build & run
Requirements: a recent Android Studio (2025.1.3 or newer, for AGP 8.13) with JDK 17+ (the bundled JBR works) and Android SDK 36. You need a **physical Android phone** (API 24+) with a camera. An emulator also works if you set its back camera to *VirtualScene* or *Webcam*.

**Android Studio:** open the folder, wait for Gradle sync, choose the `androidApp` run configuration and press Run.

**Command line (Windows):**
```bash
set JAVA_HOME=C:\Program Files\Android\Android Studio\jbr
gradlew :androidApp:installDebug          # build + install on the connected device
gradlew :shared:testDebugUnitTest         # validation / item-code unit tests
gradlew :androidApp:connectedDebugAndroidTest   # demo script against real Room (needs a device)
```
On macOS or Linux, use `./gradlew` and `export JAVA_HOME=...`.

The APK is created at `androidApp/build/outputs/apk/debug/androidApp-debug.apk`.

## How to test QR scanning (demo script)
You need two screens. Show the QR code on a second device or a laptop, or take a screenshot of it and display it on another screen, then scan it with the phone running the app.

1. **Add Drink:** Name `Cola`, Item ID `COLA-500`, Price `40`, HSN `0402`, Quantity `2`, then tap **Add Drink**. You see a success snackbar, and the item code shows as `0402:COLA-500`. The leading zero is kept.
2. **Inventory:** the Cola card shows **Stock: 2**. Tap **QR**. The dialog shows the QR code with `0402:COLA-500` underneath it.
   - To scan it with the same phone, screenshot the dialog and open the screenshot on another device. Or open the app on a second device, add the same drink, and show its QR there.
3. **Scan QR:** allow camera access and point the camera at the code. You hear a short **beep** and see **Picked up: Cola, Remaining stock: 1**. A failed scan plays a lower error tone instead. Holding the camera on the code does **not** count it again, because scanning pauses until you tap **Scan next**.
4. Tap **Scan next** and scan again. You see **Remaining stock: 0**.
5. Tap **Scan next** and scan a third time. You see **Out of stock**, and nothing changes.
6. **History:** shows exactly **2 records**, newest first. Tap **View QR** on a record to see the code that was scanned.
7. **Unknown code:** generate any QR with the text `9999:UNKNOWN`, for example with an online QR generator, and scan it. You see **Unknown item**. A QR with plain text or a URL, such as `hello`, shows **Invalid QR code**. In both cases stock and history stay the same.
8. **Persistence:** swipe the app away from Recents (or use `adb shell am force-stop com.example.drinkinventory`) and reopen it. Cola still shows stock 0 and History still has 2 records.
9. **Camera denied:** deny the permission (or revoke it in Settings). The Scan screen explains the problem and offers *Allow camera* and *Open settings*.
10. **Edit regenerates the QR:** edit Cola and change HSN to `2202`. The item code becomes `2202:COLA-500` and the QR updates. The old printed QR now scans as *Unknown item*. Old history records still show `0402:COLA-500`.

The automated test `PickupFlowTest` runs steps 1–7 and 10 against a real Room database on the device.

## Design notes
- **Item code** = `HSN:ITEM_ID`. HSN must be 2–8 digits. Item ID may contain only `[A-Za-z0-9_-]`, so the code can never contain a second `:`. That makes it unambiguous: one split, and both parts are validated.
- **HSN is stored as `TEXT`**, so `0402` stays `0402`.
- **Price is stored as `Long` paise.** A float would cause rounding errors.
- **Item ID is unique** through a `UNIQUE` index with `NOCASE` collation. `COLA-500` and `cola-500` count as duplicates.
- **Pickup transaction:** `InventoryDao.recordPickup` is a `@Transaction`. It finds the drink by code, runs `UPDATE … SET quantity = quantity - 1 WHERE id = ? AND quantity > 0` (which can never go negative), and inserts the pickup. If anything throws, both writes are rolled back.
- **One count per scan:** `ScanViewModel` is a small state machine, `Ready → Processing → Result → (Scan next) → Ready`. It accepts a code only on `compareAndSet(Ready, Processing)`, so repeated frames of the same QR are ignored. The analyzer also skips frames while not Ready.
- **History survives edits and deletes:** each pickup row stores a snapshot of the name, item ID and item code. There is no foreign key cascade.
- **API-ready:** ViewModels depend only on the `DrinkRepository` interface. `data/remote/DrinkRemoteDataSource` is the place to add a backend: write a `SyncingDrinkRepository` (Room first, then sync) and change one line in `AppContainer`.
