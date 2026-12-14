# HANDOFF: Stage 1 (setup, theme, navigation, database, add/edit medicine)

Status: written, NOT yet compiled or tested.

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
