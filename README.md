# Phone Task Manager

An Android app that works like Windows Task Manager for your phone. It shows live CPU, memory, network, battery, storage and temperature graphs, the apps that are running and recently active, app history, storage, every sensor, and full device details.

Everything stays on the phone. The app has no internet permission, so it cannot send anything anywhere.

Works on Android 8.0 (API 26) and newer.

## Tabs

| Tab | What it shows |
|---|---|
| **Performance** | Live graphs for CPU (per-core speeds), Memory, Network (download/upload speed), Battery (level, current, temperature), Storage and Thermal. Tap a tile to see its details. |
| **Processes** | Apps on screen now, apps running a foreground service and apps used in the last 15 minutes, followed by every installed app. Search, filter (your apps, system, all) and sort by name, size, screen time, data or last used. Tap an app to open it, open its App info page (to force stop it), or uninstall it. |
| **App history** | Screen time, number of opens and Wi-Fi/mobile data per app for today, 7 days or 30 days, plus unlock count. |
| **Storage** | Used vs free space, apps vs other files, cache you can clear, a read/write speed test, and the 25 biggest apps. |
| **Sensors** | Every sensor the phone has, with live readings. |
| **Details** | Device, Android version, processor, memory, display, cameras, graphics, security and language, plus every hardware feature the system reports. |

The ⓘ button at the top explains what needs permission and what Android hides. The speed menu sets how often graphs update (High 0.5 s, Normal 1 s, Low 4 s, Paused).

## Build it

You need **Android Studio** (any 2025 or newer version; tested config targets Android Studio with JDK 17 or 21).

1. Unzip `PhoneTaskManager.zip`.
2. In Android Studio, choose **File > Open** and pick the `PhoneTaskManager` folder.
3. Let it sync. The first sync downloads Gradle 8.14.3, the Android Gradle Plugin 8.11.1 and Android SDK 36. If Studio asks to install SDK Platform 36 or Build Tools, accept.
4. Choose **Build > Build App Bundle(s) / APK(s) > Build APK(s)**.
5. The APK is at `app/build/outputs/apk/debug/app-debug.apk`. Studio shows a "locate" link when it finishes.

From a terminal instead (with the Android SDK installed and `ANDROID_HOME` set):

```
gradlew assembleDebug
```

On Windows that's `gradlew.bat assembleDebug`.

To run the logic tests: `gradlew testDebugUnitTest`.

### Or build it on GitHub

`.github/workflows/build.yml` builds the APK on GitHub's servers. Put the project in a GitHub repository (private is fine), open the **Actions** tab, run **Build debug APK**, and download the `phone-task-manager-debug` artifact.

## Install it on the phone

- **USB:** turn on Developer options and USB debugging, plug the phone in, and press **Run** in Android Studio.
- **Copy the APK:** send `app-debug.apk` to the phone and open it. Android will ask you to allow installs from that app (Files, Drive, etc.). Allow it once.

## Permissions

| Permission | Needed for | How to give it |
|---|---|---|
| None | CPU speeds, memory, battery, network speed, storage totals, sensors, device details, installed apps list | Works right away |
| **Usage Access** | Which apps are running or were used recently, screen time, app opens, unlocks, per-app storage size, per-app data use, data used this month | The app shows a **Grant** button that opens the settings page. Find Phone Task Manager and turn it on. |
| Location (optional) | Showing the Wi-Fi network name. Android hides the name without it. | Tap **Show Wi-Fi name** on the Network panel. |

The app lists all installed apps (`QUERY_ALL_PACKAGES`) so the Processes tab is complete. This is fine for a personal sideloaded app; the Play Store would ask for a justification.

## What Android hides from normal apps

Since Android 7 and 8, apps without root can't see some things Windows Task Manager shows. The app is built around these limits and says so where it matters.

- **Other apps' CPU and memory use.** Hidden. The Processes tab shows activity (on screen, service running, last used, screen time) instead of CPU % per app.
- **Total CPU usage %.** `/proc/stat` is blocked since Android 8. The CPU graph shows an **estimate** based on how fast each core is running compared with its range. It's marked as an estimate in the app. On the few phones that still allow `/proc/stat`, the real number is used.
- **A live list of running processes.** Hidden. "Running" is worked out from usage events, which needs Usage Access.
- **Ending other apps.** Not allowed. The app opens each app's App info page, where you can press **Force stop**.
- **Disk activity (reads/writes per second).** Not exposed. The Storage tab has a speed test instead.
- **Detailed temperatures.** Many phones block the thermal sensors. The app uses Android's thermal status and headroom (Android 10/11 and newer) and shows the raw sensors where the phone allows it.
- **GPU usage.** Not exposed.

## What couldn't be tested without a real phone

This project was written without access to Google's Android build servers, so it has **not been compiled against the Android SDK or run on a device**. The pure logic (formatting, /proc parsing, CPU estimate, usage-event math, battery maths) has 21 unit tests that pass. Everything that talks to Android was checked by reading only:

- The first Android Studio sync with these exact versions, and the first full compile.
- The UI on a real screen (layout, scrolling, dark/light mode, phone vs tablet).
- Whether your phone's maker lets apps read CPU speeds and thermal sensors (some Samsung, Xiaomi and Huawei builds block them).
- The sign and scale of the battery current (some phones report µA, some mA, some flip the sign). The app normalises this but it may be off on some models.
- Wi-Fi name with location on, mobile data numbers on Android 8 and 9, the sensor list, the storage speed test, and the Usage Access flow.

If the build fails, copy the first error from Android Studio's Build window and send it back. It's usually a one-line fix.

## Project layout

```
app/src/main/java/dev/phonetaskmanager/
  core/        pure Kotlin logic (unit-tested)
  data/        readers for CPU, memory, battery, network, storage, apps, device info
  ui/          Compose screens, one file per tab
  MainActivity.kt, MainViewModel.kt
app/src/test/  unit tests for core/
```
