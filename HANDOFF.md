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

---

# HANDOFF: Stage 3 (alarm, restart handling, permissions). Version 0.4.0

Stage 2 passed user testing on 2026-12-14. Stage 3: NOT yet compiled or tested.

## New files
- ui/alarm/AlarmActivity.kt, ui/setup/SetupScreen.kt
## Changed files
DoseLog.kt, AppDatabase.kt (v4), DoseSchedule.kt, DoseScheduler.kt, DoseNotifier.kt,
Receivers.kt, DueCards.kt, MedicineListScreen.kt, AppNavHost.kt, manifest, strings.

## Decisions
- Alarm: 90 min after 8:00, 12:00, 20:00; otherwise the chosen delay (default 30).
- Rings up to 3 times, 10 minutes apart; each ring stops after 5 minutes.
- Ringing is a looping alarm-volume notification with a full-screen screen
  (no foreground service).
- Alarm more than 1 hour overdue (phone off): quiet "Not marked" notice.
- Missed doses are recorded up to 30 days back.
- Test alarm button on the setup screen.

## Pending / limitations
- History screen is Stage 4. Medicine search (CDCI) awaiting decision.
- After a restart, alarms resume only once the phone has been unlocked.
- A force-stopped app gets no alarms until opened again.
- Play Console declaration needed for full-screen alarms (Stage 6).

0.4.1 (code review, not compiled): Setup now opens settings when an alert type is
off; deleting a medicine stops its ringing alarm; a new alarm replaces a test
alarm screen.

## Inventory update (0.5.0, database version 5)
Not compiled or tested yet. Stage 3 (0.4.1) is also still untested.

Files new: `data/StockEntry.kt` (ledger entity + `StockDao`), `ui/edit/GenericNames.kt`, `res/raw/generic_names.txt`,
`ui/detail/MedicineDetailScreen.kt`, `ui/detail/MedicineDetailViewModel.kt`.
Files changed: `data/{Medicine,DoseLog,AppDatabase,MedicineDao,MedicineRepository}.kt`, `MedReminderApp.kt`,
`reminder/DoseScheduler.kt`, `ui/edit/{EditMedicineScreen,EditMedicineViewModel}.kt`, `ui/navigation/AppNavHost.kt`,
`ui/medicines/MedicineListScreen.kt`, `ui/common/Formatting.kt`, `res/values/strings.xml`, `app/build.gradle.kts`.
Notifications and alarm code is unchanged, except that stock is now taken when a dose falls due.

Decisions
- A dose is assumed given when it falls due: the log row and the stock deduction are written in one transaction (`StockDao.recordDue`), once per dose.
- "Given" now only confirms (`givenAt`). "Not given" (`undoneAt`) puts back exactly what was taken. "Given after all" reverses that.
- `stock_entries` is append-only. Every stock change (start, dose, undo, count) adds a row and balances always equal `medicines.stock`.
- Editing a medicine never changes stock (`MedicineDao.save` keeps the stored value). Starting stock is typed only when adding. Later changes use "Count stock" on the details screen.
- A count shows app-calculated vs counted and the difference. Updating adds an ADJUSTMENT row; a matching count adds a zero-change row.
- No separate "refill" action: a new purchase is entered by counting what you have.
- Migration 4→5 adds `genericName`, `undoneAt`, `stock_entries`, and writes an INITIAL entry for every medicine that already had stock. Doses recorded before v5 have no ledger row, so undoing them returns nothing.
- Deductions stop at zero. Days left = floor(stock / (dose x times per day)). A card is highlighted at or below the buy-reminder level, or with 3 days or less left.
- Generic names: `res/raw/generic_names.txt`, one name per line, generic names only; add lines to expand. Brand name = the Name field.

Pending
- Compile and test (see checklist in chat). Medicine search with CDCI stays in Stage 4.

## UI rebuild + features (0.6.0, database version 6)
Not compiled or tested yet. Stage 3 (0.4.1) and the inventory update (0.5.0) were also not confirmed by testing.

