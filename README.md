# EventFlow

**Event Crew Management App** | UI/UX Design Final Project — President University, 2026

Organize. Coordinate. Execute.

[Download Android APK](https://github.com/putrinabilabaihaki-code/EventFlow-UIUX/releases) · [Source code](https://github.com/putrinabilabaihaki-code/EventFlow-UIUX)

## Project overview

EventFlow is a native Android prototype designed to help event crew members access schedules, assignments, alerts and team contacts in one place. The demo follows a stage crew member at a campus arts festival.

## Problem and objectives

The design addresses potential coordination problems such as fragmented information, missed schedule changes and unclear task status. Its objectives are to make important information easy to find, communicate changes clearly and simplify task tracking. These are design objectives, not measured operational outcomes.

## Application preview

### Getting started

| Login | Dashboard | Profile |
| --- | --- | --- |
| <img src="docs/screenshots/01-login.webp" width="220" alt="Login"> | <img src="docs/screenshots/02-dashboard.webp" width="220" alt="Dashboard"> | <img src="docs/screenshots/12-profile.webp" width="220" alt="Profile"> |

### Event and task management

| Live Rundown | My Assignments | Task Details |
| --- | --- | --- |
| <img src="docs/screenshots/03-live-rundown.webp" width="220" alt="Live Rundown"> | <img src="docs/screenshots/05-my-assignments.webp" width="220" alt="My Assignments"> | <img src="docs/screenshots/06-task-details.webp" width="220" alt="Task Details"> |

### Alerts and updates

| Alerts | Alert Details | Schedule Change |
| --- | --- | --- |
| <img src="docs/screenshots/07-alerts.webp" width="220" alt="Alerts"> | <img src="docs/screenshots/08-alert-details.webp" width="220" alt="Alert Details"> | <img src="docs/screenshots/04-schedule-change.webp" width="220" alt="Schedule Change"> |

### Crew coordination

| More | Crew Directory | Contact Details |
| --- | --- | --- |
| <img src="docs/screenshots/09-more.webp" width="220" alt="More"> | <img src="docs/screenshots/10-crew-directory.webp" width="220" alt="Crew Directory"> | <img src="docs/screenshots/11-contact-details.webp" width="220" alt="Contact Details"> |

## Key features

- Dashboard with task progress, pending assignments, unread alerts and demo crew count.
- Event rundown with a simulated schedule change.
- Editable task completion status and automatic dashboard updates.
- Alert filtering, read status and separate acknowledgment.
- Crew directory with demo contact details and clipboard actions.
- Local sign-in, profile and persistent session, task and alert state.

## UI/UX design

The interface uses dark navy for navigation and overview screens, turquoise for primary actions, white for detail screens and muted rose for urgent updates. Rounded cards, icons, clear labels and prominent action buttons support quick scanning.

## Install and try

1. Download `EventFlow-debug.apk` from [GitHub Releases](https://github.com/putrinabilabaihaki-code/EventFlow-UIUX/releases).
2. Open it on an Android 7.0 (API 24) or newer device. Allow installation from the relevant source if prompted.
3. Sign in using the classroom demo account.

| Field | Demo value |
| --- | --- |
| Email | `alya@eventflow.example` |
| Alternative crew ID | `EF-024` |
| Password | `EventFlow24` |

## Demo walkthrough

1. Sign in and inspect the dashboard (8/12 tasks, 67% progress).
2. Open Tasks and complete Distribute wristbands. Return Home to see 9/12 and 75% progress.
3. Open Alerts, filter by category and acknowledge the schedule change from 19:30 to 19:45.
4. Explore Rundown and the Crew Directory, then copy a demo contact detail.
5. Open Profile and log out. Clear app storage to reset demo data.

## Technical specifications

| Component | Technology |
| --- | --- |
| Language / UI | Java / XML |
| IDE | Android Studio Ladybug or newer |
| Local storage | SharedPreferences |
| Build | Gradle 8.9 / Android Gradle Plugin 8.7.3 |
| Java | Full JDK 17 |
| SDK | Compile 35 / Target 34 / Minimum 24 |

### Run from source

Open the folder containing `settings.gradle` in Android Studio. Select a full JDK 17, install SDK Platform 35, Build-Tools 34.0.0 and Platform-Tools, then sync Gradle and run the `app` configuration. Initial dependency downloads require internet access.

On Windows:

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Testing and verification

The development build report records eight passing Robolectric test runs across API 24 and 35, zero lint errors and two warnings, APK signature verification, a clean-extraction build and an API 24 emulator smoke test. The project owner also reports successful installation and launch on a physical Android phone; a full physical-device test matrix has not been documented.

## Scope and limitations

This is an offline, frontend-only academic prototype using bundled sample data. It has no backend, database, production authentication, push notification service or cross-device synchronization. Live labels and schedule updates represent a simulated event scenario. The APK is a classroom debug build, not a production release.

## Academic project

President University — Information Systems — UI/UX Design, 2026.

