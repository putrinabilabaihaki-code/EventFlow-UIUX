package com.eventflow.app;

import android.app.AlertDialog;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.Date;
import java.text.SimpleDateFormat;

import static com.eventflow.app.MainActivity.Screen;
import static com.eventflow.app.PlanData.*;

final class CoordinatorUi {
    private final MainActivity app;
    private final EventStore store;

    CoordinatorUi(MainActivity app, EventStore store) {
        this.app = app;
        this.store = store;
    }

    void draw(Screen screen, int eventId) {
        switch (screen) {
            case COORDINATOR: dashboard(); break;
            case COORDINATOR_MORE: more(); break;
            case MANAGE_EVENTS: eventPicker(Screen.EVENT, true); break;
            case PICK_CREW: eventPicker(Screen.ROSTER, false); break;
            case PICK_TASKS: eventPicker(Screen.PLAN_TASKS, false); break;
            case PICK_RUNDOWN: eventPicker(Screen.PLAN_RUNDOWN, false); break;
            case PICK_ALERTS: eventPicker(Screen.PLAN_ALERTS, false); break;
            case PICK_MONITOR: eventPicker(Screen.MONITOR, false); break;
            case EVENT: eventDetails(store.event(eventId)); break;
            case ROSTER: roster(store.event(eventId)); break;
            case PLAN_TASKS: tasks(store.event(eventId)); break;
            case PLAN_RUNDOWN: rundown(store.event(eventId)); break;
            case PLAN_ALERTS: alerts(store.event(eventId)); break;
            case MONITOR: monitor(store.event(eventId)); break;
            default: throw new IllegalArgumentException("This coordinator screen is unavailable.");
        }
    }

    private void dashboard() {
        List<Event> events = store.events();
        int upcoming = 0, active = 0, filled = 0, required = 0, pending = 0, completed = 0, awaiting = 0;
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(new Date());
        Event next = null;
        Event live = null;
        Event openCrewEvent = null;
        Event pendingAlertEvent = null;
        Event pendingTaskEvent = null;
        for (Event event : events) {
            int id = event.id();
            if (event.status() == EventStatus.IN_PROGRESS) { active++; if (live == null) live = event; }
            String starts = event.date() + " " + event.start();
            if ((event.status() == EventStatus.DRAFT || event.status() == EventStatus.PUBLISHED)
                    && starts.compareTo(now) >= 0) {
                upcoming++;
                if (next == null || starts.compareTo(next.date() + " " + next.start()) < 0) next = event;
            }
            int size = store.rosterSize(id);
            filled += size;
            int capacity = capacity(id);
            required += capacity;
            if (event.status() != EventStatus.COMPLETED && size < capacity && openCrewEvent == null) openCrewEvent = event;
            for (Task task : store.taskList(id)) {
                if (task.status() == TaskStatus.COMPLETED) completed++;
                else {
                    pending++;
                    if (pendingTaskEvent == null && event.status() != EventStatus.COMPLETED) pendingTaskEvent = event;
                }
            }
            for (Alert alert : store.alertList(id)) {
                int remaining = store.alertRecipientCount(id, alert.id()) - store.acknowledgedCount(id, alert.id());
                awaiting += remaining;
                if (remaining > 0 && pendingAlertEvent == null) pendingAlertEvent = event;
            }
        }
        app.workspace("Your command center.", "Hello, " + store.account().name());
        Event featured = live == null ? next : live;
        if (featured == null) {
            LinearLayout empty = app.hero("Events", "No upcoming events", "Open Events to plan your next event.");
            app.add(empty, app.button("Manage Events", () -> app.selectTab(Screen.MANAGE_EVENTS)));
        } else {
            int id = featured.id();
            int assigned = store.rosterSize(id);
            int capacity = capacity(id);
            LinearLayout hero = app.hero(live == null ? "Upcoming event" : "Active event", featured.name(),
                    featured.date() + " · " + featured.start() + "–" + featured.end()
                            + "\n" + featured.venue() + " · " + featured.status().label);
            app.ring(hero, assigned, capacity, assigned + " of " + capacity + " crew confirmed",
                    remainingPositions(assigned, capacity));
            for (Requirement requirement : store.requirements(id)) {
                if (store.filled(id, requirement.division()) < requirement.capacity()) {
                    app.label(hero, requirement.division() + " needs crew", 13, app.amber, false);
                    app.gap(hero, 8);
                    break;
                }
            }
            app.add(hero, app.button("Manage event  →", () -> app.open(Screen.EVENT, id)));
        }
        app.section("Operations pulse");
        metrics("" + events.size(), upcoming + " upcoming · " + active + " active", app.turquoise,
                "" + Math.max(0, required - filled), "Open positions · " + filled + "/" + required + " filled", app.amber);
        int total = pending + completed;
        metrics((total == 0 ? 0 : Math.round(100f * completed / total)) + "%",
                "Task completion · " + completed + "/" + total, app.periwinkle,
                "" + awaiting, "Pending responses", app.red);

        app.section("Needs attention");
        if (openCrewEvent == null && pendingAlertEvent == null && pendingTaskEvent == null) {
            empty("No outstanding issues.");
        }
        attention(openCrewEvent, "Complete crew allocation", Screen.ROSTER, app.amber);
        attention(pendingAlertEvent, "Review alert responses", Screen.PLAN_ALERTS, app.red);
        attention(pendingTaskEvent, "Review outstanding tasks", Screen.PLAN_TASKS, app.periwinkle);

        app.section("Upcoming rundown");
        if (featured == null) empty("No featured event.");
        else {
            int id = featured.id();
            List<Rundown> entries = store.rundown(id);
            int shown = 0;
            for (Rundown entry : entries) {
                if ((featured.date() + " " + entry.time()).compareTo(now) < 0) continue;
                row(app.body, R.drawable.ic_clock, entry.time() + "  " + entry.title(), entry.location(),
                        () -> app.open(Screen.PLAN_RUNDOWN, id));
                if (++shown == 4) break;
            }
            if (shown == 0) empty("No upcoming activities for this event.");
            app.textAction(app.body, "View all rundown entries", () -> app.open(Screen.PLAN_RUNDOWN, id));
        }
        app.section("Crew allocation");
        if (featured == null || store.requirements(featured.id()).isEmpty()) empty("No crew requirements to show.");
        else for (Requirement requirement : store.requirements(featured.id())) {
            int assigned = store.filled(featured.id(), requirement.division());
            int color = assigned < requirement.capacity() ? app.amber : app.turquoise;
            LinearLayout tile = app.surface(app.body);
            app.label(tile, requirement.division() + "  " + assigned + "/" + requirement.capacity(), 16, color, true);
            app.label(tile, remainingPositions(assigned, requirement.capacity()), 13, app.muted, false);
            app.progress(tile, assigned, requirement.capacity(), color);
        }
    }

