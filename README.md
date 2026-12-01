# EventFlow

EventFlow is a native Java and XML Android prototype for a university UI/UX Design project. It follows a stage crew member through a campus arts festival using bundled demo data and Android SharedPreferences. The app runs offline and has no backend, database, or runtime libraries.

## Open and run in Android Studio

1. Extract the project and open the `EventFlow` folder, which contains `settings.gradle`.
2. Use Android Studio Ladybug (2024.2.1) or newer. Select a full JDK 17 for the Gradle JDK, with `javac` and `jlink` available.
3. In SDK Manager install Android SDK Platform 35, Android SDK Build-Tools 34.0.0, and Android SDK Platform-Tools.
4. Sync using the included Gradle 8.9 wrapper. The first sync needs network access to Gradle, Google Maven, and Maven Central.
5. Run the `app` configuration on an Android 7.0 (API 24) or newer emulator or device.

The app uses Android Gradle Plugin 8.7.3, compiles against API 35, and targets API 34. For terminal builds, configure `JAVA_HOME` and `ANDROID_HOME`, or let Android Studio write the local SDK path to `local.properties`.

| Demo field | Value |
| --- | --- |
| Email | `alya@eventflow.example` |
| Alternative crew ID | `EF-024` |
| Password | `EventFlow24` |

Credentials are bundled for the classroom demo. The crew email addresses and phone numbers are sample values, and the contact screen copies them to the clipboard. Alerts and rundown times are preloaded for a single demo event.

## Demo walkthrough

1. Sign in and check the password visibility toggle. The home overview starts at 8 of 12 tasks completed, 4 pending tasks, 2 unread alerts, and 24 active crew.
2. Open **Tasks**, then complete **Distribute wristbands**. Return Home to see the dashboard update to 9 of 12 tasks completed and 75% progress. Reopen the assignment to reverse the change.
3. Open **Alerts** and try **All**, **Unread**, **Schedule**, and **Task**. Opening an alert marks it read. **Acknowledge** records confirmation separately. The schedule confirmation is shared across Schedule Change and Alert Details.
4. Scroll through **Rundown**, then open the 19:45 Main Performance entry. The header arrow and system Back return to the previous screen. Alerts and detail screens have independent headers.
5. Go to **More → Crew Directory** and choose a team. Copy a demo contact's email or phone number. Open **Profile** from More or the dashboard avatar and log out.

The session, task status, and alert state persist locally. Signing out ends the session and preserves task and alert data. To restore the original demo state, clear app storage in Android settings or run `adb shell pm clear com.eventflow.app`.

## Build and checks

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug
```

On Windows, use `gradlew.bat`. The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. The JVM suite uses Robolectric with Android resources on API 24 and API 35. Its first run downloads framework test JARs.

## Source audit

| Original finding | Change |
| --- | --- |
| Gradle wrapper scripts, settings, and JAR were absent. A runtime-only Java install also lacked the `jlink` tool required for the build. | Added the checksum-pinned Gradle 8.9 wrapper and documented the full JDK and SDK packages. |
| The XML layout was an empty root, while a compact Activity mixed navigation, view creation, demo data, and preferences. | Kept the existing app module and activity, moved stable layouts and styling to XML, and extracted demo data and preference handling. |
| Dashboard progress combined four visible assignments with seven fixed completions. | Seeded twelve individually editable assignments and calculated metrics from their statuses. |
| Read and acknowledged shared one flag. Route state and scroll position were rebuilt from scratch. | Added separate read and acknowledgment flags and saved per-route navigation state. |
| Contacts lacked actionable details, and any input could sign in. | Added realistic demo contacts and clipboard actions, plus a documented local demo login. |
| The reference screens needed more consistent headers, rounded details, and icons. | Matched the navy, turquoise, white, and muted rose palette, updated the vector icons, and styled the revised schedule time in dark navy on the light detail screens. |

## Verification

The Gradle 8.9 wrapper built the debug APK with Temurin JDK 17 and Android SDK 35. All eight Robolectric test runs passed across API 24 and API 35. They exercised sign-in and logout, password visibility, task updates, dashboard totals, alert filters and acknowledgments, route restoration, rundown scrolling, and contact copying. The APK signature was verified.

Android Lint completed with zero errors and two warnings. The app targets API 34 to keep the prototype's system-bar layout, and the manifest retains the legacy backup setting for older devices alongside Android 12+ data extraction rules. This is a classroom debug build.

The packaged source was also built from a clean extraction. The debug APK installed and launched on an API 24 Android emulator. The emulator smoke check covered sign-in and password visibility, updating an assignment and its dashboard count, filtering and acknowledging alerts, scrolling the rundown, opening crew details and using the copy action, Back navigation, and logout. Physical-device testing remains unverified.
