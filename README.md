# Still Clock

Still Clock is an offline, full-screen Android desk clock for phones and tablets. It uses Kotlin, Jetpack Compose, and Preferences DataStore. It supports Android 8.0 and newer and targets Android 16 (API 36).

## Use the clock

- Open the app to see the current local time. Tap the clock to reveal the settings gear, then tap the gear. Settings slides up from the bottom in portrait and in from the right in landscape. Tap **Done**, press Back, or tap the dimmed area to close it. Choose Basic, Flip, or Filament and the System, Light, White, or Dark palette.
- Pick Snow, Leaves, or Rain. **Off** hides the scene, **Still** keeps the particles visible without continuous rendering, and **Animated** moves them. **Amount** controls particle density. Snow and Leaves each save their own Small, Medium, or Large size.
- Hours, minutes, and optional seconds are stacked in portrait and arranged side by side in landscape. Choose the system, 12-hour, or 24-hour format. The date is optional and uses the selected format in the upper-left corner.
- Adjust **Digit width** and **Digit height** independently from 60% to 140%. The clock fits the result to the available space. Filament uses individually shaped wire numerals in smoked glass tubes.
- Choose a **Cat**, **Dog**, **Bird**, or **Fox**, then pick Small, Medium, or Large to resize the animal independently of the clock. Touch the animal to wake it for a walk. Choose a Slow, Normal, or Fast crossing. With **Occasional walks** enabled, choose a rest interval from 30 seconds to 10 minutes. The default interval is two minutes. Battery Saver, Bedside, and Reduce motion pause walking.
- Under **Background music**, choose **Stillwater Keys**, **Evening Strings**, **Gentle Rain**, or **From device** to select local audio with Android’s file picker. Adjust the in-app **Volume** slider for the selected source. The app remembers one volume for the built-in tracks and another for the device track. Tracks loop while the clock is active. Playback starts off by default and stops while the clock is hidden or the display is off.
- **Follow phone rotation** is on by default. It uses Android's sensor orientation mode even when system Auto-rotate is off. Turn it off to follow the system orientation setting. Android and device manufacturers can apply different orientation policies in split-screen or on some large displays.
- The clock respects the system timeout by default. **While charging** holds the screen on while the clock is visible and plugged in. **Start 30-minute session** temporarily holds the screen on for a desk session.
- **Bedside mode** uses a dim, warm palette, hides seconds, and pauses motion. Android Battery Saver, disabled system animations, and **Reduce motion** pause the digit flips and show animated scenes still. The saved scene and motion preference stay available after the pause.

## Build

Install JDK 17 or newer and Android SDK Platform 36. Open this folder in Android Studio, or build a local debug APK from a terminal with the SDK configured.

```powershell
.\gradlew.bat assembleDebug lintDebug
```

On macOS or Linux, use `sh ./gradlew assembleDebug lintDebug`. Gradle writes the APK to `app/build/outputs/apk/debug/app-debug.apk`. The build uses Android's usual debug signing configuration. An optional `clockDebugKeystore` Gradle property can point to a local Android debug keystore.

## Power behavior

The clock reads device time at the next minute boundary, or at the next second boundary when seconds are visible. It refreshes when the display returns and when device time or time zone changes. Static faces, still scenes, and resting animals have no frame loop. The animal requests frames only during its short wake and walk sequence. Android handles physical orientation. The app doesn't register a sensor listener. Animated backgrounds schedule at most about 15 updates per second, and a flip lasts 230 ms. Clock and scene updates stop when the activity is hidden or the screen is off. Preferences and visual assets are local, and the application requests no Internet permission.

To measure battery impact on a physical device, use the same brightness for each run and compare Off, Still, and Animated for the same face and palette. Repeat in Dark and White on an OLED device and on an LCD device. Android Studio's Power Profiler can record supported display and processor power rails. Emulators are useful for checking frame activity and lifecycle behavior.

