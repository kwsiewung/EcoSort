# EcoSort

EcoSort is a Kotlin and Jetpack Compose Android project for TMT3703. It offers a searchable Waste Guide, nearby centre discovery and recycling records.

## Run on Android Studio

1. Extract the ZIP. In Android Studio, select **Open** and choose the EcoSort folder containing `settings.gradle.kts`.
2. Set **Gradle JDK** to **JDK 17** in **Settings → Build, Execution, Deployment → Build Tools → Gradle**. Install **Android SDK Platform 35** and sync Gradle.
3. Choose the **app** configuration and an Android 14 / API 34 emulator with Google APIs. Click **Run**.
4. The first launch opens AccountActivity. Choose **Continue as guest** to access existing local records without signing in. About EcoSort is in My profile.

## Try the Waste Guide

- Search for **plastic bottle**. Open **Plastic drink bottle** to see its image, material, preparation instructions and orange-bin guidance for Malaysia.
- Switch **Region** to **Singapore**. The detail shows a blue bin for accepted mixed recyclables. Switch to **Kuching** to see guidance based on the local bin label where a colour has not been verified.
- Clear the search, select **Metal**, then open **Aluminium drink can**. Choose **Log Metal** to open a record with the Metal category preselected.
- Search for **broken glass**, **milk carton**, **USB charging cable** and **shirt** to check the alternative routes.
- On the Malaysia guide, the Paper, Plastic, Metal and Glass categories show the matching common bin illustration. Read each item’s route for exceptions such as plastic film, cookware and broken glass. E-waste and Textiles have their own categories. The Singapore option covers guide information; Nearby Centres uses local centre data.

## Edit the guide

The `WasteGuideActivity.kt` file handles the list, filters and expandable details. The `WasteGuideRepository.kt` file defines all 54 entries and the bin route for each supported region. Thumbnails live in `app/src/main/res/drawable-nodpi/` as Android-compatible WebP files. An entry's `image` property points to its drawable.

## Email accounts and data ownership

Keep the existing application ID, signing key and installation to retain local data. Do not uninstall or clear storage during an upgrade. The original Room database (ecosort.db), profile and reminders preferences and files/photos remain the guest workspace. Members have separate UID-scoped databases, preferences and photo directories. Logging out clears the active session and pauses reminders. The same verified account can reopen its local workspace on this device. Guest records remain visible to all guest users on this device.

The named EcoSortMembers Firebase app uses the existing Firebase project options. The default Firebase app retains the original anonymous identity for existing guest backups. New guests use local storage. A verified member can explicitly copy guest records and available photos. This is a copy, never a move. Duplicate record IDs are skipped. No profile or schedule is transferred.

## Firebase setup for the project owner

1. Use the team's existing app/google-services.json registered for com.ecosort.app. Keep credentials private.
2. In Firebase Authentication, enable Email/Password and review the verification and reset email templates. Keep legacy anonymous sign-in enabled if guest backups are in use.
3. Create Cloud Firestore if necessary. Review firestore.rules against the team's live rules before deploying. Merge any other required collection rules. Editing this repository does not publish rules.
4. Profiles use users/{uid}. After email verification the app attempts to sync display name, avatar and favourite category. Pending local edits retry on a later online login. Passwords go only to Firebase Authentication.
5. My profile → Cloud backup replaces the account snapshot after confirmation. Restore adds missing IDs only. Backups hold up to 200 records. Photos and notification schedules stay on the current device.
6. Account deletion requires password reauthentication and confirmation. The cloud documents are removed before the Auth account, then the local member workspace is cleared. These steps are not a single cross-service transaction. Retry if interrupted. This operation does not remotely erase offline copies on other devices or guest originals.

## Manual acceptance checklist

These are manual checks, not passed test results. Use disposable accounts and fictional records.

- [ ] Update in place. Open guest mode and compare the old record count, units, photo previews, avatar and favourite with the previous installation.
- [ ] Check the landing page, login and registration at normal and large font sizes. Open the keyboard and scroll to every action.
- [ ] Try a blank name, malformed email, short password, mismatched passwords, duplicate email, wrong password and offline submission. Verify retry and password visibility.
- [ ] Create account A. Choose an avatar, try continuing without verification, resend the email and complete verification from the inbox.
- [ ] Decline guest import and check that A starts with its own records. Copy guest records later from My profile. Repeat and verify no duplicate IDs. Guest photos and originals must remain unchanged.
- [ ] Edit A's profile. Check sync, sign out, restart and sign back in. Verify automatic login on subsequent cold launch.
- [ ] Add one fictional photo record to A. Test History filtering and backup/restore with test data only.
- [ ] Enable a test reminder for A. Sign out, check Back cannot reopen A, and verify B does not see A's data or receive its reminders. Verify B's backup is separate.
- [ ] Check password reset email, then change password using the current password. Check old credentials fail and new credentials work.
- [ ] Verify guest mode after sign-out still shows the original records. Switch back to A and check saved reminders and photos.
- [ ] On a disposable account only, cancel deletion, try a wrong password, then confirm permanent deletion. Check the account and its cloud documents are removed. Check other users and guest records are intact.

## Before user evaluation and submission

- Nearby Centres still uses fictional sample centres. Replace them with verified locations and accepted materials before participant testing. Test location permission, location failure, local CRUD and the camera on your target device.
- Build an installable APK and a signed release bundle, and verify the APK on a clean API 34 emulator. Add your group's Git repository URL to this README.
- Each group member should review, implement and commit their own contribution. Document generated assets and AI assistance in the report.

## Guidance sources

- [Malaysia KKR guide, page 49](https://www.kkr.gov.my/sites/default/files/2023-09/BUKU-PANDUAN-LATEST-2023.pdf#page=49)
- [Singapore NEA recycling FAQs](https://www.nea.gov.sg/docs/default-source/our-services/waste-management/recycling-faqs.pdf)
- [Malaysia DOE household e-waste collection guidance](https://ewaste.doe.gov.my/about/where-can-i-discharge-recycle-e-waste/)

## Navigation and location

The bottom bar links Home, Guide, Log, Centres and History. The home avatar opens My profile. In Nearby centres, use the device location or enter Kuching for the offline demo. Other searches depend on Android geocoding. Distances are straight-line estimates.

## Recycling Reminders (scheduled notifications)

Open **Profile → Recycling Reminders** (`RemindersActivity`). Turn reminders on, pick Daily or Weekly, a day and a time, then tap **Save changes**.

- `ReminderScheduler` uses **WorkManager** (`work-runtime-ktx` 2.9.1) to schedule a repeating `ReminderWorker`. It keeps running when the app is closed and survives a reboot.
- `ReminderWorker` reads the Room records, builds a message with `ReminderMessages` (no records, 3+ days since the last record, or a count of records in the last 7 days) and posts it on the `recycling_reminders` channel. Tapping it opens Add Record.
- Android 13+ asks for the `POST_NOTIFICATIONS` permission when you save with reminders on. If it is declined, the screen explains and links to the system notification settings.
- **Send Test Notification** runs the same worker once so you can demonstrate it without waiting.
- Settings are stored in per-workspace SharedPreferences and validated before saving (time must be HH:mm).
- Known limits: WorkManager timing is approximate (Doze and battery saver can delay it by minutes) and a force-stopped app does not deliver reminders until it is opened again.
