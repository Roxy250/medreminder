# HANDOFF: Stage 1 (setup, theme, navigation, database, add/edit medicine)

Status: built and tested by user, 2026-12-14.

## Files
- settings.gradle.kts, build.gradle.kts, gradle.properties, gradle/libs.versions.toml, Gradle wrapper
- app/build.gradle.kts, app/proguard-rules.pro, app/src/main/AndroidManifest.xml
- app/src/main/java/com/yourname/medreminder/
  - MedReminderApp.kt, MainActivity.kt
  - data/: Medicine.kt, MedicineDao.kt, AppDatabase.kt, MedicineRepository.kt
  - ui/theme/: Theme.kt, Type.kt
  - ui/navigation/AppNavHost.kt, ui/common/Formatting.kt
  - ui/medicines/: MedicineListScreen.kt, MedicineListViewModel.kt
  - ui/edit/: EditMedicineScreen.kt, EditMedicineViewModel.kt, PickerDialogs.kt
- app/src/main/res/: strings, colors, themes, icons

## Versions
AGP 9.5.3, Gradle 9.9.4, Kotlin 2.4.21, KSP 2.3.15, Compose BOM 2026.12.00,
Room 2.8.5, Navigation 2.10.2, Lifecycle 2.11.1, Activity 1.13.0.
minSdk 26, targetSdk 37, compileSdk 37.1.

## Decisions
- Room 2.8.x rather than Room 3 (well-established API).
- No DI library; objects live in MedReminderApp.
- Dose times are local minute-of-day; dates are epoch days.
- One daily schedule per medicine (no weekdays or intervals).
- Delete is a soft delete (isDeleted), so history and sync keep the record.
- Medicines have uuid and updatedAt for Stage 5 sync.
- allowBackup=false; backup comes in Stage 5.
- DataStore, WorkManager and AlarmManager are added when first needed.
- No destructive migrations. Database changes need a migration from version 1;
  schemas are exported to app/schemas (keep that folder).

## Before Play Store
- Replace "yourname" in the package name. It cannot change after publishing.

## Pending bugs
- None known. Fill in after testing.
- Limitation: an unsaved form is lost if Android kills the app in the background.

---

# HANDOFF: Stage 2 (scheduling, notifications, Given button)

Status: written, NOT yet compiled or tested. Version 0.2.0 (code 2).

## New files (paths under app/src/main/java/com/yourname/medreminder/)
- data/DoseLog.kt
- reminder/: DoseSchedule.kt, DoseScheduler.kt, DoseNotifier.kt, Receivers.kt
- ui/medicines/DueCards.kt
- app/src/main/res/drawable/ic_notification.xml

## Changed files
AppDatabase.kt, MedicineDao.kt, MedReminderApp.kt, MainActivity.kt, list and edit
screens/ViewModels, AndroidManifest.xml, strings.xml, libs.versions.toml,
app/build.gradle.kts (adds androidx.core 1.19.1, DataStore 1.3.0)

## Decisions
- Database version 2, manual migration 1 to 2 (adds dose_logs).
- One alarm for the next dose; DoseScheduler.sync() notifies what became due
  since the last check, then re-arms. Called on app open, alarm, save, delete.
- setAlarmClock when exact alarms are allowed, otherwise an inexact alarm.
- Doses more than 12 hours overdue are not notified.
- Due card in the app (with confirmation) backs up the notification button.

## For Stage 3
- Reschedule after reboot, app update, clock and time zone changes.
- Record and show missed doses, including those while the phone was off.
- Ring after the set time (default 30 min) if not Given.
- Guided permission screens, including full-screen and battery settings.

## Pending bugs / limitations
- Reminders stop after a reboot or app update until the app is opened.
- Scheduling logic (DoseSchedule.kt) has no automated tests yet (Stage 6).

---

# HANDOFF: Stage 2 update (version 0.3.0)

Status: written, NOT yet compiled or tested.

- Database version 3 (doseAmount, doseForm, stock, refillAt).
- Strength is a number plus unit; amount each time is a number plus form.
- Morning 8:00, Afternoon 12:00, Night 20:00 shortcuts, plus other times.
- Optional stock: reduced on Given; reminder at or below the chosen number.
- 0.3.1: Morning/Afternoon/Night buttons side by side (stacked for large text).
- Decided for Stage 3: alarm 30 min before a window ends (9:30, 13:30, 21:30).
  Assumed for other times: 30 min after the dose time.
- Medicine search: assessed only, not implemented. Awaiting decision.