    private int capacity(int eventId) {
        int count = 0;
        for (Requirement requirement : store.requirements(eventId)) count += requirement.capacity();
        return count;
    }

    private static String remainingPositions(int filled, int required) {
        int remaining = Math.max(0, required - filled);
        if (required == 0) return "No positions defined";
        if (remaining == 0) return "All positions filled";
        return remaining == 1 ? "1 position remaining" : remaining + " positions remaining";
    }

    private void attention(Event event, String title, Screen target, int color) {
        if (event != null) app.card(app.body, R.drawable.ic_next, title, event.name(), color, app.pale,
                false, () -> app.open(target, event.id()));
    }

    private void metrics(String first, String firstLabel, int firstColor,
                         String second, String secondLabel, int secondColor) {
        LinearLayout row = app.row();
        app.metric(row, first, firstLabel, firstColor);
        app.metric(row, second, secondLabel, secondColor);
        app.add(app.body, row);
        app.gap(app.body, 8);
    }

    private void more() {
        app.workspace("More", "Coordinator tools");
        row(app.body, R.drawable.ic_tasks, "Task Assignments", "Manage event tasks",
                () -> app.open(Screen.PICK_TASKS));
        row(app.body, R.drawable.ic_clock, "Rundown Management", "Manage event activities",
                () -> app.open(Screen.PICK_RUNDOWN));
        row(app.body, R.drawable.ic_crew, "Crew Monitoring", "Review task and alert progress",
                () -> app.open(Screen.PICK_MONITOR));
        row(app.body, R.drawable.ic_info, "Profile", store.account().name(), () -> app.open(Screen.PROFILE));
        app.textAction(app.body, "Log out", app::confirmLogout);
        app.textAction(app.body, "Reset Demo Data", () -> app.confirm("Reset demo data?",
                "This will discard local events, rosters, tasks, and alert progress. Accounts will be retained.",
                "Reset", () -> {
                    store.reset();
                    app.render();
                    app.feedback("Demo data restored");
                }));
    }

