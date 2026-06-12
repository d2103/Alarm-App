# Alarm App

A full-featured Android alarm clock application developed as a group project during an internship. The app provides four essential time-management tools: **Alarms**, **World Clock**, **Stopwatch**, and **Timer**, all accessible via a bottom navigation bar.

## Features

### Alarm
- Create, edit, and delete one-time or repeating alarms
- Custom ringtone selection via the system ringtone picker
- Repeat on specific days of the week
- Toggle alarms on/off with a switch
- Next alarm preview with countdown display
- Lock-screen alarm with full-screen ringing activity
- Snooze (+5 minutes) and Dismiss options
- Auto-stop after 2 minutes if no action is taken
- Persistent notification with dismiss/snooze actions
- Automatic reschedule for repeating alarms

### World Clock
- Add cities/timezones from 45+ preset locations across Asia, Europe, Americas, Australia, and Africa
- Searchable timezone picker with real-time filtering
- Displays current time with AM/PM period
- Shows time difference relative to local time
- Real-time clock updates every second
- Long-press to delete with confirmation dialog

### Stopwatch
- Start, pause, and resume functionality
- Lap recording with lap number, lap time, and total elapsed time
- Lap statistics: previous, fastest, slowest, and average lap times
- Visual progress bars for lap comparison
- 10ms precision (updates every 5ms)

### Timer
- Hours/minutes/seconds number pickers (0–23h, 0–59m, 0–59s)
- Quick-preset chips: 1, 3, 5, 10, 15, 20 minutes
- Start, pause, resume, and reset functionality
- Circular progress bar showing remaining time
- Alarm sound + vibration when timer finishes
- Auto-stop ringtone after 30 seconds

## Screenshots

| Alarm Interface | Editing Alarm | World Clock |
|:---:|:---:|:---:|
| ![Alarm Interface](screenshots/alarm%20app%20interface.png) | ![Editing Alarm](screenshots/editing%20alarm.png) | ![World Clock](screenshots/timezone%20interface.png) |

| Stopwatch | Stopwatch Laps | Timer | Timezone Picker |
|:---:|:---:|:---:|:---:|
| ![Stopwatch](screenshots/stopwatch%20interface.png) | ![Lapping](screenshots/lapping.png) | ![Timer](screenshots/timer%20interface.png) | ![Selecting Timezones](screenshots/selecting%20timezones.png) |

## Tech Stack

- **Language:** Java
- **Minimum SDK:** Android 9 (API 28)
- **Target SDK:** Android 15 (API 36)
- **Architecture:** MVVM (ViewModel + LiveData)
- **Database:** Room (SQLite ORM)
- **UI:** Material Design 3 (BottomNavigationView, Chips, CardView, ConstraintLayout)
- **Dependency Management:** Version Catalog (`libs.versions.toml`)
- **Build System:** Gradle with Kotlin DSL

## Project Structure

```
app/src/main/java/com/example/alarm/
├── model/
│   ├── database/        # Room DAOs and Database classes
│   ├── entities/        # Data entities (Alarm, WorldClock, TimezoneInfo)
│   └── repository/      # Repository layer for data access
├── receiver/            # BroadcastReceivers (alarm trigger, notification actions)
├── services/            # Foreground services (AlarmService, TimerService)
├── utils/               # Utility classes
├── view/
│   ├── activities/      # MainActivity, AddAlarmActivity, AlarmRingingActivity, TimezoneSelectorActivity
│   ├── adapters/        # RecyclerView adapters
│   └── fragments/       # AlarmFragment, StopwatchFragment, TimerFragment, WorldClockFragment
└── viewmodel/           # ViewModels for each feature
```

## Prerequisites

- Android Studio (Hedgehog or later)
- Java 11+ (JDK)
- Android SDK (compileSdk 36)

## Getting Started

1. **Clone the repository:**
   ```bash
   git clone https://github.com/yourusername/Alarm-App.git
   ```

2. **Open in Android Studio:**
   - Select `File > Open...` and navigate to the project directory
   - Wait for Gradle sync to complete

3. **Build and run:**
   - Connect an Android device (or start an emulator) running Android 9+ (API 28+)
   - Click the **Run** button or use `Shift+F10`

   Alternatively, build from the command line:
   ```bash
   ./gradlew assembleDebug
   ```
   The APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Permissions

| Permission | Purpose |
|---|---|
| `WAKE_LOCK` | Keep screen on during alarm |
| `RECEIVE_BOOT_COMPLETED` | Restore alarms after device reboot |
| `VIBRATE` | Vibration on alarm/timer |
| `FOREGROUND_SERVICE` | Run alarm and timer services |
| `SCHEDULE_EXACT_ALARM` | Exact alarm scheduling (Android 12+) |
| `POST_NOTIFICATIONS` | Show notifications (Android 13+) |
| `USE_FULL_SCREEN_INTENT` | Full-screen alarm intent |
| `ACCESS_NOTIFICATION_POLICY` | Bypass Do Not Disturb |

## Acknowledgments

This project was developed by a group of interns as a hands-on learning experience in Android development. Special thanks to our mentors and supervisors for their guidance and support.
