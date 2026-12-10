# EventFlow v2.0

Native Android classroom prototype for President University’s Information Systems program. EventFlow lets an Event Coordinator plan an event, explain crew eligibility, assign work, publish updates, and review the crew’s progress on the same device.

## Demo accounts

| Role | Login | Password |
| --- | --- | --- |
| Event Coordinator | `coordinator@eventflow.example` | `EventFlow24` |
| Event Crew | `alya@eventflow.example` or `EF-024` | `EventFlow24` |

Authentication is simulated locally. Sign out to switch demo accounts. All names and contact details are synthetic.

## Capabilities by role

| Capability | Event Coordinator | Event Crew |
| --- | --- | --- |
| Events and requirements | Create, edit, publish, start, complete | View published events on own roster |
| Crew eligibility and rosters | Evaluate, filter, select, remove, replace | View assigned events and crew contacts |
| Tasks | Create, assign, edit, reassign, monitor | View and update own tasks |
| Rundown | Add entries, edit time and location, publish changes | View selected event’s rundown and relevant changes |
| Alerts | Publish to all assigned crew or an individual, inspect receipts | Read and acknowledge own alerts |
| Demo data | Reset after confirmation | View profile and sign out |

## Coordinator-to-crew demo

1. Sign in as **Event Coordinator**. In **Manage Events**, open the **Draft** Campus Arts Festival dated **2027-05-15**. The published edition dated 2026-05-15 preserves the original wristband demo.
2. Open **Crew requirements and roster**. Edit the **Stage** requirement to verify a capacity of **3** and required skill **Stage setup**. Select **Evaluate Stage crew**.
3. Open **Show filters** and select **Stage** and **Stage setup**. Open **Nadia Rahma** and **Raka Pratama**. Nadia’s availability ends at 17:00. Raka has an overlapping Media Night Rehearsal. Both dialogs explain the reason and omit the Select action.
4. Open **Alya Putri**, **Maya Anggraini**, and **Faris Wijaya** and select each candidate. Choose **Confirm crew roster**, then confirm the three names.
5. In **Task assignments**, create a Stage task such as “Verify stage marks,” add instructions, and select **Alya Putri** in **Assigned crew**. Save the task.
6. Return to Event Details and **Publish event**. Open **Rundown management**, edit **19:30 Main Performance** to **19:45**, enter a reason, check **Publish a schedule alert to the assigned crew**, and save.
7. Log out from the coordinator dashboard, then log in as **Alya**. Choose **Switch event** on Home or **Assigned Events** under More. Select the 2027 festival.
8. Check the new task and updated rundown. Start or complete the task. In **Alerts**, open the schedule change and choose **Acknowledge**. Opening the alert alone records Read.
9. Return as Coordinator and select **Crew Monitoring** for the 2027 festival. Expect **3 assigned crew**, **1 of 1 tasks completed**, and **1 of 3 acknowledged**. Open the alert row for per-person receipts.
10. Close and reopen the app to verify persistence. As Coordinator, choose **Reset Demo Data** and confirm to restore the starting roster, schedule, and statuses.

## Eligibility rules

The same deterministic evaluator powers recommendations and validates the final roster. It returns the first matching outcome in this order.

| Priority | Outcome | Rule |
| --- | --- | --- |
| 1 | Already assigned | The crew member is on this event’s roster |
| 2 | Inactive | The synthetic crew profile is inactive |
| 3 | Division mismatch | The member’s division differs from the requirement |
| 4 | Missing required skill | The required skill is absent from the profile |
| 5 | Unavailable | The availability window does not cover the entire event |
| 6 | Schedule conflict | Another assignment overlaps the event on the same date |
| 7 | Eligible but not selected | All matching criteria pass and the division is at capacity |
| 8 | Eligible | The candidate meets the requirements and a position remains |

Intervals have an inclusive start and exclusive end for conflict checks, so consecutive events can touch without overlapping. Draft rosters reserve crew. Completed events no longer reserve time. Search matches names and IDs. Filters narrow the results while keeping each candidate’s reason visible. Replacing a member reuses that person’s division position. Removing or replacing a member returns their open tasks to the unassigned Pending queue and retains attribution for completed work.

## Technical architecture