    private void eventPicker(Screen target, boolean create) {
        if (create) action("Create event", () -> eventForm(null));
        app.gap(app.body, 12);
        List<Event> events = store.events();
        for (Event event : events) {
            String description = event.date() + " · " + event.status().label + "\n" + event.venue();
            if (create) description += "\n" + store.rosterSize(event.id()) + "/" + capacity(event.id()) + " crew";
            row(app.body, R.drawable.ic_calendar, event.name(), description, () -> app.open(target, event.id()));
        }
        if (events.isEmpty()) empty("No events yet. Create your first event in Manage Events.");
    }

    private void eventHeading(Event event) {
        app.label(app.body, event.name(), 24, app.ink, true);
        app.label(app.body, event.date() + " · " + event.start() + "–" + event.end()
                + " · " + event.status().label, 14, app.muted, false);
        app.gap(app.body, 14);
    }

    private void eventDetails(Event event) {
        eventHeading(event);
        app.info(app.body, R.drawable.ic_location, "Venue", event.venue());
        app.info(app.body, R.drawable.ic_info, "Description", event.description());
        int id = event.id();
        if (event.status() != EventStatus.COMPLETED) {
            app.textAction(app.body, "Edit event", () -> eventForm(event));
            String action = event.status() == EventStatus.DRAFT ? "Publish event"
                    : event.status() == EventStatus.PUBLISHED ? "Start event" : "Complete event";
            String message = event.status() == EventStatus.DRAFT
                    ? "Assigned crew will be able to see this event. Check the roster and any unfilled positions."
                    : event.status() == EventStatus.PUBLISHED
                    ? "Mark this event as in progress." : "Completed events and tasks become read-only.";
            app.textAction(app.body, action, () -> app.confirm(action + "?", message, action,
                    () -> saved(() -> store.advanceEvent(id), "Event status updated")));
        }
        app.gap(app.body, 14);
        row(app.body, R.drawable.ic_crew, "Crew requirements and roster", store.rosterSize(id) + " assigned",
                () -> app.open(Screen.ROSTER, id));
        row(app.body, R.drawable.ic_tasks, "Task assignments", "Assign work to the event roster",
                () -> app.open(Screen.PLAN_TASKS, id));
        row(app.body, R.drawable.ic_clock, "Rundown management", "Edit the schedule and publish updates",
                () -> app.open(Screen.PLAN_RUNDOWN, id));
        row(app.body, R.drawable.ic_bell, "Alert management", "Publish alerts and view acknowledgments",
                () -> app.open(Screen.PLAN_ALERTS, id));
        row(app.body, R.drawable.ic_info, "Crew monitoring", "Review participation and progress",
                () -> app.open(Screen.MONITOR, id));
    }

    private void eventForm(Event event) {
        Form form = new Form(event == null ? "Create event" : "Edit event");
        EditText name = form.field("Event name", event == null ? "" : event.name());
        EditText description = form.multiline("Description", event == null ? "" : event.description());
        EditText date = form.field("Date (YYYY-MM-DD)", event == null ? DEMO_DATE : event.date());
        EditText start = form.field("Start time (HH:mm)", event == null ? "16:00" : event.start());
        EditText end = form.field("End time (HH:mm)", event == null ? "23:00" : event.end());
        EditText venue = form.field("Venue", event == null ? "" : event.venue());
        form.show("Save event", () -> {
            int eventId = store.saveEvent(event == null ? 0 : event.id(), value(name), value(description),
                    value(date), value(start), value(end), value(venue));
            if (event == null) app.open(Screen.EVENT, eventId);
            else app.render();
            app.feedback("Event saved");
        });
    }

