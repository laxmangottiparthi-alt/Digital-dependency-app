# Digital Dependency – Smart Digital Usage & Dependency Analyzer

A native Android digital-wellness application built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, **UsageStatsManager**, and **Firebase (Google Sign-In + Cloud Firestore)**.

## Key Features
1. **Onboarding & Google Sign-In**: Secure per-user authentication using Jetpack Credential Manager (`GetSignInWithGoogleOption`).
2. **Permission Setup**: Transparent explainer dialog before opening Android's official **Usage Access** settings (`Settings.ACTION_USAGE_ACCESS_SETTINGS`), with graceful fallback to manual logging when not granted.
3. **Dashboard**: Daily total screen time, wellness score ring, daily comparison vs. yesterday, study/productive vs. social/entertainment breakdown, most-used apps, and 7-day bar chart.
4. **App Usage Details**: Filter by date range or 6 categories (**Educational**, **Productivity**, **Social Media**, **Entertainment**, **Gaming**, **Other**), tap any app to manually recategorize it, or add/remove manual sessions.
5. **Smart Activity Analysis**: 6-category donut & bar charts, long sessions (45m+), rapid reopens (within 15m), daily delta %, focus-window usage, late-evening screen time, and frequently opened apps.
6. **Smart Feedback, Habits, Focus Timer & Reflection Quiz**: Constructive, non-judgmental, non-clinical suggestions based on real usage patterns, daily habits checklist, Pomodoro focus timer (25/45/60 min), and 15-question self-awareness check.
7. **Reports**: Daily, 7-day, 30-day, and custom date-range reports with trend comparison, category distribution, most-used apps ranking, wellness progress ring, and saved Cloud Firestore snapshots.
8. **Settings, Reminders & Privacy**: Optional local notification reminders (focus, breaks, daily goals, bedtime) with Android 13+ runtime permission handling and a disable-all control, Light/Dark/System theme, privacy disclosure, and permanent deletion of all stored user data.

## Project Structure (`app/src/main/java/com/example/`)
- `MainActivity.kt` – Edge-to-edge activity entry point and notification channel setup.
- `ui/DigitalBalanceRoot.kt` – Auth gate (`AppContent`) and 5-tab adaptive shell (`NavigationBar` / `NavigationRail`).
- `ui/auth/AuthManager.kt` – Google Sign-In via Credential Manager and clean sign-out.
- `ui/viewmodel/DependencyViewModel.kt` – Reactive per-user state merging Firestore streams, `UsageStatsManager` sync, analysis, and focus timer.
- `ui/screens/` – `OnboardingAuthScreen`, `PermissionSetupDialog`, `NewDashboardScreen`, `AppUsageScreen`, `ActivityAnalysisScreen`, `ReportsScreen`, `SettingsPrivacyScreen`.
- `ui/components/` – Reusable Material 3 cards, score rings, weekly bar chart, category donut & bar charts.
- `usage/UsageStatsCollector.kt` – Official `UsageStatsManager` / `UsageEvents` collection and automatic app categorization.
- `domain/DependencyAnalyzer.kt` – Pattern analysis, wellness scoring, non-clinical feedback generator, and date-range report builder.
- `data/model/AppModels.kt` – Firestore models with 6 categories and safe defaults.
- `data/remote/FirestoreRepository.kt` – Named-database Cloud Firestore repository with per-user paths and server timestamps.
- `notifications/ReminderReceiver.kt` – Optional daily `AlarmManager` reminders and notification helper.
- `firestore.rules` & `firestore.test.js` – Zero-trust per-user Firestore security rules and local emulator test suite.

## Setup & Testing Guide
1. **Open the Project**: Open this folder in Android Studio (JDK 21 / AGP 9.x).
2. **Firebase Configuration**: Ensure `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` match your Firebase project with **Google Sign-In** enabled in Authentication and **Cloud Firestore** enabled using `firestore.rules`.
3. **Grant Usage Access on Device/Emulator**:
   - Launch the app and sign in with Google.
   - Tap **Set up Usage Access** on the Dashboard (or **Settings → Grant**).
   - Select **Digital Dependency** in Android's *Usage Access* list and enable it.
   - Return to the app — stats sync automatically (you can also tap the refresh icon on the Dashboard).
4. **Testing Without Usage Access**:
   - In the **Apps** tab, tap the **+** button to log manual sessions across categories and see the Dashboard, Analysis, Smart Feedback, and Reports update live.
5. **Testing Optional Reminders**:
   - Open **Settings → Notifications**, toggle any reminder (grant notification permission when prompted on Android 13+), or tap **Send test reminder**.
6. **Testing Data Deletion**:
   - Open **Settings → Delete all stored data** to permanently erase all user records from Cloud Firestore.
7. **Running Firestore Security Rule Tests**:
   ```bash
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```

## Privacy Note
Digital Dependency collects only aggregate app usage duration, launch counts, categories, habits, notes, and report snapshots inside each signed-in user's private Firestore space. It **never** collects passwords, messages, keystrokes, contacts, or private app content, and does **not** diagnose addiction or medical conditions.