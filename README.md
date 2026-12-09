# Phone Task Manager

**Windows Task Manager, for your Android phone.** Live CPU, memory, network, battery, storage and temperature graphs, the apps that are running and recently active, screen time and data use per app, storage and a disk speed test, every sensor, full device details, a home screen widget, battery alerts, and a week of history you can export as a spreadsheet.

- **Private by design.** The app has no internet permission, so it cannot send anything anywhere. Everything it reads stays on the phone.
- **Works on Android 8.0 (API 26) and newer**, phones and tablets, light or dark mode.
- **Current version: 2.3** (version code 5).

---

## Contents

1. [Install it on your phone](#1-install-it-on-your-phone)
2. [First run: the one permission worth giving](#2-first-run-the-one-permission-worth-giving)
3. [A tour of every screen](#3-a-tour-of-every-screen)
4. [History](#4-history)
5. [Battery alerts](#5-battery-alerts)
6. [Home screen widget](#6-home-screen-widget)
7. [Permissions, and why each one is there](#7-permissions-and-why-each-one-is-there)
8. [What Android hides from apps (and what the app does instead)](#8-what-android-hides-from-apps-and-what-the-app-does-instead)
9. [Build it yourself](#9-build-it-yourself)
10. [How the GitHub build works](#10-how-the-github-build-works)
11. [How the app works inside](#11-how-the-app-works-inside)
12. [Project layout](#12-project-layout)
13. [Tests](#13-tests)
14. [The signing key](#14-the-signing-key)
15. [Could it run on an iPhone?](#15-could-it-run-on-an-iphone)
16. [Known limits and what hasn't been tested on a real phone](#16-known-limits-and-what-hasnt-been-tested-on-a-real-phone)
17. [Version history](#17-version-history)

---

## 1. Install it on your phone

Every push to `main` builds the app on GitHub and puts the newest APK on this repo's **Releases** page, under the release called **latest**.

1. On the phone, open this repository on GitHub (signed in, since the repo is private) and go to **Releases > Phone Task Manager (latest build)**.
2. Tap **PhoneTaskManager.apk** to download it.
3. Open the downloaded file. Android will say your browser (or Files app) isn't allowed to install apps. Tap **Settings**, turn on **Allow from this source**, and go back.
4. Tap **Install**. Google Play Protect may warn that it doesn't know the app, because it didn't come from the Play Store. Choose **Install anyway** (on some phones it's under **More details**).

**Updating:** download the new APK the same way and install it over the old one. Your settings, alerts and history are kept.

**Coming from version 1.0?** Uninstall 1.0 once first. Version 2.0 switched to a fixed signing key (see [section 14](#14-the-signing-key)), and Android won't install an app over one signed with a different key. From 2.0 on, every build installs over the last.

**Other ways to install:**

- **USB from Android Studio:** turn on Developer options and USB debugging on the phone, plug it in, open the project and press **Run**.
- **adb:** `adb install -r PhoneTaskManager.apk`.

---

## 2. First run: the one permission worth giving

Most of the app works with no permissions at all. The one that unlocks the most is **Usage Access**, which Android only lets you turn on in Settings, not from a pop-up.

- Wherever a screen needs it, you'll see a card with a **Turn on Usage Access** button. It opens Android's Usage Access page.
- Find **Phone Task Manager** in the list and turn on **Permit usage access**, then come back. The app picks it up straight away.

Without it you still get live CPU, memory, battery, network, storage totals, sensors, device details and the installed app list. With it you also get which apps are running, screen time, app opens, unlocks, per-app storage size and per-app data use.

### If the switch is greyed out: "Allow restricted settings"

On **Android 13 and newer**, Android blocks a few sensitive settings for apps that weren't installed from an app store (Google calls this "restricted settings"). Android 13 applied it to accessibility and notification access; Android 15 added Usage Access to the list, and some phone makers apply it earlier. Because this app is installed from its APK, you may see the Usage Access switch greyed out, or a message like **"Restricted setting: for your security, this setting is currently unavailable"**.

To allow it, once:

1. Try to turn on Usage Access first and tap **OK** on the "Restricted setting" message. (Android only shows the option below after you've seen that message.)
2. Open the app's **App info** page. The quickest way: long-press the Phone Task Manager icon and tap **App info** (ⓘ), or tap **Open App info** on the app's Usage Access card, or go to **Settings > Apps > Phone Task Manager**.
3. Tap the **⋮** menu in the top-right corner and choose **Allow restricted settings**.
   - On some Samsung phones there's no ⋮ menu; scroll down the App info page and tap **Allow restricted settings** there.
   - On newer Samsung phones with **Auto Blocker** turned on (Settings > Security and privacy > Auto Blocker), you may need to turn Auto Blocker off first.
4. Confirm with your PIN, pattern or fingerprint.
5. Go back to the app, tap **Turn on Usage Access**, and switch it on. It now works normally.

The app's Usage Access card shows these steps itself, with an **Open App info** button, when it detects it was installed outside an app store on Android 13 or newer.

**Is it safe?** Yes, for this app:

- **It only applies to this one app.** Allowing restricted settings for Phone Task Manager doesn't change anything for any other app, and doesn't turn anything on by itself. It only lets you turn on Usage Access for it.
- **Why Android asks:** scam apps sent as download links try to trick people into granting powerful access. The extra step makes sure you meant it. Here you know where the app came from: it's built from the code in this repository by GitHub, and signed with this repository's key.
- **What Usage Access lets the app see:** which apps you used, when and for how long, and how much storage and data each one uses. It can't read your messages, photos, passwords or what's inside other apps.
- **Nothing leaves the phone.** The app has no internet permission (you can check: `AndroidManifest.xml` has no `INTERNET` line), so it can't send any of this anywhere. The only way data leaves is if you tap **Share** or **Save to Files** on the History page yourself.
- **You can undo it any time:** turn Usage Access off on the same Settings page, or uninstall the app.

---

## 3. A tour of every screen

The app uses its own dark-first design called **Pulse**: layered cards, one colour per resource (CPU, memory, network, battery, storage, thermal, apps), ring gauges, live graphs, animated numbers and a floating bottom bar with five tabs. It follows the phone's light or dark mode.

Graphs everywhere can be **dragged on** to read a past value; a marker and a label follow your finger.

### Overview

The home tab, like Task Manager's Performance tab.

- **Header:** two ring gauges for CPU and memory, plus live download and upload speed.
- **Live pill:** sets how often everything refreshes, like Task Manager's *View > Update speed*: **High (0.5 s)**, **Normal (1 s)**, **Low (4 s)** or **Paused**. A pulsing dot shows it's live.
- **Bell button:** opens [Battery alerts](#5-battery-alerts).
- **ⓘ button:** explains what needs a permission and what Android hides.
- **Resource cards:** CPU, Memory, Network, Battery, Storage and Thermal, each with its current value and a small live graph. Tap one for its full page:
  - **CPU:** big live graph, speed and core count tiles, top speed, and a per-core heat map showing how fast each core is running against its range.
  - **Memory:** live graph, used / available / total, memory status, and a bar showing how memory is split.
  - **Network:** download and upload graphs, totals since boot, connection type, and Wi-Fi details (signal in dBm and bars, link speed, frequency and band, and the network name if you allow location).
  - **Battery:** a charge ring, charging state and source, health, voltage, temperature, and a live graph of the current flowing in or out.
  - **Storage:** used and free space with a link to the Storage tab.
  - **Thermal:** Android's thermal status and headroom, and every temperature sensor the phone lets apps read.
- **Today card:** battery used and charged today, data used and a small chart. Tap it for [History](#4-history), where you can also export it.
- **Widget card:** an **Add** button that puts the [home screen widget](#6-home-screen-widget) on your home screen.

### Apps

Like Task Manager's Processes and App history tabs.

- **Active now:** apps on screen, running a background service, or used in the last 15 minutes, each with a status chip. Needs Usage Access.
- **Every installed app** below that, with:
  - a **search** box,
  - a filter: **Your apps**, **System** or **All**,
  - sort chips: **Name**, **Size**, **Screen time**, **Data · 30d** or **Recent** (the last four need Usage Access).
- **Tap an app** for its sheet: **Open**, **App info** (where Android's **Force stop** button lives), **Uninstall**, screen time, data used, a storage breakdown (app, data, cache) and details like version, install date and target Android version.

### Activity

Screen time, like Digital Wellbeing but in Task Manager style. Needs Usage Access.

- Pick **Today**, **7 days** or **30 days**.
- A stacked bar shows the top 5 apps' share of your screen time, with totals for screen time, unlocks and data.
- Below it, every app ranked by **screen time** or by **data**.

### Storage

- A donut of **apps and their data**, **other** and **free** space.
- Tiles for free, used, clearable cache and the number of apps measured.
- A **speed test**: writes and reads a temporary test file in the app's own folder and shows write and read speed in MB/s on two gauges. The file is deleted afterwards.
- **Volumes:** shown when the phone has an SD card or USB drive as well as internal storage.
- **Largest apps:** the 20 biggest apps by total size.

### Device

- **Specs:** device and maker, Android version and security patch, processor, memory, display, cameras, graphics, security (such as storage encryption), supported features and uptime. **Long-press any row to copy it.**
- **Sensors:** every sensor on the phone, each with a live mini oscilloscope of its readings.

---

## 4. History

Open it from the **Today** card on Overview. It answers "what happened today?" and "how does today compare with the week?".

- Switch between **Today** and **7 days**.
- **Battery level** over time, with the stretches when the phone was charging shaded, plus battery used, battery charged and how fast it drains per hour when unplugged.
- **Battery temperature** over time, with the peak and average.
- **Data used**, as bars per hour (Today) or per day (7 days), split into Wi-Fi and mobile.
- **Memory used** over time.

**How the readings are collected:**

- While the app is open, a reading is saved about every 4.5 minutes.
- With the app closed, a background check saves one about every 15 minutes (Android may space these out when the phone is idle; see [section 8](#8-what-android-hides-from-apps-and-what-the-app-does-instead)).
- Readings are kept for about 8 days in a small file in the app's private storage (`history.csv`). Older ones are trimmed automatically. Nothing leaves the phone.
- If the phone was off or Android skipped checks for a while, the graphs show a gap instead of drawing a misleading line across it.
- Data counters reset when the phone restarts; the app notices the reset and doesn't count it as a huge spike.
- History starts from the day you install 2.1, so the 7-day view fills up over the first week.

### Export your history

At the bottom of the History page, the **Export** card turns the readings you're looking at (today or the past 7 days) into a spreadsheet file:

- **Share** opens Android's share sheet, so you can send the file to Gmail, Drive, WhatsApp, Slack or any other app. The message also includes a short summary: battery used and charged, drain per hour, peak and average temperature, data used (Wi-Fi and mobile), and memory.
- **Save to Files** opens Android's file picker so you can save it to your phone's Downloads, Google Drive or any other folder you choose.

The file is named like `phone-history-2026-12-09-today.csv` and opens in Google Sheets, Excel or Numbers. It has one row per reading:

| Column | Meaning |
|---|---|
| Time | Local date and time of the reading (`2026-12-09 14:05`) |
| Battery % | Battery level |
| Charging | `yes` or `no` |
| Battery temp (°C) | Battery temperature, empty if the phone doesn't report it |
| Memory in use % | Share of memory in use |
| Wi-Fi and other data (MB) | Data used since the row before, on Wi-Fi and anything that isn't mobile data |
| Mobile data (MB) | Mobile data used since the row before |

The data columns add up to the period's total. Nothing is sent anywhere unless you pick an app to send it to: the app still has no internet permission. A shared copy is kept in the app's private cache only until the next export.

---

## 5. Battery alerts

Tap the **bell** on Overview. Three alerts, each with its own switch and slider:

| Alert | Range | What it does |
|---|---|---|
| **Charge limit** | 50–100% | Tells you when the battery reaches your level while charging, so you can unplug and reduce wear. |
| **Low battery** | 5–50% | Tells you when the battery drops to your level and it's not charging. |
| **Battery heat** | 35–50 °C | Tells you when the battery gets hotter than your limit. |

- **Test alert** sends a sample notification so you can see how it looks.
- On **Android 13 and newer**, the first time you switch an alert on, Android asks for permission to show notifications. If you said no, the sheet shows a card that takes you to the setting.

**How the alerts decide when to fire** (so they don't nag):

- Each alert fires **once per crossing**. The charge alert fires when the level reaches your limit while charging, then waits until you unplug before it can fire again. The low alert re-arms once the battery is back above your level or you plug in.
- The heat alert re-arms only after the battery cools 3 °C below your limit, and won't repeat within 30 minutes.

**How often they check:** every 15 minutes normally, and more often when an alert is close: every 1–5 minutes as the battery nears your charge limit, every 5 minutes near the low level, and every 3 minutes near the heat limit. Android decides the exact timing, so an alert can arrive a few minutes late, especially when the phone is idle with the screen off.

---

## 6. Home screen widget

**Phone at a glance:** battery, memory and storage as three rings, a bolt when charging, battery temperature, and the time of the reading it shows ("Updated 3:42 PM").

- **Add it:** tap **Add** on the widget card on Overview (Android asks where to place it), or long-press your home screen, choose **Widgets** and find **Phone Task Manager**.
- **Resize it:** it starts at 4×2 and can be resized; at small heights it switches to a compact layout with no time or refresh mark.
- **Tap the refresh mark** (the circular arrow and time in the top-right corner) to read the phone right now. The time briefly turns teal and says "Refreshing…", then shows the new time.
- **Tap anywhere else** to open the app.
- **Same numbers as the app:** the widget reads battery, memory and storage exactly the way the app's Overview does. If the two differ, the widget is showing an older reading; its time tells you how old.

### When it refreshes

| When | How soon |
|---|---|
| You tap the refresh mark | Right away |
| The app is open | Every 15 seconds |
| You plug in a charger | Within moments (Android runs a waiting job as soon as it sees the charger) |
| While plugged in | About every 3 minutes |
| On battery, app closed | About every 15 minutes, and later when the phone sits idle (see below) |
| Android asks the widget to redraw (placing it, resizing it, every 30 minutes, some launchers on unlock) | Right away, with fresh numbers |
| After a restart or an app update | Right away |
| Screen on, unlock, battery % change, plug in or out, shortly after you've used the app | Right away, as a bonus while the app's process is still around |

### What Android still limits

- **No live widgets.** Android draws widgets as pictures that an app replaces now and then; it doesn't let a widget update itself every second the way the app's screens do.
- **Background work is rationed.** With the screen off and the phone still, Android's Doze and App Standby hold background jobs back, sometimes for an hour or more, and release them in batches. So on battery the widget can be 15 minutes to an hour behind. The first glance after picking up the phone may show an older reading; tap the refresh mark.
- **Apps can't listen for system events while closed.** Since Android 8, an app that isn't running doesn't hear "screen on" or "battery changed", so those refreshes only happen while the app's process is still alive.
- **Phone makers add their own limits.** Samsung, Xiaomi, OnePlus and others can delay or stop background work further. For the freshest widget, open the app's **App info > Battery** and choose **Unrestricted** (on Samsung, also keep it off the **Sleeping apps** list). This lets background refreshes run on time and costs very little battery.

---

## 7. Permissions, and why each one is there

| Permission | Why | When you're asked |
|---|---|---|
| *(none)* | CPU speeds, memory, battery, network speed, storage totals, sensors, device details, the installed app list | Never; works right away |
| **Usage Access** (`PACKAGE_USAGE_STATS`) | Which apps are running or were used recently, screen time, app opens, unlocks, per-app storage size, per-app data use, data used this month | You turn it on in Settings via the **Turn on Usage Access** button; on Android 13+ you may need to [allow restricted settings](#if-the-switch-is-greyed-out-allow-restricted-settings) first |
| **See all apps** (`QUERY_ALL_PACKAGES`) | Since Android 11, apps only see a few other apps unless they declare this. Needed so the Apps list is complete. | Granted at install |
| **Network and Wi-Fi state** | Connection type, Wi-Fi signal, link speed and frequency | Granted at install |
| **Location** (optional) | Android hides the Wi-Fi network's name from apps without location access. Used for nothing else. | Only if you tap **Show Wi-Fi name** on the Network page |
| **Notifications** (`POST_NOTIFICATIONS`) | Battery alerts | Android 13+ asks when you first switch an alert on |
| **Run at startup** (`RECEIVE_BOOT_COMPLETED`) | Redraws the widget with fresh numbers after the phone restarts | Granted at install |
| **Request uninstall** (`REQUEST_DELETE_PACKAGES`) | Lets the **Uninstall** button open Android's own uninstall prompt. You still confirm every uninstall. | Granted at install |

There is **no internet permission**, and backups are turned off (`allowBackup="false"`), so the app's data never leaves the phone unless you export it yourself. Exports go through Android's share sheet or file picker, which need no extra permission: a `FileProvider` gives the one app you pick read access to the one exported file.

---

## 8. What Android hides from apps (and what the app does instead)

Since Android 7 and 8, apps without root can't see some things Windows Task Manager shows. The app is built around these limits and says so where it matters.

| Hidden from apps | What the app shows instead |
|---|---|
| **Other apps' CPU and memory use** | Activity per app: on screen, service running, last used, screen time. |
| **Total CPU usage %** (`/proc/stat` is blocked since Android 8) | An **estimate** from how fast each core is running compared with its range. It's labelled as an estimate. On the few phones that still allow `/proc/stat`, the real number is used. |
| **A live list of running processes** | "Running" is worked out from usage events, which needs Usage Access. |
| **Ending other apps** | The **App info** button opens Android's page with **Force stop**. |
| **Disk activity (reads/writes per second)** | A storage speed test. |
| **Detailed temperatures** | Many makers block thermal sensors. The app uses Android's thermal status and headroom (Android 10/11+) and shows raw sensors where the phone allows. |
| **GPU usage** | Not shown; there's no public way to read it. |

**Background timing.** Android's battery saving (Doze and App Standby) controls when background work runs. That's why History readings, alerts and widget refreshes happen "about" every 15 minutes rather than exactly, and can be later when the phone sits idle. Some makers (notably Samsung, Xiaomi, Huawei and OnePlus) are stricter; if alerts arrive very late, set the app's battery usage to **Unrestricted** on its App info page.

---

## 9. Build it yourself

You don't need to build anything to use the app (see [section 1](#1-install-it-on-your-phone)). This is for changing it.

**Versions used:**

| Tool | Version |
|---|---|
| Gradle (wrapper) | 8.14.3 |
| Android Gradle Plugin | 8.11.1 |
| Kotlin | 2.1.21 |
| Jetpack Compose BOM | 2025.06.01 |
| WorkManager | 2.10.1 |
| compileSdk / targetSdk | 36 |
| minSdk | 26 (Android 8.0) |
| JDK | 17 or newer (CI uses 21) |

### In Android Studio

1. Clone the repo (or unzip `PhoneTaskManager.zip`).
2. **File > Open** and pick the project folder.
3. Let it sync. The first sync downloads Gradle, the plugin and Android SDK 36; accept if Studio asks to install SDK Platform 36 or Build Tools.
4. **Build > Build App Bundle(s) / APK(s) > Build APK(s)**, or press **Run** with a phone connected.
5. The APK is at `app/build/outputs/apk/sideload/debug/app-sideload-debug.apk`.

### From a terminal

With the Android SDK installed and `ANDROID_HOME` set:

```
./gradlew assembleSideloadDebug        # build the APK (same as the Releases page)
./gradlew testSideloadDebugUnitTest    # run the unit tests
./gradlew installSideloadDebug         # build and install on a connected phone
```

On Windows use `gradlew.bat` instead of `./gradlew`.

In Android Studio, the build variant to use is `sideloadDebug` (**Build > Select Build Variant**); it is the default.

To change the version shown in the app, edit `versionCode` (must go up with each release) and `versionName` in `app/build.gradle.kts`.

---

## 10. How the GitHub build works

The workflow is `.github/workflows/build.yml`, named **Build debug APK**.

- **When it runs:** on every push to `main`, and by hand from the **Actions** tab (**Run workflow**).
- **What it does:**
  1. Checks out the code and sets up Java 21 (Temurin). GitHub's Ubuntu runners already have the Android SDK.
  2. Runs the unit tests and builds the APK, so **a build only succeeds if every unit test passes**.
  3. Uploads the APK as a build artifact named `phone-task-manager-debug`.
  4. Replaces the release tagged **latest** with a new one holding `PhoneTaskManager.apk`, so the download link always points to the newest build. The release notes name the commit it was built from.
- It needs `contents: write` permission to publish the release, which the workflow sets itself. No secrets are needed.
- A build takes a few minutes. If one fails, open it in the **Actions** tab; the first red step shows the error.

---

## 11. How the app works inside

The app is written in **Kotlin** with **Jetpack Compose** for the UI. There's one activity and one view model; everything else is plain classes.

### Live readings

- `data/Monitor.kt` produces a stream of samples on a **fixed beat** (0.5, 1 or 4 seconds). Each sample reads CPU core speeds, memory, battery, network counters and thermal status through the readers in `data/`.
- Readers use public Android APIs (`ActivityManager`, `BatteryManager`, `TrafficStats`, `StorageStatsManager`, `UsageStatsManager`, `NetworkStatsManager`, `SensorManager`, `PowerManager`, `ConnectivityManager`, `WifiManager`) and the parts of `/proc` and `/sys` that Android still lets apps read.
- `MainViewModel.kt` collects the stream, keeps a short rolling window for the graphs, and exposes everything as Compose state. **Paused** simply stops the stream.

### Smooth graphs

- New samples arrive once a second, but graphs move every frame. `MainActivity` runs a frame clock (`withFrameMillis`) and shares the current frame time with all charts.
- Each live chart works out how far between two samples the current frame is and scrolls by exactly that much, so the line glides continuously instead of jumping once a second. This is the fix for the stutter that versions before 2.1 had.
- Lines are drawn as smooth splines on a Compose `Canvas`; dragging a graph shows the value at that point.

### Background work (History, alerts, widget)

- `bg/Background.kt` schedules a **WorkManager** job: a periodic check every 15 minutes (`pulse-periodic`), plus a one-off sooner check (`pulse-soon`) when an alert is close to firing.
- Each check (`runCheck`) reads battery, memory, storage and network counters; saves a History reading; evaluates the alerts and posts any notification; schedules the next sooner check if needed; and redraws the widget.
- While a widget is on the home screen, two more jobs keep it fresh around chargers: `pulse-plug` runs the moment a charger goes in, and `pulse-charging` repeats every 3 minutes while plugged in (see [Widget](#widget)).
- The alert rules live in `core/Alerts.kt` as pure functions (`AlertLogic.evaluate`, `nextCheckDelayMs`), so they're unit-tested without a phone.

### Where your data is kept

- **History:** `HistoryStore` in `data/Stores.kt` appends one line per reading to `history.csv` in the app's private files and trims entries older than about 8 days. `core/Trends.kt` turns readings into the charts: gaps, charging stretches, data per hour or day, battery used and charged.
- **Alert settings and state:** Android `SharedPreferences` (`AlertStore`).
- Nothing is stored anywhere else, and nothing is sent anywhere. Uninstalling the app deletes all of it.

### Export

- `core/Report.kt` builds the CSV (one row per reading, data used since the row before) and the short summary. It's pure Kotlin and unit-tested.
- `ui/Export.kt` writes the file and hands it over. **Share** saves it in the app's private cache (`cache/exports/`, replaced on each export) and passes a read-only `content://` link through Android's share sheet using a `FileProvider` (`res/xml/file_paths.xml` allows only that folder). **Save to Files** uses Android's file picker (`ACTION_CREATE_DOCUMENT`), so the app writes only to the file you create. A byte-order mark at the start lets Excel read the °C sign correctly.

### Widget

- `widget/PulseWidget.kt` is a standard `AppWidgetProvider`. Home screen widgets can't run Compose, so the widget paints its rings, glow and text into a bitmap (`WidgetPainter`) sized to the widget, and shows that bitmap in a single `ImageView`.
- `onUpdate` (placing, resizing and Android's 30-minute redraw) always reads the phone fresh through `Background.refreshWidget`, which uses the same readers as the app and saves no History reading. Earlier versions redrew the last numbers kept in memory there, which is why the widget could show old values.
- A transparent tap target (`widget_refresh`) over the top-right corner sends a broadcast back to `PulseWidget`, which draws a "Refreshing…" state and then reads and redraws.
- Around chargers, `Background.armPowerWatch` keeps one of two WorkManager jobs queued: `pulse-plug` (a one-off job with a "requires charging" constraint, which Android runs as soon as a charger goes in) while on battery, and `pulse-charging` (a check every 3 minutes) while plugged in. These only run while a widget is on the home screen.
- `PulseApp` (the app's `Application` class) listens for screen-on, unlock, plug in/out and battery-level changes while the process is alive, and `bg/BootReceiver.kt` refreshes after a restart or app update.
- While the app is open, it redraws the widget from the live numbers every 15 seconds. A newer reading is never overwritten by an older one.

### Design system

- `ui/Theme.kt` and `ui/Kit.kt` define the **Pulse** look: the colour palette, one accent tone per resource, text styles, and building blocks such as `Panel`, `RingGauge`, `Sparkline`, `Segmented`, `Chip`, `PillButton` and the floating nav bar.
- `ui/Charts.kt` has the live charts; `ui/TrendCharts.kt` has the History time and bar charts.

---

## 12. Project layout

```
.github/workflows/build.yml        GitHub build: test, build APK, publish to Releases
app/build.gradle.kts               app config, versions, dependencies, signing
app/debug.keystore                 fixed signing key (see section 14)
app/src/main/AndroidManifest.xml   permissions, activity, widget and restart receivers, export file provider
app/src/main/java/dev/phonetaskmanager/
  MainActivity.kt                  app entry, frame clock, navigation, sheets
  MainViewModel.kt                 all screen state; live stream, history, alerts
  PulseApp.kt                      keeps the widget in step while the app's process runs
  core/                            pure Kotlin logic, no Android (unit-tested)
    Alerts.kt                        alert rules and check timing
    Trends.kt                        history maths: gaps, charging runs, data buckets
    Report.kt                        history export: CSV rows and summary
    Fmt.kt                           number, size, speed and time formatting
    Metrics.kt                       CPU estimate and battery maths
    ProcParsers.kt                   /proc and /sys parsing
    UsageMath.kt                     screen time and "running now" from usage events
  data/                            reads the phone
    Monitor.kt                       fixed-beat live sample stream
    CpuReader.kt                     core speeds and ranges
    SystemReaders.kt                 memory, battery, network, thermal
    StorageReader.kt                 volumes and the speed test
    AppsRepository.kt                installed apps, usage, sizes, data per app
    DeviceInfoReader.kt              specs and sensors
    Stores.kt                        History file and alert settings
  bg/
    Background.kt                    WorkManager scheduling, background check, widget refresh, notifications
    BootReceiver.kt                  fresh widget after a restart or app update
  widget/
    PulseWidget.kt                   home screen widget and its bitmap painter
  ui/
    Theme.kt, Kit.kt                 Pulse design system and building blocks
    Charts.kt, TrendCharts.kt        live charts, history charts
    Overview.kt                      Overview tab and the resource pages
    AppsScreen.kt                    Apps tab and app sheet
    ActivityScreen.kt                Activity tab
    StorageScreen.kt                 Storage tab
    DeviceScreen.kt                  Device tab (specs and sensors)
    HistoryScreen.kt                 History page, Today and widget cards, alerts sheet
    Sheets.kt                        update speed and info sheets
    Export.kt                        Share and Save to Files for History
app/src/main/res/
  xml/pulse_widget_info.xml        widget size and refresh settings
  xml/file_paths.xml               the one folder exports can be shared from
  layout/widget_*.xml              widget and its preview
  drawable/                        app icon, notification icon, widget preview
  values/                          strings, colours, theme
app/src/test/java/dev/phonetaskmanager/core/
  CoreLogicTest.kt                 formatting, parsing, CPU estimate, usage maths
  AlertsAndTrendsTest.kt           alert rules and history maths
  ReportTest.kt                    export CSV and summary
```

---

## 13. Tests

There are **39 unit tests** for the pure logic in `core/`, run with `./gradlew testSideloadDebugUnitTest` and on every GitHub build.

- `CoreLogicTest.kt` (21 tests): formatting of sizes, speeds and durations; parsing of `/proc` and `/sys` files; the CPU usage estimate; screen time and "running now" from usage events; battery maths such as current units and sign.
- `AlertsAndTrendsTest.kt` (12 tests): each alert fires once per crossing and re-arms correctly, the heat cooldown, check timing near a threshold, counter resets after a reboot, data per hour and per day, charging stretches and gaps in history.
- `ReportTest.kt` (6 tests): the export's header and rows, empty cells for missing readings, data after a reboot reset, quoting, the summary and safe file names.

Code that talks to Android (readers, UI, widget, background work) has no automated tests; see [section 16](#16-known-limits-and-what-hasnt-been-tested-on-a-real-phone).

---

## 14. The signing key

Android only installs an update over an app if both are signed with the same key. GitHub's build machines start fresh every time, so without a fixed key each build would get a new random one and you'd have to uninstall before every update.

So the repo includes one fixed key, `app/debug.keystore` (alias `androiddebugkey`, password `android`, Android's standard debug values), and both debug and release builds are signed with it.

- This is **fine for a private, sideloaded app**: anyone who could misuse the key would need access to this private repo.
- It **shouldn't be used** for an app store release or if the repo is ever made public. A store release needs its own private key kept out of the repo.
- Changing the key later means one more uninstall and reinstall, which wipes History and alert settings.

---

## 15. Could it run on an iPhone?

Not as this app. iOS doesn't let apps see most of what Android shows here: there's no way for an app to list or watch other apps, read per-app screen time or data use, see per-core CPU speeds, read the battery's temperature, current or health, or read most system details. Apple's Screen Time data is only available to apps through a restricted framework that shows it inside Apple's own views, not as raw numbers.

An iPhone version would have to be written from scratch in Swift and could show much less: overall memory and storage, battery level and charging state, network type, device model and iOS version, and sensors. The Android code (Kotlin and Jetpack Compose) can't be reused for it.

---

## 16. Known limits and what hasn't been tested on a real phone

The app compiles and its unit tests pass on every GitHub build, and version 2.0 has been installed and used on a real phone. These parts depend on the phone and haven't been checked on a device yet:

- **Widget:** how it looks on different launchers and sizes, how quickly the charger job fires on each maker's Android, and how far behind it gets overnight on battery.
- **Alert timing** under Doze when the phone is idle with the screen off, and on makers with aggressive battery saving.
- **The notification permission flow** on Android 13 and newer.
- **History** collected over a full day with the app closed.
- **Export:** which apps appear in the share sheet for a CSV file, and how each one handles it.
- **Phone makers that block readings:** some Samsung, Xiaomi and Huawei builds hide CPU speeds or thermal sensors; those cards then show a dash or "not available".
- **Battery current:** some phones report µA, some mA, and some flip the sign. The app normalises this, but it may be off on some models.
- Wi-Fi name with location on, mobile data numbers on Android 8 and 9, and the storage speed test on SD cards.

If something looks wrong, note the phone model, Android version and what you saw; most fixes are small.

---

## 17. Version history

**2.3** (December 2026)
- **Fresher widget:** it now reads the phone every time Android asks it to redraw, instead of reusing old numbers, so it matches the app. New refresh mark with an "Updated" time; tap it to refresh. Refreshes as soon as you plug in, every 3 minutes while charging, after a restart, and on screen-on and unlock when it can. Live updates every 15 seconds while the app is open.

**2.2** (December 2026)
- **Export:** share or save your History as a spreadsheet file (CSV) with a short summary, through Android's share sheet or file picker. Still no internet permission.
- **Restricted settings help:** the Usage Access card explains Android's "Allow restricted settings" step and opens App info for you.

**2.1** (December 2026)
- **History page:** battery, temperature, data (Wi-Fi vs mobile) and memory for today or the past 7 days, collected in the background.
- **Battery alerts:** charge limit, low battery and battery heat, with sliders and a test alert.
- **Home screen widget:** battery, memory and storage rings, charging and temperature, resizable.
- **Smoother live graphs:** charts scroll on the screen's frame clock and samples land on a fixed beat, removing the hitch every second.

**2.0** (December 2026)
- Full redesign in the **Pulse** look: dark layered cards, ring gauges, live draggable graphs, animated numbers, floating bottom bar, new icon.
- Five redesigned screens: Overview with resource pages, Apps, Activity, Storage, Device.
- Fixed signing key so every later build installs over the last (one-time uninstall needed from 1.0).

**1.0** (December 2026)
- First version: live CPU, memory, network, battery, storage and thermal readings; running and installed apps; screen time; storage; sensors; device details.
- Built and published automatically by GitHub Actions to the Releases page.