    private void roster(Event event) {
        eventHeading(event);
        boolean editable = event.status() != EventStatus.COMPLETED;
        List<Requirement> requirements = store.requirements(event.id());
        int needed = capacity(event.id());
        int assigned = store.rosterSize(event.id());
        LinearLayout staffing = app.hero("Event staffing", "Staffing overview", event.date());
        app.ring(staffing, assigned, needed, assigned + " of " + needed + " positions",
                remainingPositions(assigned, needed));
        if (editable && !requirements.isEmpty()) {
            Requirement firstOpen = requirements.get(0);
            for (Requirement requirement : requirements) {
                if (store.filled(event.id(), requirement.division()) < requirement.capacity()) {
                    firstOpen = requirement;
                    break;
                }
            }
            Requirement target = firstOpen;
            app.add(staffing, app.button("Evaluate crew  →", () -> selection(event, target, null)));
        }
        app.section("Crew requirements");
        if (editable && requirements.size() < DIVISIONS.size()) {
            action("Add crew requirement", () -> requirementForm(event, null));
        }
        if (requirements.isEmpty()) empty("Add a division, capacity, and required skill to evaluate candidates.");
        for (Requirement requirement : requirements) {
            LinearLayout divisionCard = app.surface(app.body);
            int crewCount = store.filled(event.id(), requirement.division());
            int color = crewCount < requirement.capacity() ? app.amber : app.turquoise;
            app.label(divisionCard, requirement.division(), 17, color, true);
            app.label(divisionCard, requirementSummary(event, requirement), 14, app.muted, false);
            app.progress(divisionCard, crewCount, requirement.capacity(), color);
            if (editable) {
                app.textAction(divisionCard, "Evaluate " + requirement.division() + " crew",
                        () -> selection(event, requirement, null));
                app.textAction(divisionCard, "Edit " + requirement.division() + " requirement",
                        () -> requirementForm(event, requirement));
            }
        }
        app.section("Confirmed roster");
        List<Assignment> roster = store.roster(event.id());
        if (roster.isEmpty()) empty("No crew assigned yet.");
        for (Assignment assignment : roster) {
            Member member = store.member(assignment.crewId());
            row(app.body, R.drawable.ic_crew, member.name(), member.id() + " · " + assignment.division(),
                    () -> rosterMember(event, member, requirements));
        }
    }

    private String requirementSummary(Event event, Requirement requirement) {
        return store.filled(event.id(), requirement.division()) + " of " + requirement.capacity()
                + " assigned · " + (requirement.skill().isEmpty() ? "Any skill" : requirement.skill());
    }

    private void requirementForm(Event event, Requirement existing) {
        Form form = new Form(existing == null ? "Add crew requirement" : "Edit crew requirement");
        List<String> available = new ArrayList<>(DIVISIONS);
        if (existing == null) {
            for (Requirement requirement : store.requirements(event.id())) available.remove(requirement.division());
        }
        Spinner division = form.choice("Division", available, existing == null ? null : existing.division());
        division.setEnabled(existing == null);
        EditText capacity = form.field("Required capacity", existing == null ? "" : "" + existing.capacity());
        capacity.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText skill = form.field("Required skill (optional)", existing == null ? "" : existing.skill());
        form.show("Save requirement", () -> {
            int count;
            try { count = Integer.parseInt(value(capacity)); }
            catch (NumberFormatException e) {
                throw new IllegalArgumentException("Enter a positive whole number for capacity.");
            }
            saved(() -> store.saveRequirement(event.id(), selected(division), count, value(skill)),
                    "Crew requirement saved");
        });
    }

    private void rosterMember(Event event, Member member, List<Requirement> requirements) {
        AlertDialog.Builder dialog = new AlertDialog.Builder(app)
                .setTitle(member.name()).setMessage(memberSummary(member))
                .setNeutralButton("Close", null);
        if (event.status() != EventStatus.COMPLETED) {
            int impacted = store.affectedTasks(event.id(), member.id());
            dialog.setNegativeButton("Remove", (window, which) -> app.confirm("Remove " + member.name() + "?",
                    taskImpact(impacted), "Remove", () -> saved(() -> store.removeCrew(event.id(), member.id()),
                            "Crew member removed")));
            for (Requirement requirement : requirements) {
                if (requirement.division().equals(member.division())) {
                    dialog.setPositiveButton("Replace", (window, which) -> selection(event, requirement, member.id()));
                }
            }
        }
        dialog.show();
    }

    private String memberSummary(Member member) {
        List<String> commitments = new ArrayList<>();
        for (Event event : store.memberEvents(member.id())) commitments.add(event.name() + " · " + event.date());
        return member.id() + " · " + member.division() + " · " + (member.active() ? "Active" : "Inactive")
                + "\nSkills: " + android.text.TextUtils.join(", ", member.skills())
                + "\nAvailability: " + member.availability().summary()
                + "\nCommitments: " + (commitments.isEmpty() ? "None" : android.text.TextUtils.join(", ", commitments))
                + "\n" + member.email() + "\n" + member.phone();
    }

    private String taskImpact(int count) {
        return count == 0 ? "There are no open tasks to unassign."
                : count + " open task(s) will return to Pending and need reassignment.";
    }

