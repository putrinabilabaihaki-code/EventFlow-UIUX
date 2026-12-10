package com.eventflow.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.method.PasswordTransformationMethod;
import android.text.style.StrikethroughSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewStub;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Date;
import java.text.DateFormat;

import static com.eventflow.app.EventData.CONTACTS;
import static com.eventflow.app.EventData.CREW_ID;
import static com.eventflow.app.EventData.EMAIL;
import static com.eventflow.app.EventData.Contact;
import static com.eventflow.app.PlanData.*;

public class MainActivity extends Activity {
    enum Screen {
        LOGIN("Sign In"), HOME("Home"), RUNDOWN("Live Rundown"), TASKS("My Assignments"),
        ALERTS("Alerts"), MORE("More"), ALERT("Alert Details"), CHANGE("Schedule Change"),
        TASK("Task Details"), DIRECTORY("Crew Directory"), CONTACT("Contact Details"),
        PROFILE("Profile"), CREW_EVENTS("Assigned Events"),
        COORDINATOR("Coordinator Dashboard"), MANAGE_EVENTS("Manage Events"), EVENT("Event Details"),
        PICK_CREW("Crew Selection"), PICK_TASKS("Task Assignments"), PICK_RUNDOWN("Rundown Management"),
        PICK_ALERTS("Alerts"), PICK_MONITOR("Crew Monitoring"), ROSTER("Crew Selection"),
        PLAN_TASKS("Task Assignments"), PLAN_RUNDOWN("Rundown Management"),
        PLAN_ALERTS("Alert Management"), MONITOR("Crew Monitoring");

        final String title;

        Screen(String title) { this.title = title; }
    }

    private enum Filter { All, Unread, Schedule, Task }

    private static final class Route {
        final Screen screen;
        final int index;
        Filter filter;
        int scrollY;

        Route(Screen screen, int index, Filter filter, int scrollY) {
            this.screen = screen;
            this.index = index;
            this.filter = filter;
            this.scrollY = scrollY;
        }
    }

    private final ArrayList<Route> history = new ArrayList<>();
    private EventStore store;
    private Runnable coordinatorBack;
    private LinearLayout root, footer;
    LinearLayout body;
    private ScrollView scroll;
    int navy, panel, turquoise, white, ink, muted, lightMuted, rose, red, pale, line;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new EventStore(getSharedPreferences("eventflow", MODE_PRIVATE));
        navy = getColor(R.color.navy);
        panel = getColor(R.color.panel);
        turquoise = getColor(R.color.turquoise);
        white = getColor(R.color.white);
        ink = getColor(R.color.ink);
        muted = getColor(R.color.muted);
        lightMuted = getColor(R.color.on_dark_muted);
        rose = getColor(R.color.rose);
        red = getColor(R.color.red);
        pale = getColor(R.color.pale);
        line = getColor(R.color.line);

