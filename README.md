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
- **Requirements:** Android Studio with JDK 17+, Android SDK 36, and a physical Android device (API 24+) with a camera (or an emulator with a VirtualScene/Webcam camera).
- **Android Studio:** Open the project folder, wait for Gradle sync, select `androidApp`, and click **Run**.
- **Command line (Windows):**
  ```bash
  gradlew :androidApp:installDebug                # Build and install on a connected device
  gradlew :shared:testDebugUnitTest               # Run shared unit tests
  gradlew :androidApp:connectedDebugAndroidTest   # Run PickupFlowTest against Room on a device
  ```
  *(Use `./gradlew` on macOS or Linux.)*

## Steps to test QR scanning
Display the QR code on a second screen (another phone or laptop) so your phone's camera can scan it.

1. **Add a drink (2 units):** Open **Add Drink**, enter Name `Cola`, Item ID `COLA-500`, Price `40`, HSN `0402`, Quantity `2`, and tap **Add Drink** (creates code `0402:COLA-500`).
2. **Generate its QR code:** Open **Inventory**, confirm stock shows **2**, tap **QR** on the Cola card, and display that QR code on a second screen (e.g., via screenshot).
3. **Scan twice (2 → 1 → 0):** Open **Scan QR**, allow camera permission, and scan the code. Stock drops to **1**. Tap **Scan next** and scan again—stock drops to **0**.
4. **Verify pickup history:** Open **Pickup History** and confirm there are **exactly 2 records**, newest first.
5. **Third scan (out of stock):** Return to **Scan QR**, tap **Scan next**, and scan the same code a third time. Verify it shows **Out of stock** and stock/history do not change.
6. **Unknown QR code:** Scan a QR code not in inventory (for example, `9999:UNKNOWN`). Verify it shows **Unknown item** and stock/history stay unchanged.
7. **Persistence after restart:** Close the app completely from Recents (or run `adb shell am force-stop com.example.drinkinventory`) and reopen it. Verify stock is still **0** and **Pickup History** still contains the **2 records**.