    private void selection(Event event, Requirement requirement, String replacing) {
        app.body.removeAllViews();
        app.onCoordinatorSubscreen(() -> app.render());
        ((View) app.body.getParent()).scrollTo(0, 0);
        app.workspace("Evaluate crew", event.name() + " · " + requirement.division());
        app.label(app.body, requirementSummary(event, requirement), 14, app.muted, false);
        if (replacing != null) {
            app.label(app.body, "Replacing " + store.member(replacing).name(), 15, app.red, true);
        }
        app.textAction(app.body, "Return to roster", app::render);
        EditText search = field(app.body, "Search by name or crew ID", "");
        LinearLayout filters = app.column();
        filters.setVisibility(View.GONE);
        Button toggleFilters = app.button(app.getString(R.string.show_crew_filters), () -> {});
        toggleFilters.setOnClickListener(view -> {
            boolean showing = filters.getVisibility() == View.VISIBLE;
            filters.setVisibility(showing ? View.GONE : View.VISIBLE);
            toggleFilters.setText(showing ? R.string.show_crew_filters : R.string.hide_crew_filters);
        });
        app.add(app.body, toggleFilters);
        app.add(app.body, filters);
        List<String> divisions = withFirst("All divisions", DIVISIONS);
        Spinner division = choice(filters, "Filter by division", divisions, "All divisions");
        List<String> skills = new ArrayList<>();
        for (Member member : store.members()) for (String skill : member.skills()) if (!skills.contains(skill)) skills.add(skill);
        Collections.sort(skills);
        Spinner skill = choice(filters, "Filter by skill", withFirst("All skills", skills), "All skills");
        Spinner availability = choice(filters, "Filter by availability",
                Arrays.asList("Any availability", "Available", "Unavailable"), null);
        List<String> statuses = new ArrayList<>();
        for (Eligibility outcome : Eligibility.values()) statuses.add(outcome.label);
        Spinner eligibility = choice(filters, "Filter by eligibility", withFirst("All statuses", statuses), null);
        int capacity = replacing == null
                ? requirement.capacity() - store.filled(event.id(), requirement.division()) : 1;
        Set<String> picked = new LinkedHashSet<>();
        TextView selectionCount = app.text("", 14, app.muted, true);
        app.gap(app.body, 8);
        app.add(app.body, selectionCount);
        app.add(app.body, app.button("Confirm crew roster", () -> {
            if (picked.isEmpty()) {
                app.feedback("Select at least one eligible crew member.");
                return;
            }
            String message = android.text.TextUtils.join(", ", memberNames(picked));
            if (replacing != null) message += "\n" + taskImpact(store.affectedTasks(event.id(), replacing));
            app.confirm(replacing == null ? "Confirm crew roster?" : "Replace crew member?",
                    message, "Confirm", () -> saved(
                            () -> store.assignCrew(event.id(), requirement.division(), new ArrayList<>(picked), replacing),
                            "Crew roster updated"));
        }));
        app.section("Candidate eligibility");
        LinearLayout results = app.column();
        app.add(app.body, results);

        Runnable refresh = () -> {
            results.removeAllViews();
            selectionCount.setText(app.getString(R.string.crew_selection_count, picked.size(), Math.max(0, capacity)));
            String query = value(search).toLowerCase(Locale.ROOT);
            for (Member member : store.members()) {
                Decision decision = store.eligibility(event.id(), requirement.division(), member.id(), replacing);
                if (!member.name().toLowerCase(Locale.ROOT).contains(query)
                        && !member.id().toLowerCase(Locale.ROOT).contains(query)) continue;
                if (division.getSelectedItemPosition() != 0 && !member.division().equals(selected(division))) continue;
                if (skill.getSelectedItemPosition() != 0 && !member.hasSkill(selected(skill))) continue;
                int availabilityIndex = availability.getSelectedItemPosition();
                if (availabilityIndex != 0 && member.availability().covers(event) != (availabilityIndex == 1)) continue;
                if (eligibility.getSelectedItemPosition() != 0
                        && !decision.status().label.equals(selected(eligibility))) continue;

                boolean checked = picked.contains(member.id());
                String status = checked ? "Selected" : decision.status().label;
                if (decision.selectable() && !checked) status += " · Recommended";
                String subtitle = member.id() + " · " + member.division() + "\n" + status
                        + "\n" + decision.reason() + "\n" + member.availability().summary()
                        + (member.skills().isEmpty() ? "" : " · " + android.text.TextUtils.join(", ", member.skills()));
                int color = decision.selectable() || decision.status() == Eligibility.ASSIGNED ? app.turquoise
                        : decision.status() == Eligibility.CONFLICT ? app.red : app.amber;
                app.card(results, R.drawable.ic_crew, member.name(), subtitle,
                        color, color == app.red ? app.rose : app.pale, false,
                        () -> candidate(event, requirement, replacing, capacity, picked, member, decision,
                                () -> refreshSelection(results)));
            }
            if (results.getChildCount() == 0) {
                app.label(results, "No crew match these filters.", 15, app.muted, false);
            }
        };
        results.setTag(refresh);
        listen(search, refresh);
        watch(division, refresh);
        watch(skill, refresh);
        watch(availability, refresh);
        watch(eligibility, refresh);
        refresh.run();
    }

