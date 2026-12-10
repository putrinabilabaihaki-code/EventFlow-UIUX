package com.eventflow.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;

import static com.eventflow.app.DemoPlan.PLANNING_EVENT;
import static com.eventflow.app.PlanData.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {24, 35})
public class CoordinatorStoreTest {
    private static final String STAGE = "Stage";
    private SharedPreferences prefs;
    private EventStore store;

    @Before
    public void setup() {
        prefs = RuntimeEnvironment.getApplication().getSharedPreferences("eventflow", Context.MODE_PRIVATE);
        prefs.edit().clear().commit();
        store = new EventStore(prefs);
    }

    @Test
    public void validAndInvalidCredentialsDetermineRole() {
        assertNull(store.role());
        assertFalse(store.signIn(COORDINATOR_EMAIL, "bad"));
        assertFalse(store.signIn("unknown@eventflow.example", EventData.PASSWORD));
        assertNull(store.role());
        assertTrue(store.signIn(" " + COORDINATOR_EMAIL.toUpperCase(java.util.Locale.ROOT) + " ", EventData.PASSWORD));
        assertEquals(Role.COORDINATOR, new EventStore(prefs).role());
        store.signOut();
        assertNull(new EventStore(prefs).role());
        crew();
        assertThrows(IllegalArgumentException.class, store::events);
        assertThrows(IllegalArgumentException.class, () -> store.saveRequirement(PLANNING_EVENT, STAGE, 3, STAGE_SKILL));
        assertThrows(IllegalArgumentException.class, store::reset);
    }

    @Test
    public void adminCreatesPersistentAccountsWithRoleAndAssignmentIsolation() {
        String password = "NewDemo123!";
        assertTrue(store.signIn(LocalAccounts.ADMIN_LOGIN, EventData.PASSWORD));
        assertEquals("EventFlow Admin", store.account().name());
        assertThrows(IllegalArgumentException.class, store::events);
        LocalAccounts accounts = store.accounts;
        assertThrows(IllegalArgumentException.class, () -> accounts.create("Copy", "  EF-024 ",
                Role.CREW, STAGE, "", "08:00", "23:59", password, password));
        assertThrows(IllegalArgumentException.class, () -> accounts.create("Crew", "crew-test",
                Role.CREW, STAGE, "", "08:00", "23:59", password, "Mismatch"));
        assertThrows(IllegalArgumentException.class, () -> accounts.create("Admin copy", "admin2",
                Role.ADMIN, "", "", "", "", password, password));
        accounts.create("New Coordinator", "  Coordinator-Test  ", Role.COORDINATOR, "",
                "", "", "", password, password);
        String crewId = accounts.create("New Stage Crew", "crew-test", Role.CREW, STAGE,
                STAGE_SKILL, "08:00", "23:59", password, password).id();
        assertThrows(IllegalArgumentException.class, () -> accounts.create("Duplicate", " CREW-TEST ",
                Role.CREW, STAGE, "", "08:00", "23:59", password, password));
        assertEquals(5, accounts.directory().size());
        String saved = prefs.getString("account.v1." + crewId, "");
        assertTrue(saved.contains("\"salt\""));
        assertTrue(saved.contains("\"hash\""));
        assertFalse(saved.contains(password));

        store.signOut();
        store = new EventStore(prefs);
        assertTrue(store.signIn(" CREW-TEST ", password));
        assertEquals(crewId, store.account().id());
        assertTrue(store.crewEvents().isEmpty());
        assertEquals(0, store.selectedEvent());
        assertThrows(IllegalArgumentException.class, store::events);
        assertThrows(IllegalArgumentException.class, store.accounts::directory);

        store.signOut();
        assertTrue(store.signIn("COORDINATOR-TEST", password));
        assertEquals(Role.COORDINATOR, store.role());
        assertThrows(IllegalArgumentException.class, store.accounts::directory);
        assertEquals("New Stage Crew", store.member(crewId).name());
        decision(crewId, Eligibility.ELIGIBLE);
        store.assignCrew(PLANNING_EVENT, STAGE, Collections.singletonList(crewId), null);
        int task = createTask(crewId);
        store.advanceEvent(PLANNING_EVENT);
        store.signOut();

        store = new EventStore(prefs);
        assertTrue(store.signIn("crew-test", password));
        assertEquals(PLANNING_EVENT, store.selectedEvent());
        assertEquals(task, store.taskList(PLANNING_EVENT).get(0).id());
        store.signOut();
        crew();
        assertFalse(store.crewEvents().stream().anyMatch(event -> event.id() == PLANNING_EVENT));
        assertEquals("Alya Maesaroh", store.account().name());
    }

