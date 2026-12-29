# DocuMed

Production **subscription SaaS Android application** built for independent health & aesthetic practitioners to manage appointments, cloud-backed clinical/session photo records, patient balances, and one-tap WhatsApp reminders.

## Key Features
- **Appointment Scheduling:** Calendar and appointment management with one-tap WhatsApp reminders.
- **Cloud Photo Records:** Structured patient profiles with cloud-stored session photos and clinical notes.
- **Account & Balance Tracking:** Per-patient balances, payment tracking, and history.
- **SaaS Subscription Billing:** Integrated subscription lifecycle backed by serverless Firebase Cloud Functions and MercadoPago SDK.

## Tech Stack
- **Mobile & UI:** Kotlin, Jetpack Compose, Material 3, Android SDK, Coroutines
- **Architecture & DI:** Clean Architecture / MVVM, Hilt
- **Cloud & Services:** Firebase (Auth, Cloud Firestore, Cloud Storage, Crashlytics), MercadoPago subscription backend (Cloud Functions)
- **Testing:** Unit test suite (10 test files)

## Local Setup
1. Clone the repository and open it in Android Studio.
2. Place your Firebase Android config file at `app/google-services.json` (excluded from version control via `.gitignore`).
3. Build and run via Android Studio or `./gradlew assembleDebug`.