    private void refreshSelection(LinearLayout results) {
        ((Runnable) results.getTag()).run();
    }

    private void candidate(Event event, Requirement requirement, String replacing, int capacity,
                           Set<String> picked, Member member, Decision decision, Runnable refresh) {
        AlertDialog.Builder dialog = new AlertDialog.Builder(app).setTitle(member.name())
                .setMessage(decision.status().label + "\n" + decision.reason() + "\n\n" + memberSummary(member))
                .setNegativeButton("Close", null);
        if (decision.selectable()) {
            boolean checked = picked.contains(member.id());
            dialog.setPositiveButton(checked ? "Deselect" : "Select", (window, which) -> {
                if (checked) {
                    picked.remove(member.id());
                } else if (picked.size() >= capacity) {
                    app.feedback("No remaining positions. Deselect someone first.");
                } else {
                    Decision latest = store.eligibility(event.id(), requirement.division(), member.id(), replacing);
                    if (latest.selectable()) picked.add(member.id());
                    else app.feedback(latest.reason());
                }
                refresh.run();
            });
        }
        dialog.show();
    }

    private List<String> memberNames(Iterable<String> ids) {
        List<String> names = new ArrayList<>();
        for (String id : ids) names.add(store.member(id).name());
        return names;
    }

    private void tasks(Event event) {
        eventHeading(event);
        if (event.status() != EventStatus.COMPLETED) action("Create task", () -> taskForm(event, null));
        List<Task> tasks = store.taskList(event.id());
        if (tasks.isEmpty()) empty("No tasks yet. Create a task for this event.");
        for (Task task : tasks) {
            Member assigned = store.member(task.crewId());
            row(app.body, R.drawable.ic_tasks, task.title(), task.status().label + " · " + task.priority()
                            + " · " + task.deadline() + "\n" + (assigned == null ? "Unassigned" : assigned.name()),
                    event.status() == EventStatus.COMPLETED ? null : () -> taskForm(event, task));
        }
    }

    private void taskForm(Event event, Task task) {
        Form form = new Form(task == null ? "Create task" : "Edit task");
        EditText title = form.field("Task title", task == null ? "" : task.title());
        EditText description = form.multiline("Instructions", task == null ? "" : task.description());
        Spinner division = form.choice("Division", DIVISIONS, task == null ? null : task.division());
        List<Assignment> roster = store.roster(event.id());
        List<String> assigneeIds = new ArrayList<>();
        Spinner assignee = form.choice("Assigned crew", Collections.singletonList("Unassigned"), null);
        Runnable updateAssignees = () -> {
            String previous = assignee.getSelectedItemPosition() >= 0
                    && assignee.getSelectedItemPosition() < assigneeIds.size()
                    ? assigneeIds.get(assignee.getSelectedItemPosition()) : task == null ? "" : task.crewId();
            assigneeIds.clear();
            assigneeIds.add("");
            List<String> names = new ArrayList<>();
            names.add("Unassigned");
            for (Assignment assignment : roster) {
                if (assignment.division().equals(selected(division))) {
                    assigneeIds.add(assignment.crewId());
                    Member member = store.member(assignment.crewId());
                    names.add(member.name() + " · " + member.id());
                }
            }
            bind(assignee, names, Math.max(0, assigneeIds.indexOf(previous)));
        };
        watch(division, updateAssignees);
        updateAssignees.run();
        EditText deadline = form.field("Deadline (HH:mm)", task == null ? event.start() : task.deadline());
        EditText location = form.field("Location", task == null ? event.venue() : task.location());
        Spinner priority = form.choice("Priority", Arrays.asList("Normal", "High", "Urgent"),
                task == null ? null : task.priority().name());
        Spinner status = form.choice("Status", Arrays.asList("Pending", "In Progress", "Completed"),
                task == null ? null : task.status().label);
        form.show("Save task", () -> saved(() -> store.saveTask(event.id(), task == null ? 0 : task.id(),
                value(title), value(description), assigneeIds.get(assignee.getSelectedItemPosition()),
                selected(division), value(deadline), value(location), Priority.valueOf(selected(priority)),
                TaskStatus.values()[status.getSelectedItemPosition()]), "Task saved"));
    }