- **Java and Android XML** with the existing `com.eventflow.app` ID and shared navy, turquoise, white, and rose UI components.
- **MainActivity** retains the crew screens and XML shell. **CoordinatorUi** provides the coordinator dashboard, editors, roster, filters, and monitoring.
- **PlanData** defines stable event, crew, task, rundown, and alert records and a catalog of 20 synthetic crew profiles. **EligibilityRules** evaluates candidates without dependencies on UI or persistence.
- **EventStore** keeps a versioned JSON snapshot in SharedPreferences. Events relate to division requirements, a roster, tasks, rundown entries and alerts. Each alert contains a recipient map with independent Unread, Read, and Acknowledged states. A schedule alert keeps the published change for receipt history while the event’s current schedule comes from one rundown.
- **DemoPlan** imports v1 task, session, and alert preferences on first use. A saved backup can recover the previous valid snapshot. If neither copy can be read, the app explains the problem and shows a read-only demo until the coordinator confirms a reset.
- **Gradle 8.9, AGP 8.7.3, JDK 17, compile SDK 35, target SDK 34, minimum SDK 24.** The app runs offline with no new dependencies.

## Build and verification

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug
```

Use a full JDK 17 and Android SDK Platform 35 with Build-Tools 34.0.0. Install the debug APK produced at `app/build/outputs/apk/debug/app-debug.apk`. If upgrading an install signed with a different debug key, test on a fresh emulator to preserve the original installation’s app data.

**Cloud verification:** the debug build and APK signature check passed. Robolectric passed **26 of 26 test runs** across API 24 and 35, including a coordinator-to-crew UI walkthrough and v1 regression tests. Android Lint reported **0 errors and 3 warnings** for the older target SDK, the legacy backup configuration, and a suggested plural resource for the roster-selection counter.

[Download the v2.0 debug APK](docs/demo/EventFlow-v2.0-debug.apk). SHA-256 `947f6a713f963daafbe60d398f86e8eed0f934724d7fe6522241cfa3b6c714f7`.

**Native emulator smoke check:** on API 24, the coordinator inspected unavailable and overlapping candidates, saved a three-person roster and published the event. After installing the final debug APK with the demo data intact, Alya signed in, opened the published event and retained access after restarting the app. The full task-completion and alert-acknowledgment handoff was verified through the automated UI tests. Coordinator screenshots were captured during the earlier v2 emulator smoke run. The crew capture shows the final APK.

### Changed files

| Files | Purpose |
| --- | --- |
| `MainActivity.java`, `strings.xml` | Role routing, shared views, event switching and crew integration |
| `CoordinatorUi.java` | Coordinator workflows and validation feedback |
| `PlanData.java`, `EligibilityRules.java` | Demo crew master data, entities, eligibility and overlap rules |
| `EventStore.java`, `DemoPlan.java` | Shared JSON state, access checks, migration, demo seed and reset |
| `EventFlowTest.java`, `CoordinatorStoreTest.java` | Legacy, eligibility, persistence, and cross-role workflow tests |
| `app/build.gradle`, `gradlew` | v2 version metadata and executable wrapper |
| `README.md`, `docs/demo/EventFlow-v2.0-debug.apk` | Demo, architecture, verification, limitations and the built debug APK |
| `docs/screenshots/v2/` | Actual API 24 emulator captures |

## Known limitations

EventFlow is a single-device demonstration. Crew data and availability are seeded, and Alya is the only crew login. Other profiles demonstrate roster and eligibility decisions. The prototype supports single-day events with local 24-hour times. It does not synchronize devices, send push notifications, or enforce production authentication or authorization.

## Coordinator emulator captures

| Dashboard | Requirements | Eligible candidates |
| --- | --- | --- |
| <img src="docs/screenshots/v2/01-coordinator-dashboard.webp" width="220" alt="Coordinator dashboard"> | <img src="docs/screenshots/v2/02-crew-requirements.webp" width="220" alt="Stage crew requirement"> | <img src="docs/screenshots/v2/03-eligible-candidates.webp" width="220" alt="Eligible and recommended crew candidates"> |

| Conflict explanation | Confirmed roster | Published event |
| --- | --- | --- |
| <img src="docs/screenshots/v2/04-schedule-conflict.webp" width="220" alt="Why Raka has a schedule conflict"> | <img src="docs/screenshots/v2/05-confirmed-roster.webp" width="220" alt="Three assigned Stage crew members"> | <img src="docs/screenshots/v2/06-published-event.webp" width="220" alt="Published Campus Arts Festival"> |

<img src="docs/screenshots/v2/07-crew-published-event.webp" width="220" alt="Alya’s dashboard for the published Campus Arts Festival">

## Original crew screens

The v1 screenshots below document the original crew experience.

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
