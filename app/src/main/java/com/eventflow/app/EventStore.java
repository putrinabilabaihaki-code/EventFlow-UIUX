package com.eventflow.app;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Locale;

import static com.eventflow.app.PlanData.*;

final class EventStore {
    private static final String STATE = "planning.v2";
    private static final String BACKUP = "planning.v2.backup";
    private static final int SCHEMA = 1;
    static final int UNREAD = 0;
    static final int READ = 1;
    static final int ACKNOWLEDGED = 2;

    private final SharedPreferences prefs;
    final LocalAccounts accounts;
    private JSONObject data;
    private String lastGood;
    private String notice = "";

    EventStore(SharedPreferences prefs) {
        this.prefs = prefs;
        accounts = new LocalAccounts(prefs);
        String stored = preference(STATE);
        if (stored == null && !prefs.contains(STATE)) {
            data = DemoPlan.seed(prefs);
            save();
            return;
        }
        data = decode(stored);
        if (data != null) {
            lastGood = stored;
            return;
        }
        String backup = preference(BACKUP);
        data = decode(backup);
        if (data != null) {
            lastGood = backup;
            notice = "Recovered the previous valid save after detecting damaged local data.";
            return;
        }
        data = DemoPlan.seed(prefs);
        notice = "Saved data could not be loaded. Demo data is read-only until you confirm a reset.";
    }

    private String preference(String key) {
        Object value = prefs.getAll().get(key);
        return value instanceof String ? (String) value : null;
    }