    @Test
    public void eventAndRequirementsRejectInvalidOrDuplicateInput() {
        coordinator();
        assertThrows(IllegalArgumentException.class,
                () -> store.saveEvent(0, " ", "", DEMO_DATE, "16:00", "19:00", "Studio"));
        assertThrows(IllegalArgumentException.class,
                () -> store.saveEvent(0, "Show", "", "2027-02-29", "16:00", "19:00", "Studio"));
        assertThrows(IllegalArgumentException.class,
                () -> store.saveEvent(0, "Show", "", DEMO_DATE, "19:00", "19:00", "Studio"));
        assertThrows(IllegalArgumentException.class,
                () -> store.saveEvent(0, "Show", "", DEMO_DATE, "24:15", "19:00", "Studio"));
        assertThrows(IllegalArgumentException.class,
                () -> store.saveRequirement(PLANNING_EVENT, STAGE, 0, STAGE_SKILL));
        assertThrows(IllegalArgumentException.class,
                () -> store.saveRequirement(PLANNING_EVENT, STAGE, -1, STAGE_SKILL));
        int id = store.saveEvent(0, "Show", "Description", DEMO_DATE, "16:00", "19:00", "Studio");
        assertEquals(EventStatus.DRAFT, store.event(id).status());
        assertThrows(IllegalArgumentException.class,
                () -> store.saveEvent(0, " show ", "", DEMO_DATE, "16:00", "19:00", "Studio"));
        assertThrows(IllegalArgumentException.class, () -> store.advanceEvent(id));
        store.saveEvent(id, "Show", "", DEMO_DATE, "16:00", "20:00", "Studio B");
        assertEquals("Studio B", new EventStore(prefs).event(id).venue());
    }

    @Test
    public void evaluatesAllRulesAndUsesDeterministicPriority() {
        coordinator();
        assertEquals(20, MEMBERS.size());
        decision("EF-024", Eligibility.ELIGIBLE);
        decision("EF-027", Eligibility.UNAVAILABLE);
        decision("EF-028", Eligibility.CONFLICT);
        decision("EF-029", Eligibility.SKILL);
        decision("EF-030", Eligibility.INACTIVE);
        decision("EF-032", Eligibility.DIVISION);
        assignThree();
        decision("EF-024", Eligibility.ASSIGNED);
        decision("EF-031", Eligibility.NOT_SELECTED);
        decision("EF-027", Eligibility.UNAVAILABLE); // The capacity rule is last.
        assertTrue(store.eligibility(PLANNING_EVENT, STAGE, "EF-031", "EF-024").selectable());
        assertFalse(EligibilityRules.overlaps(
                new Event(10, "A", "", DEMO_DATE, "08:00", "10:00", "Hall", EventStatus.DRAFT),
                new Event(11, "B", "", DEMO_DATE, "10:00", "12:00", "Hall", EventStatus.PUBLISHED)));
        assertFalse(member("EF-027").availability().covers(new Event(11, "B", "", "2027-05-16",
                "10:00", "12:00", "Hall", EventStatus.DRAFT)));
    }

    @Test
    public void rosterWritesRejectInvalidCandidatesAndAreAtomic() {
        coordinator();
        for (String id : Arrays.asList("EF-027", "EF-028", "EF-029", "EF-030", "EF-032")) {
            assertThrows(IllegalArgumentException.class,
                    () -> store.assignCrew(PLANNING_EVENT, STAGE, Arrays.asList("EF-024", id), null));
        }
        assertThrows(IllegalArgumentException.class,
                () -> store.assignCrew(PLANNING_EVENT, STAGE, Arrays.asList("EF-024", "EF-024"), null));
        assertEquals(0, store.rosterSize(PLANNING_EVENT));
        assignThree();
        assertThrows(IllegalArgumentException.class,
                () -> store.assignCrew(PLANNING_EVENT, STAGE, Collections.singletonList("EF-031"), null));
        assertThrows(IllegalArgumentException.class,
                () -> store.assignCrew(PLANNING_EVENT, STAGE, Collections.singletonList("EF-027"), "EF-024"));
        assertThrows(IllegalArgumentException.class,
                () -> store.saveRequirement(PLANNING_EVENT, STAGE, 2, STAGE_SKILL));
        assertEquals(3, new EventStore(prefs).rosterSize(PLANNING_EVENT));
    }

