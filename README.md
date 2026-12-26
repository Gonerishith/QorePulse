 <div align="center">

# QorePulse

**Your personal health, sleep, vitals, and fitness companion for Pebble Qore 2 and Pebble Halo.**

A privacy-focused Android application built with Kotlin and Jetpack Compose.

[![Latest Release](https://img.shields.io/github/v/release/Gonerishith/QorePulse?label=Release&color=0EA5E9)](https://github.com/Gonerishith/QorePulse/releases/latest)
[![Android](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4)](https://developer.android.com/compose)
[![Storage](https://img.shields.io/badge/Storage-Local%20Only-10B981)](#-privacy--data-storage)

[**Download Latest APK**](https://github.com/Gonerishith/QorePulse/releases/latest) · [GitHub Repository](https://github.com/Gonerishith/QorePulse) · [Report an Issue](https://github.com/Gonerishith/QorePulse/issues)

</div>

---

## 📖 About QorePulse

**QorePulse** is a native Android companion application designed for Pebble Qore 2, Pebble Halo, and compatible Android Health Connect data sources.

Built using Kotlin and Jetpack Compose, QorePulse brings health information, sleep insights, activity tracking, smartwatch diagnostics, and personalized wellness features into one modern interface.

The project prioritizes privacy by storing application data locally on the user's device instead of relying on a centralized cloud database.

### 🎯 Our Goals

- Provide a clean and modern health dashboard.
- Bring daily activity, sleep, and vital information together.
- Support local health-data storage.
- Offer useful smartwatch connectivity and diagnostics.
- Deliver reliable application updates through GitHub Releases.
- Keep improving the Android experience.

---

## ✨ Features

### ❤️ Health & Fitness

- Health Connect integration with read-only health data access.
- Daily steps, distance, and calorie tracking.
- Heart rate and resting heart rate.
- Heart rate variability (HRV).
- Blood oxygen (SpO₂).
- Respiratory rate and temperature.
- VO₂ max and body metrics.
- Health history and trend charts.
- Background health-data synchronization.

### 😴 Sleep Tracking

- Sleep duration and sleep scores.
- Sleep stage breakdown.
- Overnight vital information.
- Weekly sleep trends.
- Sleep timers and wind-down reminders.
- Sleep and vitals dashboard.

### 🏃 Sports Mode

- Built-in catalog of 89 sports modes.
- Live workout session tracking.
- Workout duration and calorie estimation.
- Optional step counting.
- Optional GPS route tracking.
- Live BLE heart-rate information when available.
- Local workout history.

### ⌚ Smartwatch & Bluetooth

- Bluetooth Low Energy device scanning.
- Nearby device discovery.
- Signal strength information.
- Battery and GATT diagnostics.
- Standard BLE telemetry parsing.
- Local device information storage.

### 📱 Home Screen Widgets

QorePulse includes five widget types:

1. Steps & Goal
2. Daily Summary
3. Sleep & Vitals
4. Sleep Score
5. Heart Rate

Widgets provide quick access to important information directly from the Android home screen.

### 🤖 Optional AI Wellness Coach

QorePulse includes an optional AI Wellness Coach powered by OpenRouter.

Features include:

- Personalized wellness briefings.
- Interactive AI conversations.
- Context based on locally available health information.
- Saved conversation history.
- Optional voice input and text-to-speech.

An OpenRouter API key must be configured at build time to enable AI requests. When used, relevant prompts and health-summary context are sent to OpenRouter over HTTPS.

### 🎨 User Experience

- Jetpack Compose and Material 3 interface.
- Modern glass-style UI components.
- Custom Inter and Outfit fonts.
- Theme and unit preferences.
- Haptic feedback.
- Dedicated screens for health, activity, sleep, vitals, devices, and workouts.

### 🔄 Automatic App Updates

QorePulse includes an in-app update system connected to the official GitHub repository.

- Checks for newer releases.
- Displays release notes and update information.
- Downloads APK updates over HTTPS.
- Verifies SHA-256 checksums.
- Checks package identity and signing certificate compatibility.
- Uses Android's official installation confirmation process.
- Preserves local application data during compatible in-place updates.

---

## 📸 Screenshots

Screenshots will be added here as the project develops.

| Home | Activity | Sleep | Vitals |
|---|---|---|---|
| Coming soon | Coming soon | Coming soon | Coming soon |

| Sports Mode | AI Coach | Devices | Widgets |
|---|---|---|---|
| Coming soon | Coming soon | Coming soon | Coming soon |

---

## 🧭 Application Screens

| Screen | Description |
|---|---|
| Home | Daily health summary and wellness overview |
| Activity | Steps, distance, calories, and workouts |
| Sleep | Sleep analysis, stages, and trends |
| Vitals | Heart rate, HRV, SpO₂, and other metrics |
| Devices | Health Connect, synchronization, BLE, and updates |
| Sports Mode | Workout selection and live tracking |
| BLE Pairing | Nearby Bluetooth devices and diagnostics |
| AI Coach | Optional AI wellness assistant |
| Vital Details | Individual health metric history |
| Profile Setup | Personal preferences and health goals |

---

## ⚙️ How QorePulse Works

QorePulse uses a local-first Android architecture.

1. **Data collection:** Reads supported health records from Android Health Connect and gathers available Bluetooth telemetry.
2. **Data processing:** Organizes health records and workout information through application repositories.
3. **Local storage:** Saves supported records in a Room database on the Android device.
4. **Background synchronization:** WorkManager schedules health-data synchronization.
5. **User interface:** Jetpack Compose displays health information through reactive application state.
6. **Updates:** The application checks GitHub for newer signed releases and verifies downloaded APK files before installation.

---

## 🏗️ Architecture

QorePulse follows an MVVM-style architecture with manual dependency injection.

```text
                 QorePulse Android App
                          |
                  Jetpack Compose UI
                          |
                     QoreViewModel
                          |
                    AppContainer
                          |
       +------------------+------------------+
       |                  |                  |
   Health Data        Local Storage       Services
       |                  |                  |
  Health Connect        Room DB          GitHub Updates
  WorkManager           DataStore         OpenRouter AI
  BLE GATT              Preferences       APK Verification
  Sports Tracking       Local Files
```

### Main Architecture Components

- **UI:** Jetpack Compose screens and components.
- **ViewModel:** Manages application state and user interactions.
- **Repositories:** Handle health data, devices, updates, and exports.
- **Room:** Stores structured local health and workout records.
- **DataStore:** Stores user preferences and settings.
- **WorkManager:** Handles scheduled background synchronization.
- **Services:** Handle BLE diagnostics, AI requests, and update operations.

---

## 🛠️ Technology Stack

| Technology | Purpose |
|---|---|
| Kotlin 2.4.21 | Main programming language |
| Jetpack Compose | Android user interface |
| Material 3 | UI components and design |
| Android Gradle Plugin 9.1.1 | Android build system |
| Gradle 9.3.1 | Build automation |
| Room 2.7.0 | Local SQLite database |
| DataStore 1.1.7 | Local preferences |
| Health Connect 1.1.0 | Health-data integration |
| WorkManager 2.12.0 | Background tasks |
| Kotlin Coroutines 1.10.2 | Asynchronous operations |
| Coil 2.7.0 | Image loading |
| JUnit & Robolectric | Automated testing |

---

## 🔐 Privacy & Data Storage

Privacy is an important part of QorePulse.

The application is designed without user accounts or a centralized cloud database for personal health records.

### Local Storage

| Component | Purpose |
|---|---|
| Room Database | Health records, workouts, devices, and sync logs |
| DataStore | Profile information, preferences, and update settings |
| SharedPreferences | Sleep timer settings |
| Local JSON File | AI Coach conversation history |
| App Cache | Temporary update APK downloads |

### Privacy Principles

- No mandatory user account or login.
- No centralized cloud database for personal app data.
- Health Connect access is read-only.
- Local application data is stored on the device.
- Android Auto Backup is disabled.
- Optional AI requests use OpenRouter when configured and invoked.
- GitHub is used for application releases and update information.

**Important:** Uninstalling the application removes its private local data. Health records stored independently in Health Connect remain there.

---

## 🚀 Download & Installation

### Latest Release

**QorePulse v1.1.0 — Build 2**

[**Download QorePulse APK**](https://github.com/Gonerishith/QorePulse/releases/latest)

### Installation Steps

1. Open the GitHub Releases page.
2. Download the latest QorePulse APK.
3. Open the downloaded APK on your Android device.
4. Allow installation from the relevant source if Android requests permission.
5. Complete the application setup.
6. Grant the required Health Connect permissions.

**Minimum Android version:** Android 8.0 (API 26).

### Important Note for Older Test Builds

Early test builds used a different debug signing certificate. If an older debug build cannot be updated in place, uninstall it before installing the permanently signed v1.1.0 release. Future releases must use the same permanent signing certificate to preserve update compatibility and local data.

---

## 🔄 Automatic Updates

QorePulse uses its own GitHub repository for publishing updates.

**Repository:** `Gonerishith/QorePulse`

The update process:

1. A developer publishes a new release.
2. GitHub Actions builds and signs the APK.
3. The release APK and `latest.json` are published.
4. QorePulse checks the update manifest.
5. The app downloads the newer APK.
6. The APK is checked for integrity and signing compatibility.
7. Android displays its official installation confirmation.

Android requires user approval for ordinary APK installation. QorePulse does not silently install updates.

### Update Manifest

The application reads update information from:

```text
https://raw.githubusercontent.com/Gonerishith/QorePulse/main/latest.json
```

A fallback manifest is also published with GitHub Releases.

---

## 🤖 Automated Builds with GitHub Actions

QorePulse uses two workflows in the root `.github/workflows/` directory.

### 1. Build & Validate

`build-apk.yml`

- Builds the release APK.
- Validates the permanent signing configuration.
- Checks package identity and version information.
- Verifies the APK signature.
- Calculates SHA-256.
- Uploads the build as a temporary Actions artifact.

### 2. Release & Publish

`release-apk.yml`

- Builds the release APK.
- Uses the permanent signing keystore.
- Verifies the APK signature and certificate.
- Publishes the APK to GitHub Releases.
- Generates the SHA-256 checksum.
- Updates `latest.json` in the main branch.

### Required GitHub Actions Secrets

The release workflow uses these repository secret names:

```text
KEYSTORE_BASE64
STORE_PASSWORD
KEY_PASSWORD
KEY_ALIAS
```

**Never publish or commit actual secret values, signing passwords, or keystore files.**

---

## 👨‍💻 Developer Setup

### Requirements

- Android Studio.
- JDK 17.
- Android SDK 37.
- Git.
- Internet connection for dependency downloads.

### Clone the Repository

```bash
git clone https://github.com/Gonerishith/QorePulse.git

cd QorePulse
```

### Optional AI Coach Configuration

Copy `.env.example` to `.env` and configure:

```properties
OPENROUTER_API_KEY=your_openrouter_api_key_here
```

This is optional. Do not commit your actual API key.

### Build Debug APK

Windows:

```powershell
.\gradlew.bat :app:assembleDebug
```

Linux/macOS:

```bash
./gradlew :app:assembleDebug
```

### Run Unit Tests

```bash
./gradlew :app:testDebugUnitTest
```

### Build a Signed Release APK

A valid release keystore and the required environment variables must be configured locally.

```bash
export KEYSTORE_PATH=/path/to/your-release.jks
export STORE_PASSWORD=your_store_password
export KEY_PASSWORD=your_key_password

./gradlew :app:assembleRelease
```

The release signing alias is `upload`.

Never commit private signing files or passwords.

---

## 📁 Project Structure

```text
QorePulse/
│
├── .github/
│   └── workflows/
│       ├── build-apk.yml
│       └── release-apk.yml
│
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/
│       │   │   ├── data/
│       │   │   │   ├── ai/
│       │   │   │   ├── ble/
│       │   │   │   ├── db/
│       │   │   │   ├── health/
│       │   │   │   ├── model/
│       │   │   │   ├── prefs/
│       │   │   │   ├── repository/
│       │   │   │   ├── sports/
│       │   │   │   └── update/
│       │   │   ├── ui/
│       │   │   │   ├── components/
│       │   │   │   ├── screens/
│       │   │   │   └── theme/
│       │   │   └── widget/
│       │   └── res/
│       └── test/
│
├── gradle/
│   └── libs.versions.toml
│
├── .env.example
├── .gitignore
├── build.gradle.kts
├── settings.gradle.kts
├── gradlew
└── README.md
```

---

## ⚠️ Current Limitations

- CSV and JSON export logic exists, but export controls are not currently exposed in the Devices screen.
- Full application backup and restore are not implemented.
- Sports Mode workouts are stored locally and are not written back to Health Connect.
- Proprietary Pebble companion protocols are not implemented.
- AI Coach requires an OpenRouter API key to make AI requests.
- No open-source license file currently exists in the repository.

---

## 🗺️ Roadmap

Planned improvements include:

- [ ] Add real application screenshots.
- [ ] Improve health-data visualization.
- [ ] Add full local backup and restore.
- [ ] Expose CSV and JSON export controls.
- [ ] Improve workout tracking.
- [ ] Expand automated testing.
- [ ] Improve smartwatch integration.
- [ ] Add a suitable open-source license if the project owner chooses to do so.

---

## 🤝 Contributing

Contributions, suggestions, and bug reports are welcome.

1. Fork the repository.
2. Create a feature branch.
3. Make your changes.
4. Test your changes.
5. Submit a Pull Request.

Please preserve the project's privacy-first approach and avoid committing API keys, passwords, keystores, or other sensitive configuration.

---

## 📄 License

No `LICENSE` file is currently present in this repository.

Until the project owner adds a license, standard copyright applies and no explicit permission to reuse, distribute, or modify the project is granted.

---

## 👨‍💻 Developer

**QorePulse**

Developed by **Gonerishith**

- GitHub: [@Gonerishith](https://github.com/Gonerishith)
- Repository: [QorePulse](https://github.com/Gonerishith/QorePulse)
- Releases: [Latest Version](https://github.com/Gonerishith/QorePulse/releases/latest)
- Issues: [Report a Problem](https://github.com/Gonerishith/QorePulse/issues)

---

<div align="center">

**QorePulse**

*Your health. Your data. Your device.*

</div>
