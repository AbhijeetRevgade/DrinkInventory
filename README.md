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

## Quick demo (testing QR scan)
You need a second screen (another phone or laptop) to display the QR code while your phone scans it.

1. **Add a drink:** In **Add Drink**, enter Name `Cola`, Item ID `COLA-500`, Price `40`, HSN `0402`, Quantity `2`, and tap **Add Drink** (creates code `0402:COLA-500`).
2. **Show the QR code:** Open **Inventory**, tap **QR** on the Cola card, and display that QR code on a second screen (for example, via screenshot).
3. **Scan to pick up:** Open **Scan QR**, allow camera permission, and scan the code. Each scan plays a beep, reduces stock by 1, and pauses until you tap **Scan next**.
4. **Check results & history:** Scanning when stock reaches `0` shows **Out of stock** without changing data; **Pickup History** lists every pickup newest first.

For automated verification on a connected device, `PickupFlowTest` exercises the full inventory and pickup flow against Room.