    private void rundown(Event event) {
        eventHeading(event);
        if (event.status() != EventStatus.COMPLETED) action("Add rundown entry", () -> rundownForm(event, null));
        List<Rundown> entries = store.rundown(event.id());
        if (entries.isEmpty()) empty("No rundown entries for this event.");
        for (Rundown entry : entries) {
            row(app.body, R.drawable.ic_clock, entry.time() + "  " + entry.title(),
                    entry.location() + (entry.changed() ? "\nPrevious time: " + entry.previousTime()
                            + " · " + entry.reason() : ""),
                    event.status() == EventStatus.COMPLETED ? null : () -> rundownForm(event, entry));
        }
    }

    private void rundownForm(Event event, Rundown entry) {
        Form form = new Form(entry == null ? "Add rundown entry" : "Edit rundown entry");
        EditText title = form.field("Entry title", entry == null ? "" : entry.title());
        EditText time = form.field("Time (HH:mm)", entry == null ? event.start() : entry.time());
        EditText location = form.field("Location", entry == null ? event.venue() : entry.location());
        EditText reason = form.multiline("Reason for a time or location change", "");
        CheckBox publish = new CheckBox(app);
        publish.setText(R.string.publish_rundown_alert);
        publish.setMinHeight(app.dp(48));
        if (entry != null && event.visibleToCrew()) app.add(form.content, publish);
        form.show("Save rundown", () -> saved(() -> store.saveRundown(event.id(), entry == null ? 0 : entry.id(),
                value(title), value(time), value(location), value(reason), publish.isChecked()),
                publish.isChecked() ? "Schedule change published" : "Rundown saved"));
    }

    private void alerts(Event event) {
        eventHeading(event);
        if (event.status() == EventStatus.COMPLETED) {
            empty("This event is completed. Published alerts remain visible here.");
        } else if (event.visibleToCrew()) {
            action("Create alert", () -> alertForm(event));
        } else {
            empty("Publish this event before posting alerts.");
        }
        showAlerts(event.id());
    }

    private void showAlerts(int eventId) {
        List<Alert> alerts = store.alertList(eventId);
        if (alerts.isEmpty()) empty("No alerts published yet.");
        for (Alert alert : alerts) {
            int acknowledged = store.acknowledgedCount(eventId, alert.id());
            int recipients = store.alertRecipientCount(eventId, alert.id());
            String summary = acknowledged + " of " + recipients + " acknowledged";
            row(app.body, R.drawable.ic_bell, alert.title(), alert.category() + " · "
                    + alert.priority() + "\n" + summary, () -> new AlertDialog.Builder(app)
                    .setTitle(alert.title()).setMessage(alert.message() + "\n\n"
                            + MainActivity.alertDate(alert) + "\n" + summary + "\n\n"
                            + store.receiptSummary(eventId, alert.id()))
                    .setPositiveButton("Close", null).show());
        }
    }

    private void alertForm(Event event) {
        Form form = new Form("Publish alert");
        Spinner category = form.choice("Category",
                Arrays.asList("General", "Schedule", "Task", "Weather", "Security"), null);
        EditText title = form.field("Alert title", "");
        EditText message = form.multiline("Message", "");
        Spinner priority = form.choice("Priority", Arrays.asList("Normal", "High", "Urgent"), null);
        List<String> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        ids.add("");
        names.add("All assigned crew");
        for (Assignment assignment : store.roster(event.id())) {
            Member member = store.member(assignment.crewId());
            ids.add(member.id());
            names.add(member.name() + " · " + member.id());
        }
        Spinner recipients = form.choice("Recipients", names, null);
        form.show("Publish alert", () -> saved(() -> store.publishAlert(event.id(), selected(category),
                value(title), value(message), Priority.valueOf(selected(priority)),
                ids.get(recipients.getSelectedItemPosition())), "Alert published"));
    }

