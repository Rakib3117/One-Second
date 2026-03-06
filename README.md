# OneSec - Android App Blocker

A mindfulness-based app blocker for Android. When you open a distracting app, OneSec intercepts it and shows a breathing exercise countdown before letting you in.

## Features
- 🛑 **App Interception** — detects when you open any blocked app
- 🫁 **Breathing Screen** — animated breathing circle with configurable countdown
- 📊 **Usage Stats** — daily/weekly charts showing how many times you turned back
- ⏰ **Schedule Rules** — only block apps during specific times/days
- 🔒 **100% offline** — no data leaves your device

## Project Structure
```
app/src/main/java/com/focusapp/onesec/
├── FocusApplication.kt          # App entry point
├── data/
│   ├── AppDatabase.kt           # Room DB, entities, DAOs
│   └── FocusRepository.kt       # Data access layer
├── service/
│   └── AppMonitorService.kt     # Accessibility Service (core interception)
├── ui/
│   ├── MainActivity.kt          # Shell with bottom nav
│   ├── BreathingActivity.kt     # Intercept/breathing screen
│   ├── HomeFragment.kt          # Stats dashboard
│   ├── AppsFragment.kt          # Manage blocked apps
│   └── ScheduleFragment.kt      # Time-based rules
└── receiver/
    └── BootReceiver.kt          # Restart on phone reboot
```

## Setup Instructions

### Prerequisites
- Android Studio Hedgehog (2023.1.1) or newer
- Android SDK 34
- Java 17

### Step 1: Open in Android Studio
1. Download/clone this project
2. Open Android Studio → **File → Open** → select the `OneSec` folder
3. Wait for Gradle sync to complete (may take 2–3 minutes first time)

### Step 2: Add MPAndroidChart dependency
The chart library needs a JitPack repo. Add this to your `settings.gradle`:
```gradle
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url 'https://jitpack.io' }  // ← ADD THIS LINE
    }
}
```

### Step 3: Add launcher icons
Android Studio requires launcher icons. Either:
- Right-click `res` → **New → Image Asset** → create icons, OR
- Use any 512×512 PNG and place it in `res/mipmap-xxxhdpi/` as `ic_launcher.png` and `ic_launcher_round.png`

### Step 4: Build & Run
1. Connect an Android device (USB debugging on) or start an emulator
2. Click **Run ▶** in Android Studio

### Step 5: Grant Permissions (critical!)
The app needs two permissions after installing:

**A) Accessibility Service:**
Settings → Accessibility → Installed Apps → OneSec → Toggle ON

**B) Usage Stats (optional, for better stats):**
Settings → Apps → Special app access → Usage access → OneSec → Allow

## How It Works
1. `AppMonitorService` (Accessibility Service) listens for `TYPE_WINDOW_STATE_CHANGED` events
2. When a blocked app comes to foreground, it launches `BreathingActivity` as a new task
3. `BreathingActivity` shows the breathing animation and countdown
4. User either goes back (logged as "turned back") or proceeds (app is launched)
5. All events stored in Room database and shown in the stats dashboard

## Customization
- Change delay: tap any app in the Apps tab to edit its delay (3–30 seconds)
- Change colors: edit `res/values/colors.xml`
- Change breathing duration: modify `ValueAnimator` duration in `BreathingActivity.kt`

## Known Limitations
- Some Android manufacturers (Xiaomi, Huawei, Samsung) may kill accessibility services in the background — users may need to disable battery optimization for the app
- The intercept may briefly show the target app before the breathing screen appears on very fast devices — this is a known limitation of the Accessibility Service API

## Publishing to Play Store
1. **Build → Generate Signed Bundle/APK** in Android Studio
2. Create a keystore (keep it safe — you need it for all future updates)
3. Go to [Google Play Console](https://play.google.com/console)
4. Create a new app → upload the AAB file
5. Fill in store listing, screenshots, privacy policy
6. Note: Apps using Accessibility Service require a declaration explaining why