    @Test
    public void taskAssignmentsAreScopedAndReplacementUnassignsOpenTasks() {
        coordinator();
        assignThree();
        assertThrows(IllegalArgumentException.class, () -> createTask("EF-031"));
        assertThrows(IllegalArgumentException.class, () -> store.saveTask(PLANNING_EVENT, 0, "Check passes",
                "", EventData.CREW_ID, "Security", "17:30", "Gate A", Priority.Normal, TaskStatus.PENDING));
        int id = createTask(EventData.CREW_ID);
        assertEquals(1, store.affectedTasks(PLANNING_EVENT, EventData.CREW_ID));
        store.assignCrew(PLANNING_EVENT, STAGE, Collections.singletonList("EF-031"), EventData.CREW_ID);
        assertEquals("", store.task(PLANNING_EVENT, id).crewId());
        assertEquals(TaskStatus.PENDING, store.task(PLANNING_EVENT, id).status());
        assertEquals(3, store.rosterSize(PLANNING_EVENT));
        store.saveTask(PLANNING_EVENT, id, "Check passes", "", "EF-031", STAGE, "18:00",
                "Gate A", Priority.High, TaskStatus.IN_PROGRESS);
        store.removeCrew(PLANNING_EVENT, "EF-031");
        assertEquals("", store.task(PLANNING_EVENT, id).crewId());
        assertEquals(TaskStatus.PENDING, store.task(PLANNING_EVENT, id).status());
        assertEquals(2, store.rosterSize(PLANNING_EVENT));
    }

    @Test
    public void fullDemoSharesPublicationTaskRundownAndAlertProgressAcrossLogins() {
        coordinator();
        store.saveRequirement(PLANNING_EVENT, STAGE, 3, STAGE_SKILL);
        assignThree();
        int alyaTask = createTask(EventData.CREW_ID);
        int otherTask = createTask("EF-025");
        assertThrows(IllegalArgumentException.class, () -> store.publishAlert(PLANNING_EVENT,
                "General", "Reminder", "Message", Priority.Normal, ""));
        crew();
        assertFalse(store.crewEvents().stream().anyMatch(event -> event.id() == PLANNING_EVENT));
        assertThrows(IllegalArgumentException.class, () -> store.taskList(PLANNING_EVENT));
        coordinator();
        store.advanceEvent(PLANNING_EVENT);
        store.saveRundown(PLANNING_EVENT, 220, "Main Performance", "19:45", "Main Stage",
                "Performer delayed.", true);
        Alert alert = store.alertList(PLANNING_EVENT).get(0);
        assertEquals(3, store.alertRecipientCount(PLANNING_EVENT, alert.id()));
        assertThrows(IllegalArgumentException.class,
                () -> store.saveRundown(PLANNING_EVENT, 220, "Main Performance", "19:45",
                        "Main Stage", "", true));
        store.publishAlert(PLANNING_EVENT, "Task", "Maya only", "Check passes", Priority.Normal, "EF-025");

        crew();
        store.selectEvent(PLANNING_EVENT);
        assertEquals(PLANNING_EVENT, new EventStore(prefs).selectedEvent());
        assertEquals(1, store.taskList(PLANNING_EVENT).size());
        assertThrows(IllegalArgumentException.class,
                () -> store.updateCrewTask(PLANNING_EVENT, otherTask, TaskStatus.COMPLETED));
        assertEquals("19:45", store.rundownEntry(PLANNING_EVENT, 220).time());
        assertEquals("19:30", alert.oldTime());
        assertEquals(1, store.alertList(PLANNING_EVENT).size());
        store.updateCrewTask(PLANNING_EVENT, alyaTask, TaskStatus.IN_PROGRESS);
        store.updateCrewTask(PLANNING_EVENT, alyaTask, TaskStatus.COMPLETED);
        store.updateCrewAlert(PLANNING_EVENT, alert.id(), EventStore.READ);
        assertEquals(EventStore.READ, new EventStore(prefs).crewAlertStatus(PLANNING_EVENT, alert.id()));

        coordinator();
        assertEquals(0, store.acknowledgedCount(PLANNING_EVENT, alert.id()));
        assertTrue(store.receiptSummary(PLANNING_EVENT, alert.id()).contains("Alya Maesaroh · Read"));
        crew();
        store.updateCrewAlert(PLANNING_EVENT, alert.id(), EventStore.ACKNOWLEDGED);
        coordinator();
        store = new EventStore(prefs);
        assertEquals(3, store.rosterSize(PLANNING_EVENT));
        assertEquals(TaskStatus.COMPLETED, store.task(PLANNING_EVENT, alyaTask).status());
        assertEquals(1, store.acknowledgedCount(PLANNING_EVENT, alert.id()));
        assertTrue(store.receiptSummary(PLANNING_EVENT, alert.id()).contains("Alya Maesaroh · Acknowledged"));

        store.reset();
        store = new EventStore(prefs);
        assertEquals(0, store.rosterSize(PLANNING_EVENT));
        assertEquals(EventStatus.DRAFT, store.event(PLANNING_EVENT).status());
        assertEquals("19:30", store.rundownEntry(PLANNING_EVENT, 220).time());
        assertTrue(store.alertList(PLANNING_EVENT).isEmpty());
        decision("EF-028", Eligibility.CONFLICT);
    }

