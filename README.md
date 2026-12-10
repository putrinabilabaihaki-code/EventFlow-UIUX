# EventFlow — Group 4 UI/UX

**Final submission | President University, 2026**

[Final Figma design (V1 and V2.0.1)](https://www.figma.com/design/DmHuQE2YXvOmKZxgiKShe5) · [Download final APK](docs/demo/EventFlow-Group%204-UIUX.apk)

The final improvement addresses lecturer feedback through coordinator-controlled event enrollment. Crew members do not self-enroll.

Native Android classroom prototype for President University’s Information Systems program. Administrators create accounts, event coordinators manage staffing and event operations, and crew members see their assigned events, tasks, and updates.

## Final submission documents

- [Final Project Report (PDF)](docs/submission/EventFlow_Final_Report.pdf)
- [Final Presentation (PowerPoint)](docs/submission/EventFlow_FinalPresentation.pptx)
- [Final Figma design](https://www.figma.com/design/DmHuQE2YXvOmKZxgiKShe5)
- [Latest release — EventFlow v2.0.1](https://github.com/putrinabilabaihaki-code/EventFlow-UIUX/releases/tag/v2.0.1)

## Demo accounts

| Role | Login | Password |
| --- | --- | --- |
| EventFlow Admin | `admin@eventflow.example` | `EventFlow24` |
| Event Coordinator · Alya Putri | `coordinator@eventflow.example` | `EventFlow24` |
| Stage Crew · Alya Maesaroh | `alya@eventflow.example` or `EF-024` | `EventFlow24` |

Sign out to switch accounts. All seeded contacts are synthetic. The directory counts accounts that can sign in. The other seeded crew profiles are available for coordinator eligibility demonstrations.

## Capabilities by role

| Capability | Event Coordinator | Event Crew |
| --- | --- | --- |
| Events and requirements | Create, edit, publish, start, complete | View published events on own roster |
| Crew eligibility and rosters | Evaluate, filter, select, remove, replace | View assigned events and crew contacts |
| Tasks | Create, assign, edit, reassign, monitor | View and update own tasks |
| Rundown | Add entries, edit time and location, publish changes | View selected event’s rundown and relevant changes |
| Alerts | Publish to all assigned crew or an individual, inspect receipts | Read and acknowledge own alerts |
| Demo data | Reset after confirmation | View profile and sign out |

## Administrator demo

1. Sign in as **EventFlow Admin** and open **Create account**. Start with an **Event Coordinator**, and use a unique email or login ID and a password of at least eight characters.
2. Return to the account directory and create a **Crew Member**. Pick **Stage**. To qualify for the draft festival's Stage requirement, enter **Stage setup** and choose a daily availability window that covers the event.
3. Confirm that the account directory lists both new accounts. Sign out and sign in with each new login. The coordinator can plan events. The new crew account has an empty workspace until a coordinator assigns it to a published event.
4. In the coordinator workspace, open the draft festival's **Crew requirements and roster**, select **Evaluate Stage crew**, and search the new crew member by name.

## Coordinator-to-crew demo

1. Sign in as **Event Coordinator**. In **Events**, open the **Draft** Campus Arts Festival dated **2027-05-15**. The published edition dated 2026-05-15 preserves the original wristband demo.
2. Open **Crew requirements and roster**. Edit the **Stage** requirement to verify a capacity of **3** and required skill **Stage setup**. Select **Evaluate Stage crew**.
3. Open **Show filters** and select **Stage** and **Stage setup**. Open **Nadia Rahma** and **Raka Pratama**. Nadia’s availability ends at 17:00. Raka has an overlapping Media Night Rehearsal. Both dialogs explain the reason and omit the Select action.
4. Open **Alya Maesaroh**, **Maya Anggraini**, and **Faris Wijaya** and select each candidate. Choose **Confirm crew roster**, then confirm the three names.
5. In **Task assignments**, create a Stage task such as “Verify stage marks,” add instructions, and select **Alya Maesaroh** in **Assigned crew**. Save the task.
6. Return to Event Details and **Publish event**. Open **Rundown management**, edit **19:30 Main Performance** to **19:45**, enter a reason, check **Publish a schedule alert to the assigned crew**, and save.
7. Log out from **More**, then log in as **Alya**. Choose **Switch event** on Home or **Assigned Events** under More. Select the 2027 festival.
8. Check the new task and updated rundown. Start or complete the task. In **Alerts**, open the schedule change and choose **Acknowledge**. Opening the alert alone records Read.
9. Return as Coordinator and select **More → Crew Monitoring** for the 2027 festival. Expect **3 assigned crew**, **1 of 1 tasks completed**, and **1 of 3 acknowledged**. Open the alert row for per-person receipts.
10. Close and reopen the app to verify persistence. As Coordinator, choose **More → Reset Demo Data** and confirm to restore the starting roster, schedule, and statuses. The account directory is retained.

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

- **Java and Android XML** with the existing `com.eventflow.app` ID and shared navy, mint, periwinkle, amber, and coral UI components.
- **MainActivity** retains the crew screens and XML shell. **CoordinatorUi** provides event operations and **AdminUi** provides the account directory and account creation form.
- **PlanData** defines stable event, crew, task, rundown, and alert records and a catalog of 20 synthetic crew profiles. **EligibilityRules** evaluates candidates without dependencies on UI or persistence.
- **LocalAccounts** tracks a stable identity for each session and stores new passwords as salted PBKDF2 hashes. Each crew session has its own selected event. Existing signed-in sessions and roster links retain the original crew ID.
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

[Download EventFlow-Group 4-UIUX.apk](docs/demo/EventFlow-Group%204-UIUX.apk) — final V2.0.1 classroom debug build. Earlier builds are retained for development history.

See [v2.0.1 verification and preservation checklist](docs/v2.0.1-verification.md) for build checks and known capture limitations. The final development report records 30 passing Robolectric runs across API 24/35, zero lint errors, and four warnings; the on-device screenshot gallery was collected separately.

## Known limitations

EventFlow stores accounts and event operations on the device for the classroom demo. It supports single-day events and local 24-hour times. Cross-device synchronization and push notifications require services outside this prototype. Local authentication and role checks demonstrate the product workflow and are unsuitable for production security. Daily availability for newly created accounts uses the same window every day.

## Final V2.0.1 interface gallery — actual app screenshots

These are **27 real application screens** from the final Admin, Coordinator and Crew workspaces, captured after the V2.0.1 UI refresh. They are also arranged by role and workflow on the [final Figma board](https://www.figma.com/design/DmHuQE2YXvOmKZxgiKShe5?node-id=8-2). Unlike the historical captures below, **these show the final submission UI**.

### Administrator — account management

| Account directory | Create account | Additional Admin state |
| --- | --- | --- |
| <img src="docs/screenshots/v2.0.1/admin/01-account-directory.png" width="215" alt="EventFlow Admin accounts"> | <img src="docs/screenshots/v2.0.1/admin/02-create-account.png" width="215" alt="EventFlow Admin create account"> | <img src="docs/screenshots/v2.0.1/admin/03-account-screen.png" width="215" alt="EventFlow Admin screen"> |

### Coordinator — crew enrollment and event management

| Coordinator dashboard | Crew requirements | Eligibility evaluation |
| --- | --- | --- |
| <img src="docs/screenshots/v2.0.1/coordinator/01-dashboard.png" width="215" alt="Coordinator event dashboard"> | <img src="docs/screenshots/v2.0.1/coordinator/02-crew-requirements.png" width="215" alt="Stage crew requirements"> | <img src="docs/screenshots/v2.0.1/coordinator/03-eligibility-evaluation.png" width="215" alt="Crew eligibility results"> |

| Confirmed roster | Event details | Event alerts |
| --- | --- | --- |
| <img src="docs/screenshots/v2.0.1/coordinator/04-confirmed-roster.png" width="215" alt="Confirmed crew roster"> | <img src="docs/screenshots/v2.0.1/coordinator/06-event-details.png" width="215" alt="Coordinator event details"> | <img src="docs/screenshots/v2.0.1/coordinator/07-alert-management.png" width="215" alt="Coordinator alert management"> |

[Browse all 13 Coordinator screenshots](docs/screenshots/v2.0.1/coordinator).

### Crew — assigned events and operations

| Crew dashboard | Assigned events | My assignments |
| --- | --- | --- |
| <img src="docs/screenshots/v2.0.1/crew/06-event-dashboard.png" width="215" alt="Crew event dashboard"> | <img src="docs/screenshots/v2.0.1/crew/07-assigned-events.png" width="215" alt="Crew assigned events"> | <img src="docs/screenshots/v2.0.1/crew/10-event-assignments.png" width="215" alt="Crew assignments"> |

| Live rundown | Alerts | Crew workspace |
| --- | --- | --- |
| <img src="docs/screenshots/v2.0.1/crew/09-event-rundown.png" width="215" alt="Crew live rundown"> | <img src="docs/screenshots/v2.0.1/crew/04-alerts.png" width="215" alt="Crew alerts"> | <img src="docs/screenshots/v2.0.1/crew/01-home.png" width="215" alt="Crew workspace"> |

[Browse all 11 Crew screenshots](docs/screenshots/v2.0.1/crew).

### Final role-based user flow

**Admin creates an account → Coordinator creates an event → defines staffing requirements → evaluates eligibility → confirms crew enrollment → assigns tasks and publishes the event → Crew checks assigned events, tasks, rundown and alerts → Coordinator monitors progress.**

This is an offline, local-data academic prototype. There is no self-enrollment, remote account synchronization, push notification delivery or production backend.

## Historical screenshots (v2.0 and v1.0)

<details>
<summary>Expand original screenshots — previous builds, not the final V2.0.1 UI</summary>

### Previous v2.0 emulator captures

| Dashboard | Requirements | Eligible candidates |
| --- | --- | --- |
| <img src="docs/screenshots/v2/01-coordinator-dashboard.webp" width="220" alt="Coordinator dashboard"> | <img src="docs/screenshots/v2/02-crew-requirements.webp" width="220" alt="Stage crew requirement"> | <img src="docs/screenshots/v2/03-eligible-candidates.webp" width="220" alt="Eligible and recommended crew candidates"> |

| Conflict explanation | Confirmed roster | Published event |
| --- | --- | --- |
| <img src="docs/screenshots/v2/04-schedule-conflict.webp" width="220" alt="Why Raka has a schedule conflict"> | <img src="docs/screenshots/v2/05-confirmed-roster.webp" width="220" alt="Three assigned Stage crew members"> | <img src="docs/screenshots/v2/06-published-event.webp" width="220" alt="Published Campus Arts Festival"> |

<img src="docs/screenshots/v2/07-crew-published-event.webp" width="220" alt="Alya’s dashboard for the published Campus Arts Festival">

### Original crew screens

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

</details>
