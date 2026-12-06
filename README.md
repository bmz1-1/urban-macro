# Bee Swarm AI Macro — Android V2 starter

Target: Samsung Galaxy A14 / Android 8.0+ (project compile target API 35).

## Features included
- **Join Bee Swarm** button opens the Roblox Bee Swarm experience page.
- Permission flow for Android's **Display over other apps** setting.
- Floating overlay with Join, Start/Pause screen scanning, Settings, Emergency Stop and Close.
- Drag the floating panel by its header to reposition it.
- On-device text recognition through Android's user-approved screen-capture prompt.
- An **After Convert: Check Tasks** action scans immediately and highlights possible quest and upgrade text.
- The latest recognized screen text and up to 20 unique quest and 20 upgrade text candidates are stored privately on-device until cleared.
- Settings screen with saved preferences for screen reading and planned anti-drift, quest tracking, backpack monitoring, upgrade advice and battery-friendly mode.

## Important limitations
Screen scanning uses on-device OCR and keyword heuristics. It retains up to 20 unique quest and upgrade text candidates seen during scanning, but cannot establish that a task is currently available or actionable. A black/blank frame or screen with no readable text is reported as inconclusive; previous observations are retained. OCR results depend on game layout, display scale, and what is visible. The app does not move the character, open quest/shop menus, accept or complete quests, perform anti-drift correction, buy upgrades, or change hives. All gameplay actions and purchases remain manual. These behaviors have not been verified in a live Roblox session.

Screen capture requires explicit Android MediaProjection consent each time a session starts. The app does not save screenshots; it stores only the latest OCR text and summary in app-private preferences. Use **Clear saved screen text** to remove them. Check Roblox's current rules before using screen-reading tools alongside the game.

## Build and install
1. Open this folder in Android Studio on a computer.
2. Allow Gradle to sync (install Android SDK Platform 35 if prompted), then build the `app` debug APK.
3. Install the APK on the Galaxy A14.
4. Open the app and enable **Display over other apps** when prompted.
5. Tap **Open floating tab**. Use **Join Bee Swarm** to open Roblox.
6. Start screen scanning and grant Android's screen-capture prompt. After converting, tap **After Convert: Check Tasks**; review the possible quest/upgrade text in the app. No in-game action or purchase is performed.

GitHub Actions also builds the debug APK on every push. Download
`bee-swarm-ai-macro-debug-apk` from the completed workflow run's **Artifacts** section.

## Customisation
The Roblox Bee Swarm place ID is in `MainActivity.kt` as `beeSwarmPlaceId`.