        if (state != null && store.signedIn() && state.getString("role", "").equals(store.role().name())) {
            ArrayList<Bundle> routes = state.getParcelableArrayList("routes");
            if (routes != null) {
                for (Bundle entry : routes) {
                    history.add(new Route(Screen.valueOf(entry.getString("screen")),
                            entry.getInt("index"), Filter.valueOf(entry.getString("filter")),
                            entry.getInt("scroll")));
                }
            }
        }
        if (history.isEmpty()) {
            history.add(route(landing(), 0));
        }
        render();
    }

    private Screen landing() {
        if (store.role() == Role.COORDINATOR) return Screen.COORDINATOR;
        return store.signedIn() ? Screen.HOME : Screen.LOGIN;
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        current().scrollY = scroll.getScrollY();
        ArrayList<Bundle> routes = new ArrayList<>();
        for (Route route : history) {
            Bundle entry = new Bundle();
            entry.putString("screen", route.screen.name());
            entry.putInt("index", route.index);
            entry.putString("filter", route.filter.name());
            entry.putInt("scroll", route.scrollY);
            routes.add(entry);
        }
        state.putParcelableArrayList("routes", routes);
        if (store.signedIn()) state.putString("role", store.role().name());
    }

    private Route current() { return history.get(history.size() - 1); }

    private Route route(Screen screen, int index) {
        return new Route(screen, index, Filter.All, 0);
    }

    void open(Screen screen) { open(screen, 0); }

    void open(Screen screen, int index) {
        current().scrollY = scroll.getScrollY();
        history.add(route(screen, index));
        if (screen == Screen.ALERT && store.canWrite()) {
            store.updateCrewAlert(store.selectedEvent(), index, EventStore.READ);
        }
        render();
    }

    private void startAt(Screen screen) {
        history.clear();
        history.add(route(screen, 0));
        render();
    }

    private void selectTab(Screen screen) {
        if (current().screen == screen) return;
        Route home = history.get(0);
        if (current() == home) home.scrollY = scroll.getScrollY();
        history.clear();
        history.add(home);
        if (screen != Screen.HOME) history.add(route(screen, 0));
        render();
    }

    @Override
    public void onBackPressed() {
        if (coordinatorBack != null) {
            coordinatorBack.run();
            return;
        }
        if (history.size() > 1) {
            history.remove(history.size() - 1);
            render();
        } else {
            super.onBackPressed();
        }
    }

    void onCoordinatorSubscreen(Runnable back) {
        coordinatorBack = back;
    }

    void render() {
        coordinatorBack = null;
        setContentView(R.layout.activity_main);
        root = findViewById(R.id.root);
        body = findViewById(R.id.body);
        footer = findViewById(R.id.footer);
        scroll = findViewById(R.id.scroll);
        // Route and scroll restoration are managed together in the saved route stack.
        scroll.setSaveEnabled(false);
        body.setFocusableInTouchMode(true);
        body.requestFocus();

        Route route = current();
        Screen screen = route.screen;
        boolean dark = screen == Screen.LOGIN || screen == Screen.HOME || screen == Screen.COORDINATOR;
        root.setBackgroundColor(navy);
        if (!dark) scroll.setBackgroundColor(white);
        boolean darkNav = dark || screen == Screen.RUNDOWN || screen == Screen.TASKS
                || screen == Screen.MORE;
        boolean lightNav = !darkNav && Build.VERSION.SDK_INT >= 26;
        getWindow().setNavigationBarColor(lightNav ? white : navy);
        getWindow().getDecorView().setSystemUiVisibility(
                lightNav ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
        padding(body, dark ? 22 : 18, screen == Screen.ALERTS ? 2 : 14,
                dark ? 22 : 18, 18);

        if (!dark) header(screen.title);
        if (!store.notice().isEmpty() && screen != Screen.LOGIN) {
            label(body, store.notice(), 14, dark ? lightMuted : red, true);
            gap(body, 10);
        }
        boolean needsEvent = screen == Screen.RUNDOWN || screen == Screen.TASKS || screen == Screen.ALERTS;
        if (needsEvent && store.selectedEvent() == 0) {
            label(body, "You have no published events assigned.", 17, ink, true);
        } else switch (screen) {
            case LOGIN: login(); break;
            case HOME: home(); break;
            case RUNDOWN: rundown(); break;
            case TASKS: taskList(); break;
            case ALERTS: alerts(route.filter); break;
            case MORE: more(); break;
            case ALERT: alertDetails(route.index); break;
            case CHANGE: scheduleChange(route.index); break;
            case TASK: taskDetails(route.index); break;
            case DIRECTORY: directory(); break;
            case CONTACT: contactDetails(route.index); break;
            case PROFILE: profile(); break;
            case CREW_EVENTS: assignedEvents(); break;
            default:
                if (store.role() == Role.COORDINATOR) new CoordinatorUi(this, store).draw(screen, route.index);
                break;
        }
        if (screen == Screen.HOME || screen == Screen.RUNDOWN || screen == Screen.TASKS
                || screen == Screen.MORE) navigation(screen);
        if (route.scrollY > 0) {
            ScrollView renderedScroll = scroll;
            renderedScroll.post(() -> renderedScroll.scrollTo(0, route.scrollY));
        }
    }

    private void header(String title) {
        View header = ((ViewStub) findViewById(R.id.header_stub)).inflate();
        TextView heading = header.findViewById(R.id.screen_title);
        heading.setText(title);
        header.findViewById(R.id.back).setOnClickListener(view -> onBackPressed());
    }

    private void login() {
        body.setGravity(Gravity.CENTER_VERTICAL);
        getLayoutInflater().inflate(R.layout.view_login, body, true);
        EditText email = findViewById(R.id.login_id);
        EditText password = findViewById(R.id.password);
        TextView error = findViewById(R.id.login_error);
        ImageButton visibility = findViewById(R.id.password_visibility);
        visibility.setOnClickListener(view -> {
            boolean show = password.getTransformationMethod() != null;
            int cursor = Math.max(0, password.getSelectionEnd());
            password.setTransformationMethod(show ? null : PasswordTransformationMethod.getInstance());
            password.setSelection(Math.min(cursor, password.length()));
            visibility.setImageResource(show ? R.drawable.ic_eye_off : R.drawable.ic_eye);
            visibility.setContentDescription(show ? "Hide password" : "Show password");
        });

        Button signIn = findViewById(R.id.sign_in);
        signIn.setBackground(ripple(turquoise, 12));
        signIn.setOnClickListener(view -> {
            if (!store.signIn(email.getText().toString(), password.getText().toString())) {
                error.setText(R.string.demo_login_error);
                error.setVisibility(View.VISIBLE);
                return;
            }
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(
                    password.getWindowToken(), 0);
            startAt(landing());
        });
        password.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            signIn.performClick();
            return true;
        });
    }

    private void home() {
        LinearLayout greeting = row();
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_logo);
        greeting.addView(logo, new LinearLayout.LayoutParams(dp(38), dp(38)));
        TextView welcome = text("Good morning,\nAlya!", 16, white, true);
        padding(welcome, 10, 0, 4, 0);
        greeting.addView(welcome, weighted());
        int eventId = store.selectedEvent();
        int unread = 0;
        if (eventId != 0) {
            for (Alert alert : store.alertList(eventId)) {
                if (store.crewAlertStatus(eventId, alert.id()) == EventStore.UNREAD) unread++;
            }
        }
        ImageButton alerts = iconButton(R.drawable.ic_bell, white,
                unread == 0 ? "Alerts" : "Alerts, " + unread + " unread", () -> open(Screen.ALERTS));
        FrameLayout bell = new FrameLayout(this);
        bell.addView(alerts, new FrameLayout.LayoutParams(dp(48), dp(48)));
        if (unread > 0) {
            View dot = new View(this);
            dot.setBackground(shape(0xFFFF7B88, 6, 0));
            FrameLayout.LayoutParams dotParams =
                    new FrameLayout.LayoutParams(dp(8), dp(8), Gravity.TOP | Gravity.END);
            dotParams.setMargins(0, dp(9), dp(10), 0);
            bell.addView(dot, dotParams);
        }
        greeting.addView(bell);
        Button avatar = button("AP", () -> open(Screen.PROFILE));
        avatar.setMinWidth(0);
        avatar.setMinimumWidth(0);
        avatar.setContentDescription("Alya Putri, Profile");
        avatar.setBackground(ripple(0xFFC4DCD6, 24));
        greeting.addView(avatar, new LinearLayout.LayoutParams(dp(48), dp(48)));
        add(body, greeting);
        gap(body, 18);
        if (eventId == 0) {
            label(body, "No assigned events yet", 23, white, true);
            label(body, "Published events will appear when a coordinator adds you to their roster.",
                    15, lightMuted, false);
            return;
        }
        Event event = store.event(eventId);
        label(body, event.name(), 19, white, true);
        label(body, event.date() + " · " + event.status().label, 13, lightMuted, false);
        if (store.crewEvents().size() > 1) {
            add(body, button("Switch event", () -> open(Screen.CREW_EVENTS)));
        }
        gap(body, 12);

        List<Rundown> entries = store.rundown(eventId);
        Rundown highlight = null;
        for (Rundown entry : entries) {
            if (highlight == null || entry.changed()) highlight = entry;
        }
        if (highlight != null) showRundownHighlight(highlight, event);
        gap(body, 18);

        label(body, "Event Overview", 19, white, true);
        gap(body, 8);
        List<Task> tasks = store.taskList(eventId);
        int completed = completed(tasks);
        int total = tasks.size();
        LinearLayout first = row();
        metric(first, completed + "/" + total, "Tasks completed", turquoise);
        metric(first, Integer.toString(total - completed), "Open tasks", 0xFFF0CA85);
        add(body, first);
        gap(body, 8);
        LinearLayout second = row();
        metric(second, Integer.toString(unread), "Unread alerts", 0xFFFF9BA7);
        metric(second, Integer.toString(store.rosterSize(eventId)), "Assigned crew", 0xFFA4C9F3);
        add(body, second);
        gap(body, 10);
        int percentage = total == 0 ? 0 : Math.round(completed * 100f / total);
        label(body, "Task progress  •  " + percentage + "%", 14, white, true);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(Math.max(total, 1));
        bar.setProgress(completed);
        bar.setProgressTintList(ColorStateList.valueOf(turquoise));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF3F5161));
        bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        add(body, bar);
    }

    private static int completed(List<Task> tasks) {
        int count = 0;
        for (Task task : tasks) if (task.status() == TaskStatus.COMPLETED) count++;
        return count;
    }

    private void showRundownHighlight(Rundown entry, Event event) {
        LinearLayout live = column();
        padding(live, 19, 19, 19, 22);
        clickable(live, panel, 15, () -> {
            if (entry.changed()) open(Screen.CHANGE, entry.id());
            else selectTab(Screen.RUNDOWN);
        });
        LinearLayout top = row();
        top.addView(text(entry.title(), 16, white, false), weighted());
        badge(top, event.status().label, 0xFFB73548, white);
        add(live, top);
        gap(live, 22);
        LinearLayout time = row();
        time.addView(text(entry.time(), 36, white, true), weighted());
        time.addView(icon(R.drawable.ic_next, lightMuted), square(24));
        add(live, time);
        label(live, entry.location(), 15, lightMuted, false);
        gap(live, 25);
        add(body, live);
    }

    private void assignedEvents() {
        List<Event> events = store.crewEvents();
        if (events.isEmpty()) label(body, "You have no published events assigned.", 17, ink, true);
        for (Event event : events) {
            card(body, R.drawable.ic_calendar, event.name(),
                    event.date() + " · " + event.start() + "–" + event.end()
                            + " · " + event.status().label + "\n" + event.venue(),
                    ink, pale, false, () -> {
                        store.selectEvent(event.id());
                        startAt(Screen.HOME);
                    });
        }
    }

    void metric(LinearLayout container, String value, String caption, int color) {
        LinearLayout item = column();
        padding(item, 11, 8, 11, 8);
        item.setBackground(shape(panel, 9, 0));
        label(item, value, 22, color, true);
        label(item, caption, 12, white, false);
        LinearLayout.LayoutParams params = weighted();
        if (container.getChildCount() > 0) params.setMarginStart(dp(8));
        container.addView(item, params);
    }

    private void navigation(Screen selected) {
        LinearLayout nav = row();
        tab(nav, selected, Screen.HOME, "Home", R.drawable.ic_home);
        tab(nav, selected, Screen.RUNDOWN, "Rundown", R.drawable.ic_calendar);
        tab(nav, selected, Screen.TASKS, "Tasks", R.drawable.ic_tasks);
        tab(nav, selected, Screen.ALERTS, "Alerts", R.drawable.ic_bell);
        tab(nav, selected, Screen.MORE, "More", R.drawable.ic_more);
        add(footer, nav);
    }

    private void tab(LinearLayout nav, Screen selected, Screen screen, String label, int drawable) {
        int color = selected == screen ? turquoise : lightMuted;
        LinearLayout item = column();
        item.setGravity(Gravity.CENTER);
        item.setMinimumHeight(dp(62));
        padding(item, 1, 6, 1, 6);
        item.addView(icon(drawable, color), square(21));
        TextView caption = text(label, 11, color, selected == screen);
        caption.setGravity(Gravity.CENTER);
        add(item, caption);
        item.setContentDescription(label);
        item.setSelected(selected == screen);
        clickable(item, navy, 0, () -> {
            if (screen == Screen.ALERTS) open(screen);
            else selectTab(screen);
        });
        nav.addView(item, weighted());
    }

    private void alerts(Filter active) {
        LinearLayout filters = row();
        padding(filters, 12, 2, 12, 12);
        for (Filter filter : Filter.values()) {
            boolean selected = filter == active;
            Button chip = button(filter.name(), () -> {
                if (current().filter == filter) return;
                current().filter = filter;
                current().scrollY = 0;
                render();
            });
            chip.setTextSize(12);
            chip.setTextColor(selected ? ink : white);
            chip.setSelected(selected);
            chip.setMinimumWidth(0);
            chip.setMinWidth(0);
            padding(chip, 2, 2, 2, 2);
            chip.setBackground(ripple(selected ? white : panel, 24));
            LinearLayout.LayoutParams params = weighted();
            if (filter != Filter.All) params.setMarginStart(dp(5));
            filters.addView(chip, params);
        }
        add(findViewById(R.id.toolbar_extension), filters);

        int eventId = store.selectedEvent();
        int visible = 0;
        for (Alert alert : store.alertList(eventId)) {
            boolean unread = store.crewAlertStatus(eventId, alert.id()) == EventStore.UNREAD;
            if (active == Filter.Unread && !unread
                    || active == Filter.Schedule && !alert.category().equals("Schedule")
                    || active == Filter.Task && !alert.category().equals("Task")) continue;
            boolean urgent = alert.priority() != Priority.Normal;
            card(body, alertIcon(alert.category()), alert.title(), alert.preview() + "\n" + alertDate(alert),
                    urgent ? red : ink, urgent ? rose : pale, unread,
                    () -> open(Screen.ALERT, alert.id()));
            visible++;
        }
        if (visible == 0) {
            gap(body, 24);
            label(body, active == Filter.Unread ? "No unread alerts" : "No matching alerts", 18, ink, true);
            label(body, "New alerts will appear here.", 14, muted, false);
        }
    }

    static String alertDate(Alert alert) {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(new Date(alert.createdAt()));
    }

    private static int alertIcon(String category) {
        switch (category) {
            case "Weather": return R.drawable.ic_weather;
            case "Security": return R.drawable.ic_shield;
            case "Task": return R.drawable.ic_tasks;
            default: return R.drawable.ic_bell;
        }
    }

    private void alertDetails(int id) {
        int eventId = store.selectedEvent();
        Alert alert = store.alert(eventId, id);
        boolean schedule = alert.rundownId() != 0;
        LinearLayout content = detailCard();
        label(content, schedule ? "Schedule Change" : alert.category() + " Update",
                14, schedule ? red : muted, true);
        label(content, alertDate(alert) + " · " + alert.priority(), 12, muted, false);
        gap(content, 15);
        label(content, schedule ? alert.title() + "\n" + alert.preview() : alert.title(), 23, ink, true);
        if (schedule) {
            info(content, R.drawable.ic_clock, "New time", scheduleTimes(alert.oldTime(), alert.newTime()));
            info(content, R.drawable.ic_location, "Location", alert.location());
        }
        info(content, R.drawable.ic_info, schedule ? "Reason" : "Information", alert.message());
        if (schedule) {
            Rundown entry = store.rundownEntry(eventId, alert.rundownId());
            if (entry.alertId() == alert.id()) {
                textAction(content, "View schedule change", () -> open(Screen.CHANGE, entry.id()));
            } else {
                textAction(content, "View current rundown", () -> open(Screen.RUNDOWN));
            }
        } else if (alert.category().equals("Task")) {
            textAction(content, "View assignments", () -> open(Screen.TASKS));
        }
        acknowledgment(content, eventId, id);
    }

    private LinearLayout scheduleTimes(String previous, String updated) {
        LinearLayout times = row();
        times.addView(text(strike(previous), 14, muted, false));
        times.addView(text("  →  " + updated, 16, ink, true));
        return times;
    }

    private void scheduleChange(int id) {
        int eventId = store.selectedEvent();
        Rundown entry = store.rundownEntry(eventId, id);
        LinearLayout content = detailCard();
        LinearLayout summary = column();
        summary.setBackground(shape(rose, 12, 0));
        padding(summary, 13, 4, 13, 16);
        label(summary, "Schedule Update", 14, red, true);
        gap(summary, 8);
        label(summary, entry.title(), 20, ink, true);
        add(summary, scheduleTimes(entry.previousTime(), entry.time()));
        add(content, summary);
        gap(content, 15);
        info(content, R.drawable.ic_location, "Location", entry.location());
        info(content, R.drawable.ic_info, "Reason", entry.reason());
        for (Alert alert : store.alertList(eventId)) {
            if (alert.id() == entry.alertId()) {
                acknowledgment(content, eventId, alert.id());
                return;
            }
        }
    }

    private void acknowledgment(LinearLayout content, int eventId, int id) {
        boolean acknowledged = store.crewAlertStatus(eventId, id) == EventStore.ACKNOWLEDGED;
        footerButton(content, acknowledged ? "Back" : "Acknowledge", () -> runAction(() -> {
            if (!acknowledged) {
                store.updateCrewAlert(eventId, id, EventStore.ACKNOWLEDGED);
                feedback("Update acknowledged");
            }
            onBackPressed();
        }), acknowledged ? "Acknowledged" : null);
    }

    private void rundown() {
        int eventId = store.selectedEvent();
        Event event = store.event(eventId);
        label(body, event.name(), 20, ink, true);
        label(body, event.date() + "  •  All times are local", 14, muted, false);
        gap(body, 14);
        List<Rundown> entries = store.rundown(eventId);
        if (entries.isEmpty()) label(body, "No rundown entries yet.", 16, muted, false);
        for (Rundown entry : entries) {
            boolean changed = entry.changed();
            card(body, R.drawable.ic_clock, entry.time() + "  " + entry.title(),
                    entry.location() + (changed ? "  •  Updated" : ""),
                    ink, changed ? rose : pale, false, changed ? () -> open(Screen.CHANGE, entry.id()) : null);
        }
    }

    private void taskList() {
        int eventId = store.selectedEvent();
        List<Task> tasks = store.taskList(eventId);
        label(body, completed(tasks) + " of " + tasks.size() + " completed", 18, ink, true);
        gap(body, 12);
        if (tasks.isEmpty()) label(body, "You have no tasks for this event yet.", 16, muted, false);
        for (Task task : tasks) {
            card(body, R.drawable.ic_tasks, task.title(), task.status().label + "  •  " + task.deadline()
                    + "  •  " + task.location(), ink, pale, false, () -> open(Screen.TASK, task.id()));
        }
    }

    private void taskDetails(int id) {
        int eventId = store.selectedEvent();
        Task task = store.task(eventId, id);
        boolean done = task.status() == TaskStatus.COMPLETED;
        LinearLayout content = detailCard();
        label(content, task.title(), 23, ink, true);
        gap(content, 14);
        info(content, R.drawable.ic_tasks, "Status", task.status().label);
        info(content, R.drawable.ic_clock, "Due time", task.deadline());
        info(content, R.drawable.ic_location, "Location", task.location());
        info(content, R.drawable.ic_info, "Instructions", task.description());
        info(content, R.drawable.ic_info, "Priority", task.priority().name());
        if (store.event(eventId).status() == EventStatus.COMPLETED) return;
        if (task.status() == TaskStatus.PENDING) {
            textAction(content, "Start task", () -> updateTask(eventId, id, TaskStatus.IN_PROGRESS));
        }
        footerButton(content, done ? "Reopen task" : "Mark as completed",
                () -> updateTask(eventId, id, done ? TaskStatus.PENDING : TaskStatus.COMPLETED), null);
    }

    private void updateTask(int eventId, int id, TaskStatus status) {
        runAction(() -> {
            store.updateCrewTask(eventId, id, status);
            render();
        });
    }

    private void more() {
        card(body, R.drawable.ic_calendar, "Assigned Events", "Choose an event to view its schedule and tasks",
                ink, pale, false, () -> open(Screen.CREW_EVENTS));
        card(body, R.drawable.ic_crew, "Crew Directory", "Find team contacts and radio channels",
                ink, pale, false, () -> open(Screen.DIRECTORY));
        card(body, R.drawable.ic_info, "Profile", "Alya Putri  •  Stage Crew",
                ink, pale, false, () -> open(Screen.PROFILE));
    }

    private void directory() {
        for (int i = 0; i < CONTACTS.length; i++) {
            int index = i;
            Contact contact = CONTACTS[i];
            card(body, R.drawable.ic_crew, contact.team, contact.name + "  •  " + contact.role,
                    ink, pale, false, () -> open(Screen.CONTACT, index));
        }
    }

    private void contactDetails(int index) {
        Contact contact = CONTACTS[index];
        LinearLayout content = detailCard();
        label(content, contact.name, 24, ink, true);
        label(content, contact.role + "  •  " + contact.team, 14, muted, false);
        gap(content, 14);
        info(content, R.drawable.ic_location, "Station", contact.location);
        info(content, R.drawable.ic_crew, "Radio", "Channel " + contact.channel);
        info(content, R.drawable.ic_info, "Demo email", contact.email);
        info(content, R.drawable.ic_info, "Demo phone", contact.phone);
        textAction(content, "Copy email", () -> copy("Email", contact.email));
        footerButton(content, "Copy phone number", () -> copy("Phone number", contact.phone), null);
    }

    private void copy(String label, String value) {
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(label, value));
        if (Build.VERSION.SDK_INT < 33) {
            Toast.makeText(this, label + " copied", Toast.LENGTH_SHORT).show();
        }
    }

    private void profile() {
        LinearLayout content = detailCard();
        label(content, "Alya Putri", 24, ink, true);
        label(content, "Stage Crew", 14, muted, false);
        gap(content, 14);
        info(content, R.drawable.ic_crew, "Crew ID", CREW_ID);
        info(content, R.drawable.ic_info, "Email", EMAIL);
        info(content, R.drawable.ic_crew, "Radio", "Channel 2");
        footerButton(content, "Log out", this::confirmLogout, null);
    }

    void confirmLogout() {
        confirm("Log out of EventFlow?", "", "Log out", () -> {
            store.signOut();
            startAt(Screen.LOGIN);
        });
    }

    void confirm(String title, String message, String action, Runnable callback) {
        AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle(title)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(action, (window, which) -> runAction(callback));
        if (!message.isEmpty()) dialog.setMessage(message);
        dialog.show();
    }

    void runAction(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException e) {
            new AlertDialog.Builder(this).setTitle("Action unavailable").setMessage(e.getMessage())
                    .setPositiveButton("OK", null).show();
        }
    }

    void feedback(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    LinearLayout detailCard() {
        LinearLayout content = column();
        content.setBackground(shape(white, 15, line));
        padding(content, 16, 17, 16, 18);
        body.addView(content, new LinearLayout.LayoutParams(-1, -2, 1));
        return content;
    }

    void info(LinearLayout parent, int drawable, String caption, String value) {
        info(parent, drawable, caption, text(value, 15, ink, false));
    }

    void info(LinearLayout parent, int drawable, String caption, View value) {
        info(parent, drawable, caption, value, muted, pale);
    }

    void info(LinearLayout parent, int drawable, String caption, View value,
                      int captionColor, int iconBackground) {
        LinearLayout row = row();
        row.setGravity(Gravity.TOP);
        padding(row, 0, 11, 0, 11);
        row.addView(iconCircle(drawable, iconBackground,
                captionColor == red ? red : 0xFF365D7B), square(34));
        LinearLayout copy = column();
        padding(copy, 10, 0, 0, 0);
        label(copy, caption, 12, captionColor, captionColor == red);
        add(copy, value);
        row.addView(copy, weighted());
        add(parent, row);
    }

    void card(LinearLayout parent, int drawable, String title, String message, int color,
                      int tint, boolean unread, Runnable action) {
        LinearLayout card = row();
        padding(card, 13, 14, 11, 14);
        card.setMinimumHeight(dp(84));
        if (action == null) card.setBackground(shape(white, 10, line));
        else clickable(card, white, 10, action, line);
        card.addView(iconCircle(drawable, tint, color == red ? red : 0xFF365D7B), square(32));
        LinearLayout copy = column();
        padding(copy, 10, 0, 6, 0);
        label(copy, title, 15, color, true);
        gap(copy, 2);
        label(copy, message, 13, muted, false);
        card.addView(copy, weighted());
        if (action != null) {
            LinearLayout end = column();
            end.setGravity(Gravity.CENTER);
            if (unread) {
                View dot = new View(this);
                dot.setBackground(shape(red, 5, 0));
                end.addView(dot, square(7));
                gap(end, 5);
                card.setContentDescription(title + ", unread. " + message);
            }
            end.addView(icon(R.drawable.ic_next, ink), square(20));
            card.addView(end);
        }
        add(parent, card);
        gap(parent, 8);
    }

    private void footerButton(LinearLayout content, String label, Runnable action, String status) {
        content.addView(new View(this), new LinearLayout.LayoutParams(-1, dp(20), 1));
        if (status != null) {
            TextView confirmation = text(status, 14, muted, true);
            confirmation.setGravity(Gravity.CENTER);
            add(content, confirmation);
            gap(content, 8);
        }
        add(content, button(label, action));
    }

    void textAction(LinearLayout content, String label, Runnable action) {
        Button button = button(label, action);
        button.setBackground(ripple(pale, 10));
        gap(content, 8);
        add(content, button);
    }

    Button button(String label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(ink);
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setTypeface(null, Typeface.BOLD);
        button.setMinHeight(dp(48));
        button.setMinimumHeight(dp(48));
        padding(button, 8, 7, 8, 7);
        button.setBackground(ripple(turquoise, 12));
        button.setOnClickListener(view -> action.run());
        return button;
    }

    private ImageButton iconButton(int drawable, int color, String label, Runnable action) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(drawable);
        button.setImageTintList(ColorStateList.valueOf(color));
        button.setBackground(ripple(navy, 24));
        button.setContentDescription(label);
        button.setScaleType(ImageView.ScaleType.CENTER);
        button.setOnClickListener(view -> action.run());
        return button;
    }

    private ImageView iconCircle(int drawable, int background, int color) {
        ImageView image = icon(drawable, color);
        image.setBackground(shape(background, 24, 0));
        padding(image, 6, 6, 6, 6);
        return image;
    }

    private ImageView icon(int drawable, int color) {
        ImageView image = new ImageView(this);
        image.setImageResource(drawable);
        image.setImageTintList(ColorStateList.valueOf(color));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    private void badge(LinearLayout parent, String value, int background, int color) {
        TextView badge = text(value, 11, color, true);
        padding(badge, 7, 3, 7, 3);
        badge.setBackground(shape(background, 5, 0));
        parent.addView(badge);
    }

    private CharSequence strike(String value) {
        SpannableString text = new SpannableString(value);
        text.setSpan(new StrikethroughSpan(), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    TextView text(CharSequence value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(null, Typeface.BOLD);
        return text;
    }

    void label(LinearLayout parent, CharSequence value, int size, int color, boolean bold) {
        add(parent, text(value, size, color, bold));
    }

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0, -2, 1);
    }

    private LinearLayout.LayoutParams square(int size) {
        return new LinearLayout.LayoutParams(dp(size), dp(size));
    }

    void add(LinearLayout parent, View child) {
        parent.addView(child, new LinearLayout.LayoutParams(-1, -2));
    }

    void gap(LinearLayout parent, int height) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height)));
    }

    void padding(View view, int start, int top, int end, int bottom) {
        view.setPaddingRelative(dp(start), dp(top), dp(end), dp(bottom));
    }

    private void clickable(View view, int color, int radius, Runnable action) {
        clickable(view, color, radius, action, 0);
    }

    private void clickable(View view, int color, int radius, Runnable action, int outline) {
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x2680DCDC),
                shape(color, radius, outline), null));
        view.setFocusable(true);
        view.setOnClickListener(target -> action.run());
    }

    private RippleDrawable ripple(int color, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x33142239),
                shape(color, radius, 0), null);
    }

    GradientDrawable shape(int color, int radius, int outline) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (outline != 0) drawable.setStroke(dp(1), outline);
        return drawable;
    }

    int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