    @Test
    public void upgradeKeepsLegacyCrewSessionTaskAndAlertState() {
        prefs.edit().clear().putBoolean("login", true).putBoolean("task0", true)
                .putBoolean("read0", true).putBoolean("ack0", false).putBoolean("read1", true).commit();
        store = new EventStore(prefs);
        assertEquals(Role.CREW, store.role());
        assertEquals(TaskStatus.COMPLETED, store.task(DemoPlan.ORIGINAL_EVENT, 100).status());
        assertEquals(EventStore.READ, store.crewAlertStatus(DemoPlan.ORIGINAL_EVENT, 300));
        assertEquals(EventStore.ACKNOWLEDGED, store.crewAlertStatus(DemoPlan.ORIGINAL_EVENT, 301));
        assertTrue(prefs.contains("task0"));
    }

    @Test
    public void corruptDataUsesBackupOrRequiresExplicitReset() {
        coordinator();
        int id = createTask("");
        prefs.edit().putString("planning.v2", "damaged").commit();
        store = new EventStore(prefs);
        assertTrue(store.notice().contains("Recovered"));
        assertTrue(store.taskList(PLANNING_EVENT).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> store.task(PLANNING_EVENT, id));
        createTask("");
        assertTrue(new EventStore(prefs).notice().isEmpty());

        prefs.edit().putString("planning.v2", "damaged").remove("planning.v2.backup").commit();
        store = new EventStore(prefs);
        assertTrue(store.notice().contains("read-only"));
        assertThrows(IllegalArgumentException.class, () -> createTask(""));
        assertEquals("damaged", prefs.getString("planning.v2", null));
        store.reset();
        assertTrue(new EventStore(prefs).notice().isEmpty());
    }

    private int createTask(String crewId) {
        store.saveTask(PLANNING_EVENT, 0, "Check passes", "Count and sort passes", crewId, STAGE,
                "18:00", "Gate A", Priority.High, TaskStatus.PENDING);
        var tasks = store.taskList(PLANNING_EVENT);
        return tasks.get(tasks.size() - 1).id();
    }

    private void decision(String crewId, Eligibility expected) {
        Decision result = store.eligibility(PLANNING_EVENT, STAGE, crewId, null);
        assertEquals(expected, result.status());
        assertFalse(result.reason().isEmpty());
    }

    private void assignThree() {
        store.assignCrew(PLANNING_EVENT, STAGE, Arrays.asList("EF-024", "EF-025", "EF-026"), null);
    }

    private void coordinator() {
        store.signOut();
        assertTrue(store.signIn(COORDINATOR_EMAIL, EventData.PASSWORD));
    }

    private void crew() {
        store.signOut();
        assertTrue(store.signIn(EventData.CREW_ID, EventData.PASSWORD));
        assertEquals(Role.CREW, store.role());
    }
}