    private JSONObject decode(String saved) {
        if (saved == null) return null;
        try {
            JSONObject parsed = new JSONObject(saved);
            if (parsed.getInt("schema") != SCHEMA || parsed.getInt("next") < 1000) return null;
            Set<Integer> eventIds = new HashSet<>();
            Set<Integer> ids = new HashSet<>();
            Set<String> slots = new HashSet<>();
            Set<String> crewAssignments = new HashSet<>();
            JSONArray events = parsed.getJSONArray("events");
            for (int i = 0; i < events.length(); i++) {
                Event event = readEvent(events.getJSONObject(i));
                validateDate(event.date());
                validateTime(event.start());
                validateTime(event.end());
                if (!ids.add(event.id()) || event.id() <= 0 || event.id() >= parsed.getInt("next")
                        || event.end().compareTo(event.start()) <= 0) return null;
                eventIds.add(event.id());
            }
            for (String key : new String[]{"requirements", "assignments", "tasks", "rundown", "alerts"}) {
                JSONArray list = parsed.getJSONArray(key);
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.getJSONObject(i);
                    int event = item.getInt("event");
                    if (!eventIds.contains(event)) return null;
                    if (key.equals("requirements") || key.equals("assignments")) {
                        String division = item.getString("division");
                        if (!DIVISIONS.contains(division)) return null;
                        String slot = event + ":" + division;
                        if (key.equals("requirements")) {
                            if (!slots.add(slot) || item.getInt("capacity") <= 0) return null;
                        } else {
                            String crew = item.getString("crew");
                            if (!slots.contains(slot) || member(crew) == null
                                    || !crewAssignments.add(event + ":" + crew)) return null;
                        }
                        continue;
                    }
                    int id = item.getInt("id");
                    if (!ids.add(id) || id <= 0 || id >= parsed.getInt("next")) return null;
                    if (key.equals("tasks")) {
                        Task task = readTask(item);
                        validateTime(task.deadline());
                        if (!task.crewId().isEmpty() && member(task.crewId()) == null) return null;
                        if (!task.crewId().isEmpty() && task.status() != TaskStatus.COMPLETED
                                && !crewAssignments.contains(event + ":" + task.crewId())) return null;
                    } else if (key.equals("rundown")) {
                        validateTime(item.getString("time"));
                    } else {
                        readAlert(item);
                        JSONObject recipients = item.getJSONObject("recipients");
                        for (Iterator<String> keys = recipients.keys(); keys.hasNext();) {
                            String crew = keys.next();
                            int receipt = recipients.getInt(crew);
                            if (member(crew) == null || receipt < UNREAD || receipt > ACKNOWLEDGED) return null;
                        }
                    }
                }
            }
            return parsed;
        } catch (JSONException | IllegalArgumentException e) {
            return null;
        }
    }

    String notice() { return notice; }

    boolean canWrite() { return lastGood != null || !prefs.contains(STATE); }

    LocalAccounts.Account account() { return accounts.current(); }

    Role role() { return account() == null ? null : account().role(); }

    boolean signedIn() { return account() != null; }

    boolean signIn(String id, String password) { return accounts.signIn(id, password); }

    void signOut() { accounts.signOut(); }

    private String crewId() { return role() == Role.CREW ? account().id() : ""; }

    Member member(String id) { return accounts.member(id); }

    List<Member> members() { return accounts.members(); }

    private String selectedEventKey() {
        return EventData.CREW_ID.equals(crewId()) ? "selectedEvent" : "selectedEvent." + crewId();
    }

    void reset() {
        coordinator();
        // Replace the snapshot and old migration inputs in the same preferences transaction.
        data = DemoPlan.seed(null);
        lastGood = data.toString();
        notice = "";
        SharedPreferences.Editor edit = prefs.edit().putString(STATE, lastGood).remove(BACKUP)
                .remove("selectedEvent");
        for (String key : prefs.getAll().keySet()) {
            if (key.matches("(task|read|ack)[0-9]+")) edit.remove(key);
        }
        edit.apply();
    }

    private void coordinator() {
        if (role() != Role.COORDINATOR) throw invalid("Event Coordinator access required.");
    }

    private void writable() {
        if (!canWrite()) throw invalid(notice);
    }

    private void manage() {
        coordinator();
        writable();
    }

    private void save() {
        String updated = data.toString();
        SharedPreferences.Editor editor = prefs.edit().putString(STATE, updated);
        if (lastGood != null) editor.putString(BACKUP, lastGood);
        editor.apply();
        lastGood = updated;
        notice = "";
    }

    int selectedEvent() {
        List<Event> events = crewEvents();
        Object saved = prefs.getAll().get(selectedEventKey());
        if (saved instanceof Integer) {
            for (Event event : events) if (event.id() == (Integer) saved) return event.id();
        }
        return events.isEmpty() ? 0 : events.get(0).id();
    }

    void selectEvent(int id) {
        requireCrewEvent(id);
        prefs.edit().putInt(selectedEventKey(), id).apply();
    }

    List<Event> events() {
        coordinator();
        return allEvents();
    }

    private List<Event> allEvents() {
        List<Event> result = new ArrayList<>();
        for (JSONObject item : rows("events")) result.add(readEvent(item));
        return result;
    }

    List<Event> crewEvents() {
        List<Event> result = new ArrayList<>();
        if (role() != Role.CREW) return result;
        for (Event event : allEvents()) {
            if (event.visibleToCrew() && assignment(event.id(), crewId()) != null) result.add(event);
        }
        return result;
    }

    Event event(int id) {
        if (role() != Role.COORDINATOR) requireCrewEvent(id);
        return requireEvent(id);
    }

    private Event requireEvent(int id) {
        JSONObject event = item("events", id);
        if (event == null) throw invalid("This event is no longer available.");
        return readEvent(event);
    }

    private void requireCrewEvent(int id) {
        if (role() != Role.CREW || !requireEvent(id).visibleToCrew()
                || assignment(id, crewId()) == null) {
            throw invalid("This event is not assigned to your crew account.");
        }
    }

    private static Event readEvent(JSONObject item) {
        return new Event(item.optInt("id"), string(item, "name"), string(item, "description"),
                string(item, "date"), string(item, "start"), string(item, "end"),
                string(item, "venue"), EventStatus.valueOf(string(item, "status")));
    }

    int saveEvent(int id, String name, String description, String date, String start,
                  String end, String venue) {
        manage();
        name = name.trim();
        date = date.trim();
        start = start.trim();
        end = end.trim();
        if (name.isEmpty()) throw invalid("Enter an event name.");
        validateDate(date);
        validateTime(start);
        validateTime(end);
        if (end.compareTo(start) <= 0) throw invalid("End time must be later than the start time.");
        if (venue.trim().isEmpty()) throw invalid("Enter a venue or location.");
        for (Event event : allEvents()) {
            if (event.id() != id && event.name().equalsIgnoreCase(name) && event.date().equals(date)) {
                throw invalid("An event with this name already exists on this date.");
            }
        }
        EventStatus status = id == 0 ? EventStatus.DRAFT : requireMutableEvent(id).status();
        Event updated = new Event(id, name, description.trim(), date, start, end, venue.trim(), status);
        for (Assignment assigned : rosterInternal(id)) {
            Member member = member(assigned.crewId());
            if (!member.availability().covers(updated)
                    || commitments(assigned.crewId(), id).stream()
                    .anyMatch(other -> EligibilityRules.overlaps(updated, other))) {
                throw invalid("The new time conflicts with " + member.name() + "’s availability or commitments.");
            }
        }
        for (Rundown entry : rundownInternal(id)) {
            if (entry.time().compareTo(start) < 0 || entry.time().compareTo(end) > 0) {
                throw invalid("Adjust the rundown before shortening the event time.");
            }
        }
        int savedId = id == 0 ? nextId() : id;
        upsert("events", savedId, eventRow(savedId, name, description.trim(), date, start, end,
                venue.trim(), status));
        save();
        return savedId;
    }

    void advanceEvent(int id) {
        manage();
        Event event = requireMutableEvent(id);
        EventStatus next;
        switch (event.status()) {
            case DRAFT:
                if (requirements(id).isEmpty()) throw invalid("Define at least one crew requirement before publishing.");
                if (rosterInternal(id).isEmpty()) throw invalid("Assign at least one crew member before publishing.");
                next = EventStatus.PUBLISHED;
                break;
            case PUBLISHED: next = EventStatus.IN_PROGRESS; break;
            case IN_PROGRESS: next = EventStatus.COMPLETED; break;
            default: throw invalid("This event is already complete.");
        }
        put(item("events", id), "status", next.name());
        save();
    }

    private Event requireMutableEvent(int id) {
        Event event = requireEvent(id);
        if (event.status() == EventStatus.COMPLETED) throw invalid("Completed events are read-only.");
        return event;
    }

    List<Requirement> requirements(int eventId) {
        coordinator();
        requireEvent(eventId);
        List<Requirement> result = new ArrayList<>();
        for (JSONObject item : related("requirements", eventId)) {
            result.add(new Requirement(string(item, "division"), item.optInt("capacity"), string(item, "skill")));
        }
        return result;
    }

    private Requirement requirement(int eventId, String division) {
        for (Requirement requirement : requirements(eventId)) {
            if (requirement.division().equals(division)) return requirement;
        }
        throw invalid("Add a requirement for that division first.");
    }

    void saveRequirement(int eventId, String division, int capacity, String skill) {
        manage();
        requireMutableEvent(eventId);
        if (!DIVISIONS.contains(division)) throw invalid("Choose a crew division.");
        if (capacity <= 0) throw invalid("Crew capacity must be a positive whole number.");
        if (capacity < filled(eventId, division)) throw invalid("Remove crew before reducing capacity.");
        String requiredSkill = skill.trim();
        for (Assignment assigned : rosterInternal(eventId)) {
            if (assigned.division().equals(division) && !member(assigned.crewId()).hasSkill(requiredSkill)) {
                throw invalid("The new skill would invalidate " + member(assigned.crewId()).name() + "’s assignment.");
            }
        }
        for (JSONObject existing : related("requirements", eventId)) {
            if (string(existing, "division").equals(division)) {
                put(existing, "capacity", capacity);
                put(existing, "skill", requiredSkill);
                save();
                return;
            }
        }
        array("requirements").put(requirementRow(eventId, division, capacity, requiredSkill));
        save();
    }

    List<Assignment> roster(int eventId) {
        coordinator();
        requireEvent(eventId);
        return rosterInternal(eventId);
    }

    int rosterSize(int eventId) {
        event(eventId);
        return rosterInternal(eventId).size();
    }

    private List<Assignment> rosterInternal(int eventId) {
        List<Assignment> result = new ArrayList<>();
        for (JSONObject item : related("assignments", eventId)) {
            result.add(new Assignment(string(item, "crew"), string(item, "division")));
        }
        return result;
    }

    private JSONObject assignment(int eventId, String crewId) {
        for (JSONObject item : related("assignments", eventId)) {
            if (string(item, "crew").equals(crewId)) return item;
        }
        return null;
    }

    List<Event> memberEvents(String crewId) {
        coordinator();
        return commitments(crewId, 0);
    }

    private List<Event> commitments(String crewId, int excluding) {
        List<Event> result = new ArrayList<>();
        for (Event other : allEvents()) {
            if (other.id() != excluding && other.status() != EventStatus.COMPLETED
                    && assignment(other.id(), crewId) != null) result.add(other);
        }
        return result;
    }

    int filled(int eventId, String division) {
        coordinator();
        int count = 0;
        for (Assignment item : rosterInternal(eventId)) if (item.division().equals(division)) count++;
        return count;
    }

    Decision eligibility(int eventId, String division, String crewId, String replacing) {
        coordinator();
        Event event = requireEvent(eventId);
        Requirement requirement = requirement(eventId, division);
        Member member = member(crewId);
        if (member == null) throw invalid("Unknown crew member.");
        JSONObject slot = replacing == null ? null : assignment(eventId, replacing);
        int filled = filled(eventId, division);
        if (slot != null && division.equals(string(slot, "division"))) filled--;
        return EligibilityRules.evaluate(event, requirement, member, assignment(eventId, crewId) != null,
                commitments(crewId, eventId), filled);
    }

    void assignCrew(int eventId, String division, List<String> crewIds, String replacing) {
        manage();
        requireMutableEvent(eventId);
        Requirement requirement = requirement(eventId, division);
        JSONObject old = replacing == null ? null : assignment(eventId, replacing);
        if (replacing != null && (old == null || !division.equals(string(old, "division"))
                || crewIds.size() != 1)) throw invalid("Select one replacement for this assigned crew member.");
        int remaining = requirement.capacity() - filled(eventId, division) + (old == null ? 0 : 1);
        if (crewIds.isEmpty()) throw invalid("Select at least one eligible crew member.");
        if (crewIds.size() > remaining) throw invalid("That selection exceeds remaining crew capacity.");
        List<String> checked = new ArrayList<>();
        for (String crewId : crewIds) {
            if (checked.contains(crewId)) throw invalid("A crew member can only be assigned once.");
            Decision result = eligibility(eventId, division, crewId, replacing);
            if (!result.selectable()) throw invalid(result.status().label + ": " + result.reason());
            checked.add(crewId);
        }
        if (old != null) detach(eventId, old);
        for (String crewId : checked) array("assignments").put(assignmentRow(eventId, crewId, division));
        save();
    }

    int affectedTasks(int eventId, String crewId) {
        coordinator();
        int count = 0;
        for (Task task : taskList(eventId)) {
            if (task.crewId().equals(crewId) && task.status() != TaskStatus.COMPLETED) count++;
        }
        return count;
    }

    void removeCrew(int eventId, String crewId) {
        manage();
        requireMutableEvent(eventId);
        JSONObject old = assignment(eventId, crewId);
        if (old == null) throw invalid("This crew member is no longer assigned.");
        detach(eventId, old);
        save();
    }

    private void detach(int eventId, JSONObject old) {
        String crewId = string(old, "crew");
        JSONArray assignments = array("assignments");
        for (int i = 0; i < assignments.length(); i++) {
            if (assignments.optJSONObject(i) == old) {
                assignments.remove(i);
                break;
            }
        }
        for (JSONObject item : related("tasks", eventId)) {
            if (string(item, "crew").equals(crewId)
                    && TaskStatus.valueOf(string(item, "status")) != TaskStatus.COMPLETED) {
                put(item, "crew", "");
                put(item, "status", TaskStatus.PENDING.name());
            }
        }
    }

    List<Task> taskList(int eventId) {
        event(eventId);
        List<Task> result = new ArrayList<>();
        for (JSONObject item : related("tasks", eventId)) {
            Task task = readTask(item);
            if (role() == Role.COORDINATOR || crewId().equals(task.crewId())) result.add(task);
        }
        return result;
    }

    Task task(int eventId, int id) {
        for (Task task : taskList(eventId)) if (task.id() == id) return task;
        throw invalid("This task is not available to your account.");
    }

    private static Task readTask(JSONObject item) {
        return new Task(item.optInt("id"), item.optInt("event"), string(item, "title"),
                string(item, "description"), string(item, "crew"), string(item, "division"),
                string(item, "deadline"), string(item, "location"), Priority.valueOf(string(item, "priority")),
                TaskStatus.valueOf(string(item, "status")));
    }

    void saveTask(int eventId, int id, String title, String description, String crewId,
                  String division, String deadline, String location, Priority priority, TaskStatus status) {
        manage();
        requireMutableEvent(eventId);
        if (title.trim().isEmpty()) throw invalid("Enter a task title.");
        validateTime(deadline.trim());
        if (!DIVISIONS.contains(division)) throw invalid("Choose a task division.");
        if (id != 0) task(eventId, id);
        if (!crewId.isEmpty()) {
            JSONObject assignment = assignment(eventId, crewId);
            if (assignment == null || !division.equals(string(assignment, "division"))) {
                throw invalid("Choose a participant on this event’s roster in the task division.");
            }
        } else if (status != TaskStatus.PENDING) {
            throw invalid("Assign a crew member before updating the task status.");
        }
        int savedId = id == 0 ? nextId() : id;
        upsert("tasks", savedId, taskRow(savedId, eventId, title.trim(), description.trim(), crewId,
                division, deadline.trim(), location.trim(), priority, status));
        save();
    }

    void updateCrewTask(int eventId, int id, TaskStatus status) {
        requireCrewEvent(eventId);
        writable();
        requireMutableEvent(eventId);
        task(eventId, id);
        put(item("tasks", id), "status", status.name());
        save();
    }

    List<Rundown> rundown(int eventId) {
        event(eventId);
        return rundownInternal(eventId);
    }

    private List<Rundown> rundownInternal(int eventId) {
        List<Rundown> entries = new ArrayList<>();
        for (JSONObject item : related("rundown", eventId)) {
            entries.add(new Rundown(item.optInt("id"), eventId, string(item, "title"), string(item, "time"),
                    string(item, "location"), string(item, "previous"), string(item, "reason"),
                    item.optInt("alert")));
        }
        entries.sort(Comparator.comparing(Rundown::time));
        return entries;
    }

    Rundown rundownEntry(int eventId, int id) {
        for (Rundown entry : rundown(eventId)) if (entry.id() == id) return entry;
        throw invalid("This rundown entry is not available.");
    }

    void saveRundown(int eventId, int id, String title, String time, String location,
                     String reason, boolean publishUpdate) {
        manage();
        Event event = requireMutableEvent(eventId);
        title = title.trim();
        time = time.trim();
        location = location.trim();
        reason = reason.trim();
        if (title.isEmpty() || location.isEmpty()) throw invalid("Enter a rundown title and location.");
        validateTime(time);
        if (time.compareTo(event.start()) < 0 || time.compareTo(event.end()) > 0) {
            throw invalid("Choose a time within the event’s start and end time.");
        }
        Rundown old = id == 0 ? null : rundownEntry(eventId, id);
        boolean changed = old != null && (!time.equals(old.time()) || !location.equals(old.location()));
        if (changed && reason.isEmpty()) throw invalid("Explain why the time or location changed.");
        String previous = changed ? old.time() : old == null ? "" : old.previousTime();
        String explanation = changed ? reason : old == null ? "" : old.reason();
        int alertId = changed || old == null ? 0 : old.alertId();
        if (publishUpdate) {
            if (previous.isEmpty()) throw invalid("Change the time or location before publishing a schedule update.");
            if (!changed && alertId != 0) throw invalid("This schedule change has already been published.");
            validateAlertTarget(event);
        }
        int savedId = id == 0 ? nextId() : id;
        if (publishUpdate) {
            alertId = addAlert(eventId, "Schedule", title, explanation, "Updated to " + time,
                    Priority.High, savedId, previous, time, location, explanation, recipients(eventId, ""));
        }
        upsert("rundown", savedId, rundownRow(savedId, eventId, title, time, location,
                previous, explanation, alertId));
        save();
    }

    List<Alert> alertList(int eventId) {
        event(eventId);
        List<Alert> result = new ArrayList<>();
        for (JSONObject item : related("alerts", eventId)) {
            if (role() == Role.COORDINATOR || item.optJSONObject("recipients").has(crewId())) {
                result.add(readAlert(item));
            }
        }
        return result;
    }

    Alert alert(int eventId, int id) {
        for (Alert alert : alertList(eventId)) if (alert.id() == id) return alert;
        throw invalid("This alert is not available to your account.");
    }

    private static Alert readAlert(JSONObject item) {
        return new Alert(item.optInt("id"), item.optInt("event"), string(item, "category"),
                string(item, "title"), string(item, "message"), string(item, "preview"),
                Priority.valueOf(string(item, "priority")), item.optLong("created"),
                item.optInt("rundown"), string(item, "old"), string(item, "new"),
                string(item, "location"), string(item, "reason"));
    }

    void publishAlert(int eventId, String category, String title, String message, Priority priority,
                      String crewId) {
        manage();
        validateAlertTarget(requireMutableEvent(eventId));
        if (title.trim().isEmpty() || message.trim().isEmpty()) throw invalid("Enter a title and message.");
        JSONObject recipients = recipients(eventId, crewId);
        if (recipients.length() == 0) throw invalid("Choose a recipient on this event’s roster.");
        addAlert(eventId, category, title.trim(), message.trim(), message.trim(), priority,
                0, "", "", "", "", recipients);
        save();
    }

    private void validateAlertTarget(Event event) {
        if (!event.visibleToCrew()) throw invalid("Publish the event before posting an alert.");
        if (rosterInternal(event.id()).isEmpty()) throw invalid("Assign crew before publishing an alert.");
    }

    private JSONObject recipients(int eventId, String crewId) {
        JSONObject result = new JSONObject();
        for (Assignment assigned : rosterInternal(eventId)) {
            if (crewId.isEmpty() || crewId.equals(assigned.crewId())) put(result, assigned.crewId(), UNREAD);
        }
        return result;
    }

    private int addAlert(int eventId, String category, String title, String message, String preview,
                         Priority priority, int rundownId, String oldTime, String newTime,
                         String location, String reason, JSONObject recipients) {
        int id = nextId();
        array("alerts").put(alertRow(id, eventId, category, title, message, preview, priority,
                System.currentTimeMillis(), rundownId, oldTime, newTime, location, reason, recipients));
        return id;
    }

    int crewAlertStatus(int eventId, int id) {
        requireCrewEvent(eventId);
        alert(eventId, id);
        return recipientStatuses(id).optInt(crewId());
    }

    void updateCrewAlert(int eventId, int id, int status) {
        int previous = crewAlertStatus(eventId, id);
        if (status != READ && status != ACKNOWLEDGED) throw invalid("Invalid alert status.");
        if (status <= previous) return;
        writable();
        put(recipientStatuses(id), crewId(), status);
        save();
    }

    private JSONObject recipientStatuses(int id) { return item("alerts", id).optJSONObject("recipients"); }

    int alertRecipientCount(int eventId, int id) {
        coordinator();
        alert(eventId, id);
        return recipientStatuses(id).length();
    }

    int acknowledgedCount(int eventId, int id) {
        coordinator();
        alert(eventId, id);
        JSONObject recipients = recipientStatuses(id);
        int result = 0;
        for (Iterator<String> keys = recipients.keys(); keys.hasNext();) {
            if (recipients.optInt(keys.next()) == ACKNOWLEDGED) result++;
        }
        return result;
    }

    String crewAcknowledgmentProgress(int eventId, String crewId) {
        coordinator();
        int received = 0;
        int acknowledged = 0;
        for (Alert alert : alertList(eventId)) {
            JSONObject recipients = recipientStatuses(alert.id());
            if (!recipients.has(crewId)) continue;
            received++;
            if (recipients.optInt(crewId) == ACKNOWLEDGED) acknowledged++;
        }
        return acknowledged + " of " + received + " alerts acknowledged";
    }

    String receiptSummary(int eventId, int alertId) {
        coordinator();
        alert(eventId, alertId);
        JSONObject recipients = recipientStatuses(alertId);
        List<String> rows = new ArrayList<>();
        for (Member member : members()) {
            if (!recipients.has(member.id())) continue;
            int receipt = recipients.optInt(member.id());
            String status = receipt == ACKNOWLEDGED ? "Acknowledged" : receipt == READ ? "Read" : "Unread";
            rows.add(member.name() + " · " + status);
        }
        return android.text.TextUtils.join("\n", rows);
    }

    static void validateTime(String time) {
        if (!time.matches("([01][0-9]|2[0-3]):[0-5][0-9]")) throw invalid("Enter a time as HH:mm (24-hour clock).");
    }

    static void validateDate(String date) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        format.setLenient(false);
        if (!date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") || format.parse(date, new ParsePosition(0)) == null) {
            throw invalid("Enter a valid date as YYYY-MM-DD.");
        }
    }

    private static IllegalArgumentException invalid(String message) {
        return new IllegalArgumentException(message);
    }

    private JSONArray array(String key) { return data.optJSONArray(key); }

    private List<JSONObject> rows(String key) {
        JSONArray source = array(key);
        List<JSONObject> result = new ArrayList<>(source.length());
        for (int i = 0; i < source.length(); i++) result.add(source.optJSONObject(i));
        return result;
    }

    private List<JSONObject> related(String key, int eventId) {
        List<JSONObject> result = new ArrayList<>();
        for (JSONObject item : rows(key)) if (item.optInt("event") == eventId) result.add(item);
        return result;
    }

    private JSONObject item(String key, int id) {
        for (JSONObject item : rows(key)) if (item.optInt("id") == id) return item;
        return null;
    }

    private void upsert(String key, int id, JSONObject value) {
        JSONArray array = array(key);
        for (int index = 0; index < array.length(); index++) {
            if (array.optJSONObject(index).optInt("id") == id) {
                try { array.put(index, value); }
                catch (JSONException e) { throw new IllegalStateException(e); }
                return;
            }
        }
        array.put(value);
    }

    private int nextId() {
        int id = data.optInt("next");
        put(data, "next", id + 1);
        return id;
    }

    static String string(JSONObject item, String key) { return item.optString(key); }

    static void put(JSONObject item, String key, Object value) {
        try { item.put(key, value); }
        catch (JSONException e) { throw new IllegalArgumentException("Invalid stored value.", e); }
    }

    static JSONObject object(Object... fields) {
        JSONObject item = new JSONObject();
        for (int i = 0; i < fields.length; i += 2) put(item, (String) fields[i], fields[i + 1]);
        return item;
    }

    static JSONObject eventRow(int id, String name, String description, String date, String start,
                               String end, String venue, EventStatus status) {
        return object("id", id, "name", name, "description", description, "date", date,
                "start", start, "end", end, "venue", venue, "status", status.name());
    }

    static JSONObject requirementRow(int event, String division, int capacity, String skill) {
        return object("event", event, "division", division, "capacity", capacity, "skill", skill);
    }

    static JSONObject assignmentRow(int event, String crew, String division) {
        return object("event", event, "crew", crew, "division", division);
    }

    static JSONObject taskRow(int id, int event, String title, String description, String crew,
                              String division, String deadline, String location, Priority priority, TaskStatus status) {
        return object("id", id, "event", event, "title", title, "description", description, "crew", crew,
                "division", division, "deadline", deadline, "location", location, "priority", priority.name(),
                "status", status.name());
    }

    static JSONObject rundownRow(int id, int event, String title, String time, String location,
                                 String previous, String reason, int alert) {
        return object("id", id, "event", event, "title", title, "time", time, "location", location,
                "previous", previous, "reason", reason, "alert", alert);
    }

    static JSONObject alertRow(int id, int event, String category, String title, String message,
                               String preview, Priority priority, long created, int rundown,
                               String oldTime, String newTime, String location, String reason, JSONObject recipients) {
        return object("id", id, "event", event, "category", category, "title", title, "message", message,
                "preview", preview, "priority", priority.name(), "created", created, "rundown", rundown,
                "old", oldTime, "new", newTime, "location", location, "reason", reason, "recipients", recipients);
    }
}