    private void monitor(Event event) {
        eventHeading(event);
        int id = event.id();
        int completed = 0;
        List<Task> tasks = store.taskList(id);
        for (Task task : tasks) if (task.status() == TaskStatus.COMPLETED) completed++;
        app.label(app.body, store.rosterSize(id) + " assigned crew · " + completed + " of "
                + tasks.size() + " tasks completed", 16, app.ink, true);
        app.gap(app.body, 12);
        for (Assignment assignment : store.roster(id)) {
            Member member = store.member(assignment.crewId());
            int done = 0;
            int count = 0;
            for (Task task : tasks) {
                if (task.crewId().equals(member.id())) {
                    count++;
                    if (task.status() == TaskStatus.COMPLETED) done++;
                }
            }
            row(app.body, R.drawable.ic_crew, member.name(), member.division() + " · " + done
                    + " of " + count + " tasks completed\n"
                    + store.crewAcknowledgmentProgress(id, member.id()), null);
        }
        app.gap(app.body, 14);
        app.label(app.body, "Alert acknowledgment", 19, app.ink, true);
        showAlerts(id);
    }

    private void row(LinearLayout parent, int icon, String title, String subtitle, Runnable action) {
        app.card(parent, icon, title, subtitle, app.ink, app.pale, false, action);
    }

    private void empty(String message) {
        app.gap(app.body, 10);
        app.label(app.body, message, 15, app.muted, false);
        app.gap(app.body, 8);
    }

    private void action(String title, Runnable runnable) {
        app.add(app.body, app.button(title, runnable));
    }

    private void saved(Runnable action, String message) {
        action.run();
        app.render();
        app.feedback(message);
    }

    private static String value(EditText field) { return field.getText().toString().trim(); }

    private static String selected(Spinner spinner) { return (String) spinner.getSelectedItem(); }

    private static List<String> withFirst(String first, List<String> values) {
        List<String> choices = new ArrayList<>();
        choices.add(first);
        choices.addAll(values);
        return choices;
    }

    private EditText field(LinearLayout parent, String label, String value) {
        return app.input(parent, label, value, InputType.TYPE_CLASS_TEXT);
    }

    private Spinner choice(LinearLayout parent, String label, List<String> choices, String initial) {
        Spinner spinner = new Spinner(app);
        spinner.setId(View.generateViewId());
        TextView caption = app.text(label, 14, app.ink, true);
        caption.setLabelFor(spinner.getId());
        app.add(parent, caption);
        spinner.setMinimumHeight(app.dp(48));
        spinner.setBackground(app.shape(app.panel, 14, app.line));
        app.padding(spinner, 10, 0, 10, 0);
        bind(spinner, choices, Math.max(choices.indexOf(initial), 0));
        app.add(parent, spinner);
        return spinner;
    }

    private void bind(Spinner spinner, List<String> choices, int selected) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(app, android.R.layout.simple_spinner_item, choices);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(selected);
    }

    private static void watch(Spinner spinner, Runnable listener) {
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                listener.run();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private static void listen(EditText input, Runnable listener) {
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { listener.run(); }
            @Override public void afterTextChanged(Editable editable) {}
        });
    }

    private final class Form {
        final LinearLayout content = app.column();
        private final String title;

        Form(String title) {
            this.title = title;
            app.padding(content, 20, 12, 20, 10);
        }

        EditText field(String label, String value) { return CoordinatorUi.this.field(content, label, value); }

        EditText multiline(String label, String value) {
            EditText edit = field(label, value);
            edit.setSingleLine(false);
            edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            edit.setMaxLines(5);
            return edit;
        }

        Spinner choice(String label, List<String> items, String initial) {
            return CoordinatorUi.this.choice(content, label, items, initial);
        }

        void show(String button, Runnable save) {
            TextView error = app.text("", 14, app.red, true);
            error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            app.add(content, error);
            ScrollView scroll = new ScrollView(app);
            scroll.addView(content);
            AlertDialog dialog = new AlertDialog.Builder(app).setTitle(title).setView(scroll)
                    .setNegativeButton("Cancel", null).setPositiveButton(button, null).create();
            dialog.show();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                try {
                    save.run();
                    dialog.dismiss();
                } catch (IllegalArgumentException e) {
                    error.setText(e.getMessage());
                    scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
                }
            });
        }
    }
}