Reminders on hold: `REMINDERS_ENABLED = false` in `reminder/DoseScheduler.kt`. No notification is posted and no alarm is set.
The Setup screen, alarm delay and test alarm are no longer reachable (code kept: `ui/setup/SetupScreen.kt`, `ui/alarm/*`, receivers).
Doses are still recorded and taken from stock: `DoseScheduler.sync()` runs when the app opens, on boot and time changes, and every 30 s while Today is on screen.
To bring reminders back: set the flag to true and add Setup back to navigation.

New screens: Today (doses by Morning/Afternoon/Night, confirm / not given / given after all, 7-day strip), Medicines, Stock (buy list, add stock, share), More (people, simple mode, backup file). Details and Edit screens updated.

Files new: `data/{People,UiPrefs,Backup}.kt`, `ui/common/Components.kt`, `ui/today/*`, `ui/stock/*`, `ui/more/*`, drawables `ic_today ic_pill ic_stock ic_more ic_check ic_dropdown ic_share`.
Files changed: `data/{Medicine,StockEntry,DoseLog,MedicineDao,AppDatabase}.kt`, `MedReminderApp.kt`, `reminder/{DoseScheduler,DoseNotifier}.kt`, `ui/theme/*`, `ui/navigation/AppNavHost.kt`, `ui/medicines/MedicineListScreen.kt` + ViewModel, `ui/edit/*`, `ui/detail/*`, `ui/common/Formatting.kt`, `res/values/strings.xml`.
Files removed: `ui/medicines/DueCards.kt`.

Decisions
- Migration 5→6 adds `people` (one blank-named person, id 1), and `medicines.personId/isPaused/expiryDate/note`. A fresh install gets the first person from a Room callback.
- A blank person name shows as "Main person". The person switcher appears only with 2+ people. A person can be removed only if they have no medicines.
- Buy list: not paused and (stock at the buy-reminder level, or 7 days or less left, or pack expiring within 30 days). Card highlight on the list: reminder level, or 3 days or less.
- Pause: sets `isPaused` and `updatedAt`; doses already recorded stay; no doses or deductions while paused or for the paused period after resume.
- Add stock writes a REFILL ledger row (or INITIAL if stock was not tracked).
- Week strip: solid = every dose confirmed, light = counted as given only, red = a dose marked not given, hollow = no doses.
- Simple mode: text 25 percent larger, no bottom bar; Today has a menu button that opens More (where it is turned off).
- Backup: one JSON file (format 1) with people, medicines, times, dose logs and stock ledger. Restore replaces everything in one transaction; an unreadable file changes nothing.
- Permissions in the manifest (notifications, exact alarm, full-screen) are unchanged for now; review before Play (Stage 6).

## 0.7.0 release candidate (database version 6, code 9)
Not compiled or tested. Adds on top of 0.6.0:
- Reminders switch in More (off by default, saved in DataStore `reminders_on`, loaded in `MedReminderApp.onCreate`; `object Reminders` replaces the old constant). When on, "Set up alerts" opens the old Setup screen (route `setup`). All Stage 3 alarm code is unchanged and still untested.
- History screen (route `history`, opened from More): last 30 days of doses for the chosen person: Given, Given late (confirmed more than 30 min after the dose time), Not given, Counted as given.
- More > About: medical disclaimer, privacy text, "Delete all data" (replaces the database with one blank person, resets the chosen person).
- Generic-name field says "Not in the list. Keep typing" when nothing matches (manual entry always works).
- `allowBackup="true"`: Android's own backup may copy app data to the user's Google account.
- Release signing from `keystore.properties` (git-ignored); unit tests for the schedule and days-of-stock maths (`./gradlew test`); `tools/rename_package.py`; `PRIVACY_POLICY.md`; `PLAY_RELEASE.md`.
Not built: Google sign-in and Drive sync (needs the owner's Google Cloud OAuth setup and extra libraries; the backup file and Android backup cover it), CDCI medicine database search (needs the owner's data download; India-only licence).
