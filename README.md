# Bee Swarm AI Macro — Android V2 starter

Target: Samsung Galaxy A14 / Android 8.0+ (project compile target API 35).

## V2 features included
- **Join Bee Swarm** button opens the Roblox Bee Swarm experience page.
- Permission flow for Android's **Display over other apps** setting.
- Floating overlay with Join, Start/Pause demo control, Settings, Emergency Stop and Close.
- Drag the floating panel by its header to reposition it.
- Settings screen with saved preferences for planned screen reading, anti-drift, quest tracking, backpack monitoring, upgrade advice and battery-friendly mode.

## Important limitations
This is an Android app source starter, not a finished gameplay macro. The Start/Pause button only changes the demo status; it does not control Roblox. Emergency Stop resets that demo state. The settings are saved preferences only. Screen recognition, MediaProjection capture, character movement, anti-drift correction, quest completion, automatic purchases, and hive changes are **not implemented**.

A real screen-reading feature should request Android MediaProjection consent clearly and visibly. Input automation should remain transparent, user-controlled and tested against Roblox's current rules. Do not rely on unattended purchases or account progression.

## Build and install
1. Open this folder in Android Studio on a computer.
2. Allow Gradle to sync, then build the `app` debug APK.
3. Install the APK on the Galaxy A14.
4. Open the app and enable **Display over other apps** when prompted.
5. Tap **Open floating tab**. Use **Join Bee Swarm** to open Roblox.

## Customisation
The Roblox Bee Swarm place ID is in `MainActivity.kt` as `beeSwarmPlaceId`.
