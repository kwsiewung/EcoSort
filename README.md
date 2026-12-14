<div align="center">

<img src="app/src/main/ic_ecosort-playstore.png" width="112" alt="EcoSort app icon" />

# 🌱 EcoSort

### Sort smarter. Recycle better. Live greener.

A mobile recycling companion designed to make responsible waste management easier, more accessible, and part of everyday life.

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-3DDC84?style=flat-square&logo=android&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Firebase](https://img.shields.io/badge/Firebase-FFCA28?style=flat-square&logo=firebase&logoColor=black)
![Room](https://img.shields.io/badge/Room-Database-287D59?style=flat-square)
![SDG 12](https://img.shields.io/badge/SDG_12-Responsible_Consumption-BF8B2E?style=flat-square)

[Explore Features](#-key-features) · [Download APK](https://github.com/kwsiewung/EcoSort/releases) · [Getting Started](#-getting-started) · [Architecture](#-system-architecture)

**Universiti Malaysia Sarawak (UNIMAS) · TMT3703 · Android Group Project**

</div>

---

## 🌍 About EcoSort

EcoSort is a native Android application that helps users identify appropriate recycling routes, record their recycling activities, discover nearby collection points and build sustainable habits through reminders.

The project supports **United Nations Sustainable Development Goal 12 — Responsible Consumption and Production**, particularly **Target 12.5**, which focuses on reducing waste through prevention, reduction, recycling and reuse.

EcoSort combines an illustrated, approachable interface with local data persistence and optional Firebase cloud backup. Its core features can operate without a Firebase connection.

## ✨ Key Features

| Feature | Description |
| :--- | :--- |
| 🏠 **Home** | Illustrated welcome experience, sustainability information and quick navigation. |
| ♻️ **Waste Guide** | Search and filter 54 waste entries with preparation instructions, material categories and collection guidance for Malaysia, Kuching and Singapore. |
| 📍 **Nearby Centres** | GPS or manual location search with straight-line distance estimates to sample recycling centres. |
| 📸 **Recycling Records** | Create, edit and delete records, select categories and units, and attach photos using the camera or photo picker. |
| 📊 **Recycling History** | Review recorded activities, quantities and recycling totals. |
| 🔔 **Smart Reminders** | Schedule daily or weekly notifications and send a test notification. |
| 👤 **Personal Profile** | Customise nickname, avatar and favourite recycling category. |
| ☁️ **Cloud Backup & Restore** | Back up and restore recycling record data using Firebase Anonymous Authentication and Cloud Firestore. |

## 🎨 User Interface & Experience

EcoSort uses a nature-inspired visual identity with illustrated clay-style assets, rounded content cards, colour-coded recycling routes and a friendly mascot. The redesigned interface prioritises readability, consistent navigation and clear action controls.

- Six primary destinations: Home, Guide, Centres, Add, History and Profile.
- Illustrated waste categories and collection routes.
- Visible text labels alongside recycling colours.
- Consistent buttons, feedback messages and confirmation dialogs.
- Profile avatar previews and accessible interaction cues.

<!-- APP SCREENSHOT GALLERY
Add real screenshots to docs/screenshots/ before uncommenting this section.

## 📱 App Screenshots

| Home | Waste Guide | Nearby Centres |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home.png" width="230" /> | <img src="docs/screenshots/guide.png" width="230" /> | <img src="docs/screenshots/centres.png" width="230" /> |

| Add Record | History | Profile |
| :---: | :---: | :---: |
| <img src="docs/screenshots/add-record.png" width="230" /> | <img src="docs/screenshots/history.png" width="230" /> | <img src="docs/screenshots/profile.png" width="230" /> |

| Recycling Reminders | Waste Details | Edit Profile |
| :---: | :---: | :---: |
| <img src="docs/screenshots/reminders.png" width="230" /> | <img src="docs/screenshots/waste-details.png" width="230" /> | <img src="docs/screenshots/edit-profile.png" width="230" /> |
-->

## 🛠️ Technology Stack

| Layer | Technology |
| :--- | :--- |
| Programming language | Kotlin |
| UI framework | Jetpack Compose, Material 3 |
| Local database | Room 2.6.1 |
| Local preferences | SharedPreferences |
| Cloud database | Firebase Cloud Firestore |
| Authentication | Firebase Anonymous Authentication |
| Background tasks | Android WorkManager 2.9.1 |
| Location | Google Play Services Location, Android Geocoder |
| Asynchronous operations | Kotlin Coroutines |
| Build system | Gradle Kotlin DSL, KSP |
| Development environment | Android Studio, JDK 17 |
| Android compatibility | Minimum API 26 · Target API 34 · Compile API 35 |

## 🏗️ System Architecture

The application uses Activity-based Compose screens, shared UI components and dedicated data-access classes. Local storage supports everyday use, while Firebase provides optional record backup.

```mermaid
flowchart TD
    U[User] --> UI[Jetpack Compose Activities]
    UI --> G[Waste Guide Repository]
    UI --> P[User Profile Repository]
    UI --> R[Recycling Record Logic]
    UI --> L[Location Tracker]
    UI --> W[Reminder Scheduler]
    G --> D[Local Waste Guide Data]
    P --> S[SharedPreferences]
    R --> DB[(Room Database)]
    R --> PH[Local Photo Storage]
    R --> B[Cloud Backup and Restore]
    B --> A[Firebase Anonymous Auth]
    B --> F[(Cloud Firestore)]
    L --> GPS[GPS / Android Geocoder]
    W --> WM[WorkManager]
    WM --> N[Android Notifications]
    WM --> DB
```

### Data Storage

| Data | Storage |
| :--- | :--- |
| Waste guide entries | Local repository |
| Recycling records | Room database |
| Attached photos | Local device storage |
| Profile and reminder settings | SharedPreferences |
| Record backup snapshot | Cloud Firestore |

## 📂 Project Structure

```text
EcoSort/
├── app/
│   ├── build.gradle.kts
│   ├── google-services.json         # Local Firebase configuration (optional)
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/ecosort/app/
│       │   ├── WelcomeActivity.kt
│       │   ├── WasteGuideActivity.kt
│       │   ├── WasteGuideRepository.kt
│       │   ├── NearbyCentresActivity.kt
│       │   ├── AddRecordActivity.kt
│       │   ├── RecyclingHistoryActivity.kt
│       │   ├── ProfileActivity.kt
│       │   ├── UserProfileRepository.kt
│       │   ├── EcoProfile.kt
│       │   ├── Records.kt
│       │   ├── RecordOptions.kt
│       │   ├── RemindersActivity.kt
│       │   ├── ReminderScheduler.kt
│       │   ├── EcoDesign.kt
│       │   └── Screens.kt
│       └── res/                    # Icons, illustrations and resources
├── gradle/wrapper/
├── firestore.rules
├── build.gradle.kts
├── settings.gradle.kts
├── gradlew
├── gradlew.bat
└── README.md
```

## 📥 Download & Installation

Visit the [GitHub Releases page](https://github.com/kwsiewung/EcoSort/releases) to check for an available APK.

1. Download the APK attachment from a published release.
2. Transfer it to an Android device running Android 8.0 or later.
3. Open the APK and allow installation from the trusted source if prompted.
4. Install and launch EcoSort.

If no APK has been published yet, build the application using the instructions below.

## 🚀 Getting Started

### Prerequisites

- Android Studio
- JDK 17
- Android SDK Platform 35
- Android device or emulator (API 26 or later; API 34 with Google APIs recommended for testing)
- Git

### 1. Clone the repository

```bash
git clone https://github.com/kwsiewung/EcoSort.git
cd EcoSort
```

### 2. Open and run

Open the project root in Android Studio, set the Gradle JDK to 17, sync Gradle, select the `app` configuration and run it on an emulator or connected device.

### 3. Build a debug APK

Windows:

```powershell
.\gradlew.bat assembleDebug
```

macOS / Linux:

```bash
bash gradlew assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

## ☁️ Firebase Configuration

Firebase is optional for local features but required for cloud backup and restore.

1. Create or open a project in the [Firebase Console](https://console.firebase.google.com/).
2. Register an Android app with package name `com.ecosort.app`.
3. Download `google-services.json` and place it inside `app`.
4. Enable Anonymous Authentication and create a Cloud Firestore database.
5. Review and publish the included `firestore.rules` to restrict backup access to the authenticated owner.
6. Sync Gradle and rebuild the application.

> [!NOTE]
> Never commit Firebase Admin SDK service-account keys, signing keys or private credentials. The Android client configuration is not an Admin SDK private key; follow the team's configuration-sharing policy. Firestore security depends on authentication and correctly deployed security rules.

### Backup behaviour

- Backup replaces the previous cloud snapshot after confirmation and supports up to 200 records.
- Restore inserts missing record IDs.
- Attached photos and profile preferences remain local.
- Anonymous authentication does not guarantee recovery across reinstalls or different devices.

## 🧪 Testing Checklist

Use this checklist to validate a fresh build before submission or release.

- [ ] Launch the app and navigate through all six main destinations.
- [ ] Search for a plastic bottle and switch between regional waste guidance.
- [ ] Create, edit and delete a fictional recycling record.
- [ ] Test camera and photo picker access.
- [ ] Test location permission, manual location and location failure.
- [ ] Edit and save a profile, then reopen the app.
- [ ] Schedule a reminder and send a test notification.
- [ ] Verify Firebase backup and restore using fictional records.
- [ ] Check offline behaviour and error feedback.
- [ ] Install the APK on a clean test device.

## 🚧 Current Limitations & Future Improvements

EcoSort is an academic project and is not presented as a production-verified recycling service.

| Current limitation | Potential improvement |
| :--- | :--- |
| Nearby Centres uses fictional sample locations. | Replace with verified collection points and accepted materials. |
| Distances are straight-line estimates. | Add map navigation and route-based distances. |
| Regional recycling guidance may vary by collection provider. | Maintain verified, regularly updated local guidance. |
| Backup excludes local photos and profile settings. | Explore authenticated cross-device sync and media backup. |
| WorkManager reminders may be delayed by system battery restrictions. | Improve scheduling feedback and device-specific testing. |

## 🤝 Team & Development

Developed as a collaborative TMT3703 project at Universiti Malaysia Sarawak (UNIMAS).

<!-- Add confirmed team members, roles and GitHub profile links here. Do not publish student IDs or personal contact details without permission. -->

Contributions can be explored through the [commit history](https://github.com/kwsiewung/EcoSort/commits/main/) and [contributors page](https://github.com/kwsiewung/EcoSort/graphs/contributors).

For ongoing team development, use feature branches and pull requests to review changes before merging into the stable branch.

## 📚 Recycling Guidance & References

- [Malaysia KKR guide — page 49](https://www.kkr.gov.my/sites/default/files/2023-09/BUKU-PANDUAN-LATEST-2023.pdf#page=49)
- [Singapore NEA — Recycling FAQs](https://www.nea.gov.sg/docs/default-source/our-services/waste-management/recycling-faqs.pdf)
- [Malaysia DOE — Household e-waste collection guidance](https://ewaste.doe.gov.my/about/where-can-i-discharge-recycle-e-waste/)
- [Pekan Municipal Council — Recycling FAQ](https://mpp.gov.my/en/soalan-lazim/)
- [United Nations — Sustainable Development Goal 12](https://sdgs.un.org/goals/goal12)

Always follow the accepted-material labels and instructions of the actual collection point.

---

<div align="center">

**Small actions today. A greener tomorrow.** 🌱

EcoSort · Built for a more sustainable future

</div>
