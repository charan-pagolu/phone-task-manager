# Phone Task Manager

**Windows Task Manager, for your Android phone.** Live CPU, memory, network, battery, storage and temperature graphs, the apps that are running and recently active, screen time and data use per app, storage and a disk speed test, every sensor, full device details, a home screen widget, battery alerts, and a week of history you can export as a spreadsheet.

- **Private by design.** The app has no internet permission, so it cannot send anything anywhere. Everything it reads stays on the phone.
- **Works on Android 8.0 (API 26) and newer**, phones and tablets, light or dark mode.
- **Current version: 2.2** (version code 4).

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
15. [Get it ready for Google Play](#15-get-it-ready-for-google-play)
16. [Could it run on an iPhone?](#16-could-it-run-on-an-iphone)
17. [Known limits and what hasn't been tested on a real phone](#17-known-limits-and-what-hasnt-been-tested-on-a-real-phone)
18. [Version history](#18-version-history)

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

The app's Usage Access card shows these steps itself, with an **Open App info** button, when it detects it was installed outside an app store on Android 13 or newer. A copy installed from Google Play doesn't need this step at all.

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

**Phone at a glance:** battery, memory and storage as three rings, a bolt when charging, battery temperature, and the time it last refreshed.

- **Add it:** tap **Add** on the widget card on Overview (Android asks where to place it), or long-press your home screen, choose **Widgets** and find **Phone Task Manager**.
- **Resize it:** it starts at 4×2 and can be resized; at small heights it switches to a compact layout.
- **Tap it** to open the app.
- **Refreshes:** about every 15 minutes in the background, and about once a minute while the app is open. Android may space background refreshes out when the phone is idle.

---

## 7. Permissions, and why each one is there

| Permission | Why | When you're asked |
|---|---|---|
| *(none)* | CPU speeds, memory, battery, network speed, storage totals, sensors, device details, the installed app list | Never; works right away |
| **Usage Access** (`PACKAGE_USAGE_STATS`) | Which apps are running or were used recently, screen time, app opens, unlocks, per-app storage size, per-app data use, data used this month | You turn it on in Settings via the **Turn on Usage Access** button; on Android 13+ you may need to [allow restricted settings](#if-the-switch-is-greyed-out-allow-restricted-settings) first |
| **See all apps** (`QUERY_ALL_PACKAGES`) | Since Android 11, apps only see a few other apps unless they declare this. Needed so the Apps list is complete. The Google Play version leaves it out and lists every app with a launcher icon instead (see [section 15](#15-get-it-ready-for-google-play)). | Granted at install |
| **Network and Wi-Fi state** | Connection type, Wi-Fi signal, link speed and frequency | Granted at install |
| **Location** (optional) | Android hides the Wi-Fi network's name from apps without location access. Used for nothing else. | Only if you tap **Show Wi-Fi name** on the Network page |
| **Notifications** (`POST_NOTIFICATIONS`) | Battery alerts | Android 13+ asks when you first switch an alert on |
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
./gradlew bundlePlayRelease            # build the Google Play bundle (.aab)
```

On Windows use `gradlew.bat` instead of `./gradlew`.

### Two versions from one codebase

The app has two **build flavors**:

| Flavor | What it's for | Differences |
|---|---|---|
| **sideload** (default) | The APK on the Releases page | Full app list (`QUERY_ALL_PACKAGES`), signed with the repo's fixed key |
| **play** | Google Play | No `QUERY_ALL_PACKAGES` (the Apps list shows every app with a launcher icon), signed with your own upload key |

In Android Studio, pick the flavor in **Build > Select Build Variant** (`sideloadDebug` is the default). The APK is at `app/build/outputs/apk/sideload/debug/app-sideload-debug.apk`; the bundle at `app/build/outputs/bundle/playRelease/app-play-release.aab`.

To change the version shown in the app, edit `versionCode` (must go up with each release) and `versionName` in `app/build.gradle.kts`. The Play workflow sets its own, higher version code automatically.

---

## 10. How the GitHub build works

The workflow is `.github/workflows/build.yml`, named **Build debug APK**.

- **When it runs:** on every push to `main`, and by hand from the **Actions** tab (**Run workflow**).
- **What it does:**
  1. Checks out the code and sets up Java 21 (Temurin). GitHub's Ubuntu runners already have the Android SDK.
  2. Runs `./gradlew --no-daemon testSideloadDebugUnitTest assembleSideloadDebug bundlePlayRelease`, so **a build only succeeds if every unit test passes** and the Play version still compiles (that Play bundle is unsigned and thrown away).
  3. Uploads the APK as a build artifact named `phone-task-manager-debug`.
  4. Replaces the release tagged **latest** with a new one holding `PhoneTaskManager.apk`, so the download link always points to the newest build. The release notes name the commit it was built from.
- It needs `contents: write` permission to publish the release, which the workflow sets itself. No secrets are needed.
- A build takes a few minutes. If one fails, open it in the **Actions** tab; the first red step shows the error.

A second workflow, `.github/workflows/play-bundle.yml` (**Build Play bundle**), only runs when you start it by hand. It builds the signed Google Play bundle with your upload key from the repo's secrets, gives it a new version code (100 + the run number), and offers it as a download named `phone-task-manager-play-bundle` on the run's page for 30 days. It uploads nothing to Google Play. See [section 15](#15-get-it-ready-for-google-play).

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
- It's redrawn by the background check, by the app about once a minute while it's open, and when first placed.

### Design system

- `ui/Theme.kt` and `ui/Kit.kt` define the **Pulse** look: the colour palette, one accent tone per resource, text styles, and building blocks such as `Panel`, `RingGauge`, `Sparkline`, `Segmented`, `Chip`, `PillButton` and the floating nav bar.
- `ui/Charts.kt` has the live charts; `ui/TrendCharts.kt` has the History time and bar charts.

---

## 12. Project layout

```
.github/workflows/build.yml        GitHub build: test, build APK, publish to Releases
.github/workflows/play-bundle.yml  manual: signed Google Play bundle from your upload key
play/                              Play Console texts: privacy policy, store listing, form answers
app/build.gradle.kts               app config, versions, dependencies, signing
app/debug.keystore                 fixed signing key (see section 14)
app/src/main/AndroidManifest.xml   permissions, activity, widget receiver, export file provider
app/src/play/AndroidManifest.xml   Play flavor only: removes QUERY_ALL_PACKAGES
app/src/main/java/dev/phonetaskmanager/
  MainActivity.kt                  app entry, frame clock, navigation, sheets
  MainViewModel.kt                 all screen state; live stream, history, alerts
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
    Background.kt                    WorkManager scheduling, background check, notifications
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

Code that talks to Android (readers, UI, widget, background work) has no automated tests; see [section 17](#17-known-limits-and-what-hasnt-been-tested-on-a-real-phone).

---

## 14. The signing key

Android only installs an update over an app if both are signed with the same key. GitHub's build machines start fresh every time, so without a fixed key each build would get a new random one and you'd have to uninstall before every update.

So the repo includes one fixed key, `app/debug.keystore` (alias `androiddebugkey`, password `android`, Android's standard debug values), and both debug and release builds are signed with it.

- This is **fine for a private, sideloaded app**: anyone who could misuse the key would need access to this private repo.
- It is **not used for Google Play** and shouldn't be used if the repo is ever made public. The Play version is signed with your own private **upload key**, which never goes in the repo: the Play workflow reads it from GitHub secrets (see [section 15](#15-get-it-ready-for-google-play)).
- Changing the key later means one more uninstall and reinstall, which wipes History and alert settings.

---

## 15. Get it ready for Google Play

The code side is done: the repo can build a Google Play version, and the texts Play Console asks for are written. What's left needs your own Google account, money and signature, so those steps are yours. Nothing has been submitted or created on Google Play.

### What's already in the repo

- **A Play version of the app** (the `play` flavor, see [section 9](#two-versions-from-one-codebase)). It leaves out `QUERY_ALL_PACKAGES`, because Google Play only allows that permission for device search, antivirus, file manager and browser apps, and needs a declaration form for it ([Play policy](https://support.google.com/googleplay/android-developer/answer/10158779)). Without it there's **no permission declaration form to fill in**. The Apps list in the Play version shows every app with a launcher icon, which covers everything you'd normally open; background-only system apps don't appear.
- **Upload-key signing** that keeps the key out of the repo, and a **Build Play bundle** workflow that produces the signed `.aab` file Google Play needs ([section 10](#10-how-the-github-build-works)).
- **Ready-to-paste texts** in the `play/` folder:
  - `play/PRIVACY.md`: privacy policy (the app collects nothing; put your contact email in it).
  - `play/store-listing.md`: app name, short and full description, category, and the list of graphics to make.
  - `play/data-safety.md`: answers for Play Console's App content forms (Data safety, ads, content rating, target audience, permissions).
- **Up-to-date target:** the app targets Android 16 (API 36), which meets Google Play's target level rule, and it has no native code of its own, so Google's 16 KB memory page rule shouldn't affect it.

### Your steps, in order

**1. Decide the app's ID (2 minutes).** The app's ID is `dev.phonetaskmanager`. Once an app is on Google Play its ID can never change, and it must be unique on Play. If you'd like your own, like `dev.charan.phonetaskmanager`, say so before your first upload and it's a one-line change.

**2. Make your upload key (5 minutes, on your computer).** This is the private key that proves uploads come from you. Run this in a terminal (on Windows, `keytool` is in Android Studio's `jbr\bin` folder, for example `"C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe"`):

```
keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
```

It asks for a password and your name. Keep `upload.jks` and its password somewhere safe (a password manager and a backup). **Never put it in the repo.** If you ever lose it, Play Console support can reset the upload key, because Google holds the real app signing key (Play App Signing).

**3. Add it to GitHub as secrets (5 minutes).** First turn the file into text:

- Mac: `base64 -i upload.jks | pbcopy` (copies it)
- Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("upload.jks")) | Set-Clipboard`

Then on GitHub open this repo's **Settings > Secrets and variables > Actions > New repository secret** and add four secrets:

| Name | Value |
|---|---|
| `PTM_UPLOAD_KEYSTORE_BASE64` | the text you just copied |
| `PTM_UPLOAD_STORE_PASSWORD` | the keystore password |
| `PTM_UPLOAD_KEY_ALIAS` | `upload` |
| `PTM_UPLOAD_KEY_PASSWORD` | the key password (the same as the keystore password unless you chose another) |

**4. Build the Play bundle (5 minutes).** Open **Actions > Build Play bundle > Run workflow**. When it finishes, download **phone-task-manager-play-bundle** from the run's page; it's a zip holding `app-play-release.aab`.

**5. Open a Google Play developer account (from a day to a few days).** Sign up at Google Play Console as a **personal** account. Google currently charges a one-time registration fee and asks you to verify your identity, so this is a payment and a declaration only you can make.

**6. Create the app in Play Console.** **Create app**: name *Phone Task Manager*, default language, **App**, **Free**, and accept the declarations.

**7. Put the privacy policy online.** Play needs a public web address for it. Keep this repo private (it holds the sideload signing key), so host the text of `play/PRIVACY.md` somewhere else, for example a free Google Sites page or a public GitHub Gist, after adding your contact email.

**8. Fill in App content and the store listing.** Use `play/data-safety.md` for the forms and `play/store-listing.md` for the listing. You'll need a 512 × 512 icon, a 1024 × 500 feature graphic, and at least two phone screenshots, which you can take on your phone.

**9. Run the closed test (at least 14 days).** Google requires personal developer accounts created after November 13, 2023 to run a closed test with **at least 12 testers who stay opted in for 14 days in a row** before going to production ([Play Console Help](https://support.google.com/googleplay/android-developer/answer/14151465)). In **Test and release > Testing > Closed testing**, create a track, upload the `.aab`, add your testers' Google account emails, and send them the opt-in link. A tester who opts out and rejoins restarts their 14 days.

**10. Apply for production.** After the 14 days, go to **Dashboard > Apply for production** and answer the questions about your test, the app and its readiness. Google says review usually takes 7 days or less.

**11. Publish.** Run **Build Play bundle** again (it gets a higher version code automatically), upload the new `.aab` to **Production**, and send it for review.

### Good to know

- **Play and sideload copies can't be swapped in place.** They're signed with different keys, so to switch your phone to the Play version, uninstall the sideloaded app first (this clears its History and alert settings).
- **No "restricted settings" step on Play.** A copy installed from Google Play doesn't trigger it; Usage Access turns on directly.
- **Usage Access on Play:** Google Play has no declaration form for it today. The store listing explains what it's for, and the app asks for it only when you tap the button, which is what reviewers look for.
- **Google's rules change.** Check Play Console's own checklist as you go; it shows exactly what's still missing.

---

## 16. Could it run on an iPhone?

Not as this app. iOS doesn't let apps see most of what Android shows here: there's no way for an app to list or watch other apps, read per-app screen time or data use, see per-core CPU speeds, read the battery's temperature, current or health, or read most system details. Apple's Screen Time data is only available to apps through a restricted framework that shows it inside Apple's own views, not as raw numbers.

An iPhone version would have to be written from scratch in Swift and could show much less: overall memory and storage, battery level and charging state, network type, device model and iOS version, and sensors. The Android code (Kotlin and Jetpack Compose) can't be reused for it.

---

## 17. Known limits and what hasn't been tested on a real phone

The app compiles and its unit tests pass on every GitHub build, and version 2.0 has been installed and used on a real phone. The Play bundle has been built unsigned on GitHub, but never signed with an upload key or uploaded to Play Console. These parts depend on the phone and haven't been checked on a device yet:

- **Widget:** how it looks on different launchers and sizes, and how often the launcher actually refreshes it.
- **Alert timing** under Doze when the phone is idle with the screen off, and on makers with aggressive battery saving.
- **The notification permission flow** on Android 13 and newer.
- **History** collected over a full day with the app closed.
- **Export:** which apps appear in the share sheet for a CSV file, and how each one handles it.
- **Phone makers that block readings:** some Samsung, Xiaomi and Huawei builds hide CPU speeds or thermal sensors; those cards then show a dash or "not available".
- **Battery current:** some phones report µA, some mA, and some flip the sign. The app normalises this, but it may be off on some models.
- Wi-Fi name with location on, mobile data numbers on Android 8 and 9, and the storage speed test on SD cards.

If something looks wrong, note the phone model, Android version and what you saw; most fixes are small.

---

## 18. Version history

**2.2** (December 2026)
- **Export:** share or save your History as a spreadsheet file (CSV) with a short summary, through Android's share sheet or file picker. Still no internet permission.
- **Play-ready build:** a separate Google Play version without the all-apps permission, upload-key signing kept out of the repo, a workflow that builds the signed bundle, and ready-to-paste Play Console texts in `play/`.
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
