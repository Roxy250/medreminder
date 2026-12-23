<div align="center">

# 💊 MedApp

**A calm, large-text medicine reminder and stock counter for caregivers.**
Made first for a grandmother with three doses a day.

[![Build](https://github.com/Roxy250/medreminder/actions/workflows/build.yml/badge.svg)](https://github.com/Roxy250/medreminder/actions/workflows/build.yml)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose-7F52FF?logo=kotlin&logoColor=white)
![Offline](https://img.shields.io/badge/works-offline-0A7A6C)
![Status](https://img.shields.io/badge/status-release%20candidate-orange)

</div>

---

## ✨ What it does

| | |
|---|---|
| 🗓️ **Today** | Doses grouped into Morning, Afternoon and Night. One big button to confirm, plus Not given and Given after all. A 7-day strip shows how the week went. |
| 💊 **Medicines** | Name, strength, amount per dose, times, food note, start and end date, pack expiry and a short note. Pause a medicine without deleting it. |
| 📦 **Stock that stays right** | Doses are counted when they fall due, so stock goes down by itself. Count what you really have and the app shows the difference. Every change is kept in a history that is never overwritten. |
| 🛒 **Buy list** | Low-stock and soon-to-expire medicines in one list, with days left. Add stock after a purchase, or share the list as text. |
| 👪 **Several people** | Look after more than one person, each with their own list. |
| 🕘 **History** | The last 30 days: given, given late, not given. |
| 🔔 **Reminders** *(optional)* | Notifications and a loud full-screen alarm if a dose is not marked. Off by default. Turn on in **More → Reminders**. |
| 🔤 **Simple mode** | Even larger text and only the Today screen. |
| 💾 **Backup** | Save everything to one file and restore it later. |

**Built for older eyes:** large text and buttons, simple screens, light and dark mode, dynamic colours.
**Private by design:** no account, no ads, no analytics, no internet needed. Your data stays on the phone.

> ⚠️ MedApp keeps track of medicines. It does **not** give medical advice and never suggests doses. Always follow your doctor.

## 📱 Get the app

Every push is built by GitHub:

1. Open the **Actions** tab, then the latest green **Build** run.
2. Download **MedApp-debug-apk** under *Artifacts* and unzip it.
3. Copy the `.apk` to your phone and open it (allow *install unknown apps* if asked).

For a signed release bundle, see [`PLAY_RELEASE.md`](PLAY_RELEASE.md).

## 🛠️ Build it yourself

You need Android Studio (latest stable) and JDK 21.

```bash
git clone https://github.com/Roxy250/medreminder.git
cd medreminder
./gradlew testDebugUnitTest assembleDebug     # Windows: gradlew.bat
```

The APK is in `app/build/outputs/apk/debug/`.

## 🧱 How it is built

- **Kotlin**, **Jetpack Compose**, **Material 3** (dynamic colour, dark mode)
- **MVVM** with **Room** (database v6, hand-written migrations, schemas in `app/schemas`), **DataStore**, **Coroutines / Flow**
- **AlarmManager** for dose alarms
- Only a handful of AndroidX libraries; R8 and resource shrinking on; offline first

```
app/src/main/java/…/
├── data/        Room entities, DAOs, stock ledger, backup file, people
├── reminder/    dose schedule, scheduler, notifications, alarm receivers
└── ui/          today · medicines · stock · history · more · detail · edit · theme
```

How stock works: a dose is counted as given when it is due, and stock is reduced once. Marking **Given** only confirms it. **Not given** puts back exactly what was taken. A physical count writes an adjustment line, so the history always adds up.

## 🗺️ Status and roadmap

- ✅ Medicines, stock ledger, counts, undo, buy list, people, history, backup, pause, expiry, notes, simple mode
- 🧪 Reminders and the missed-dose alarm are built and need real-phone testing
- 🔜 Medicine name search from a larger database (needs a licensed dataset)
- 🔜 Google sign-in and Drive sync (needs a Google Cloud project)
- 🔜 Play Store release: choose the final package name with [`tools/rename_package.py`](tools/rename_package.py), then follow [`PLAY_RELEASE.md`](PLAY_RELEASE.md)

## 🔐 Privacy

Everything stays on your phone. See [`PRIVACY_POLICY.md`](PRIVACY_POLICY.md).

## 📄 Licence

Not licensed yet. All rights reserved until a licence is added.
