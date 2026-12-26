# QorePulse

**QorePulse** is an advanced, high-performance Android health, sleep, and fitness companion application built with **Jetpack Compose**, **Material 3 (Liquid Glass & Frozen Glass UI)**, **Health Connect**, **Room Database**, **WorkManager**, and **OpenRouter AI (Free Models)**. Designed specifically to pair with Pebble Qore 2 and Pebble Halo smartwatches via Bluetooth Low Energy (BLE), QorePulse provides holistic health insights, advanced sleep stage breakdowns, 7-day trend charts, and an interactive personal AI Wellness Coach.

---

## ✨ Key Features

- **Liquid Glass & Frosted Glass Design (M3)**: Immersive Arctic frost backgrounds, frosted matte glass cards, custom vector rings, and dynamic time-of-day hero headers.
- **Health Connect Integration**: Secure, local read-only synchronization of steps, heart rate, resting HR, HRV, SpO₂, body/skin temperature, respiratory rate, sleep stages, and active workouts.
- **Bluetooth Low Energy (BLE) Companion**: Real-time GATT scanning, live heart rate streaming, battery telemetry, and automated background sync workers.
- **Interactive AI Wellness Coach**: Powered by free OpenRouter models (`openrouter/free` + `:free` fallbacks) with local chat history persistence (`ai_coach_history.json`), voice input support, quick health/food prompt chips, and playful interactive mini-games/trivia when you're bored.
- **Home Screen App Widgets**: 5 customizable Liquid Glass home screen widgets (Steps & Goal, Daily Summary Bento, Sleep & Vitals Bar, Sleep Score Dial, and Heart Rate Trends) with instant sync support.
- **In-App GitHub Updates**: Check, download, and install signed GitHub releases directly inside the app.

---

## 🛠️ Architecture & Tech Stack

- **UI Framework**: Jetpack Compose, Material 3, Navigation Compose.
- **Concurrency**: Kotlin Coroutines & Flows (`collectAsStateWithLifecycle`).
- **Persistence**: Room Database (local offline-first caching) & DataStore (preferences & chat history).
- **Background Processing**: WorkManager for reliable periodic background sync and AI Coach check-ins.
- **AI Integration**: OpenRouter API (`BuildConfig.OPENROUTER_API_KEY`) using zero-cost free model routers.

---

## 🚀 Getting Started

1. Clone the repository.
2. Open the project in Android Studio.
3. Set your `OPENROUTER_API_KEY` in the AI Studio Secrets panel.
4. Build and run on an Android device or emulator (API 26+).
