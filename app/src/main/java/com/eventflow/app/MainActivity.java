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
        PLAN_ALERTS("Alert Management"), MONITOR("Crew Monitoring"),
        COORDINATOR_MORE("More"), ADMIN("Account management"), CREATE_ACCOUNT("Create account"),
        CREW_EVENT("My event"), MEMBER_CONTACT("Crew member");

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
    int navy, panel, turquoise, white, ink, muted, lightMuted, rose, red, pale, line, amber, periwinkle;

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
        amber = getColor(R.color.amber);
        periwinkle = getColor(R.color.periwinkle);

        if (state != null && store.signedIn() && state.getString("account", "").equals(store.account().id())) {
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
        if (store.role() == Role.ADMIN) return Screen.ADMIN;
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
        if (store.signedIn()) state.putString("account", store.account().id());
    }

    private Route current() { return history.get(history.size() - 1); }

    private Route route(Screen screen, int index) {
        return new Route(screen, index, Filter.All, 0);
    }

    void open(Screen screen) { open(screen, 0); }

    void open(Screen screen, int index) {
        if (!allows(screen)) return;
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

    void selectTab(Screen screen) {
        if (!allows(screen)) return;
        if (current().screen == screen) return;
        Route home = history.get(0);
        if (current() == home) home.scrollY = scroll.getScrollY();
        history.clear();
        history.add(home);
        if (screen != landing()) history.add(route(screen, 0));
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
        if (!allows(screen)) {
            startAt(landing());
            return;
        }
        root.setBackgroundColor(navy);
        getWindow().setNavigationBarColor(navy);
        getWindow().getDecorView().setSystemUiVisibility(0);
        padding(body, 16, screen == Screen.ALERTS ? 4 : 12, 16, 18);
        if (screen != Screen.LOGIN && screen != landing()) header(screen.title);
        if (!store.notice().isEmpty() && screen != Screen.LOGIN) {
            label(body, store.notice(), 14, red, true);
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
            case CREW_EVENT: crewEvent(); break;
            case MEMBER_CONTACT: memberContact(route.index); break;
            case ADMIN: new AdminUi(this, store.accounts).directory(); break;
            case CREATE_ACCOUNT: new AdminUi(this, store.accounts).create(); break;
            default:
                if (store.role() == Role.COORDINATOR) new CoordinatorUi(this, store).draw(screen, route.index);
                break;
        }
        if (hasNavigation(screen)) navigation(screen);
        if (route.scrollY > 0) {
            ScrollView renderedScroll = scroll;
            renderedScroll.post(() -> renderedScroll.scrollTo(0, route.scrollY));
        }
    }

    private boolean allows(Screen screen) {
        if (screen == Screen.LOGIN) return !store.signedIn();
        if (!store.signedIn()) return false;
        if (screen == Screen.PROFILE) return true;
        switch (screen) {
            case ADMIN: case CREATE_ACCOUNT:
                return store.role() == Role.ADMIN;
            case HOME: case RUNDOWN: case TASKS: case ALERTS: case MORE: case ALERT:
            case CHANGE: case TASK: case DIRECTORY: case CONTACT: case CREW_EVENTS:
            case CREW_EVENT: case MEMBER_CONTACT:
                return store.role() == Role.CREW;
            default:
                return store.role() == Role.COORDINATOR;
        }
    }

    private boolean hasNavigation(Screen screen) {
        switch (screen) {
            case HOME: case RUNDOWN: case TASKS: case MORE:
            case COORDINATOR: case MANAGE_EVENTS: case PICK_CREW: case PICK_ALERTS: case COORDINATOR_MORE:
                return true;
            case ADMIN: case PROFILE:
                return store.role() == Role.ADMIN;
            default:
                return false;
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
        LocalAccounts.Account account = store.account();
        workspace("Hello, " + account.name() + "!", "");
        int eventId = store.selectedEvent();
        if (eventId == 0) {
            LinearLayout empty = hero("Your assigned event", "No assigned events yet",
                    "Published events will appear when a coordinator adds you to the roster.");
            textAction(empty, "Assigned Events", () -> open(Screen.CREW_EVENTS));
            return;
        }
        Event event = store.event(eventId);
        List<Task> tasks = store.taskList(eventId);
        int completed = 0;
        for (Task task : tasks) if (task.status() == TaskStatus.COMPLETED) completed++;
        List<Alert> alerts = store.alertList(eventId);
        int unread = 0;
        Alert important = null;
        for (Alert alert : alerts) {
            if (store.crewAlertStatus(eventId, alert.id()) == EventStore.UNREAD) {
                unread++;
                if (important == null || alert.priority().ordinal() > important.priority().ordinal()) important = alert;
            }
        }
        LinearLayout assignment = hero("Your assigned event", event.name(), event.date() + " · "
                + event.start() + "–" + event.end() + " · " + account.division() + "\n"
                + event.venue() + " · " + event.status().label);
        add(assignment, button("View my event  →", () -> open(Screen.CREW_EVENT)));
        if (store.crewEvents().size() > 1) {
            textAction(assignment, "Switch event", () -> open(Screen.CREW_EVENTS));
        }
        gap(body, 10);
        LinearLayout progress = hero("Your progress", "Personal assignments", "Task completion");
        ring(progress, completed, tasks.size(), completed + "/" + tasks.size(),
                (tasks.size() - completed) + " pending");
        int percent = tasks.isEmpty() ? 0 : Math.round(100f * completed / tasks.size());
        label(progress, "Task progress  •  " + percent + "%", 12, muted, false);
        add(progress, button("View assignments  →", () -> selectTab(Screen.TASKS)));
        section("Personal overview");
        LinearLayout metrics = row();
        metric(metrics, Integer.toString(unread), "Unread alerts", red);
        metric(metrics, Integer.toString(store.rosterSize(eventId)), "Event crew", periwinkle);
        add(body, metrics);
        List<Rundown> entries = store.rundown(eventId);
        String now = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.ROOT).format(new Date());
        Rundown next = null;
        for (Rundown item : entries) {
            if ((event.date() + " " + item.time()).compareTo(now) >= 0) { next = item; break; }
        }
        section(next != null || entries.isEmpty() ? "Up next" : "Event rundown");
        if (entries.isEmpty()) label(body, "No rundown entries yet.", 14, muted, false);
        else {
            Rundown preview = next != null ? next : entries.get(0);
            card(body, R.drawable.ic_clock, preview.time() + "  " + preview.title(),
                    preview.location(), turquoise, pale, false, () -> selectTab(Screen.RUNDOWN));
        }
        section("My assignments");
        if (tasks.isEmpty()) label(body, "No tasks assigned for this event.", 14, muted, false);
        for (int i = 0; i < Math.min(2, tasks.size()); i++) {
            Task task = tasks.get(i);
            card(body, R.drawable.ic_tasks, task.title(), task.status().label,
                    task.status() == TaskStatus.COMPLETED ? turquoise : amber,
                    pale, false, () -> open(Screen.TASK, task.id()));
        }
        section("Important update");
        if (important == null) label(body, "You’re up to date.", 14, muted, false);
        else {
            Alert alert = important;
            card(body, R.drawable.ic_bell, alert.title(), alert.preview(), red, rose, true,
                    () -> open(Screen.ALERT, alert.id()));
        }
    }

    private void crewEvent() {
        Event event = store.event(store.selectedEvent());
        workspace("My event", event.name());
        LinearLayout summary = hero(event.status().label, event.name(), event.date() + " · "
                + event.start() + "–" + event.end());
        info(summary, R.drawable.ic_location, "Venue", event.venue());
        info(summary, R.drawable.ic_info, "Event information", event.description());
        add(summary, button("View event rundown", () -> selectTab(Screen.RUNDOWN)));
        textAction(summary, "View assignments", () -> selectTab(Screen.TASKS));
    }

    void workspace(String title, String subtitle) {
        LinearLayout brand = row();
        ImageView logo = icon(R.drawable.ic_logo, turquoise);
        brand.addView(logo, square(24));
        TextView name = text("EventFlow", 22, turquoise, true);
        padding(name, 7, 0, 0, 0);
        brand.addView(name, weighted());
        if (current().screen == Screen.HOME || current().screen == Screen.COORDINATOR) {
            Screen alerts = store.role() == Role.COORDINATOR ? Screen.PICK_ALERTS : Screen.ALERTS;
            brand.addView(iconButton(R.drawable.ic_bell, muted, "Open alerts", () -> open(alerts)), square(48));
            StringBuilder initials = new StringBuilder();
            for (String part : store.account().name().split("\s+")) {
                if (!part.isEmpty() && initials.length() < 2) initials.append(part.substring(0, 1));
            }
            Button profile = button(initials.toString(), () -> open(Screen.PROFILE));
            profile.setMinimumWidth(0);
            profile.setContentDescription(store.account().name() + ", Profile");
            styleSecondary(profile, turquoise);
            brand.addView(profile, square(48));
        }
        add(body, brand);
        String workspace = store.role() == Role.ADMIN ? "Administrator workspace"
                : store.role() == Role.COORDINATOR ? "Coordinator workspace" : "Crew workspace";
        label(body, workspace.toUpperCase(java.util.Locale.ROOT), 11, muted, false);
        gap(body, 12);
        label(body, title, 24, white, true);
        if (!subtitle.isEmpty()) label(body, subtitle, 14, muted, false);
        gap(body, 12);
    }

    LinearLayout surface(LinearLayout parent) {
        LinearLayout content = column();
        content.setBackground(shape(panel, 14, line));
        padding(content, 12, 10, 12, 10);
        add(parent, content);
        gap(parent, 8);
        return content;
    }

    void section(String title) {
        gap(body, 16);
        label(body, title, 18, white, true);
        gap(body, 8);
    }

    LinearLayout hero(String eyebrow, String title, String subtitle) {
        LinearLayout card = column();
        GradientDrawable background = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF112935, 0xFF122638});
        background.setCornerRadius(dp(16));
        background.setStroke(dp(1), line);
        card.setBackground(background);
        padding(card, 14, 12, 14, 12);
        label(card, eyebrow.toUpperCase(java.util.Locale.ROOT), 12, turquoise, true);
        gap(card, 4);
        label(card, title, 22, white, true);
        if (!subtitle.isEmpty()) label(card, subtitle, 14, muted, false);
        gap(card, 10);
        add(body, card);
        return card;
    }

    void ring(LinearLayout parent, int done, int total, String count, String detail) {
        LinearLayout row = row();
        row.addView(new StaffingRing(this, done, total, turquoise, 0xFF243F4C, white), square(83));
        LinearLayout copy = column();
        padding(copy, 12, 0, 0, 0);
        label(copy, count, 16, white, true);
        label(copy, detail, 13, done >= total && total > 0 ? turquoise : amber, false);
        row.addView(copy, weighted());
        add(parent, row);
        gap(parent, 8);
    }

    void progress(LinearLayout parent, int count, int total, int accent) {
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(Math.max(1, total));
        bar.setProgress(count);
        bar.setProgressTintList(ColorStateList.valueOf(accent));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(line));
        bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        add(parent, bar);
    }

    EditText input(LinearLayout parent, String name, String value, int inputType) {
        TextView caption = text(name, 13, muted, false);
        EditText edit = new EditText(this);
        edit.setId(View.generateViewId());
        caption.setLabelFor(edit.getId());
        add(parent, caption);
        edit.setInputType(inputType);
        edit.setSingleLine(true);
        edit.setText(value);
        edit.setMinHeight(dp(48));
        edit.setTextSize(16);
        edit.setBackground(shape(panel, 14, line));
        padding(edit, 12, 6, 12, 6);
        add(parent, edit);
        gap(parent, 9);
        return edit;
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
        item.setBackground(shape(panel, 14, line));
        label(item, value, 22, color, true);
        label(item, caption, 12, muted, false);
        LinearLayout.LayoutParams params = weighted();
        if (container.getChildCount() > 0) params.setMarginStart(dp(8));
        container.addView(item, params);
    }

    private void navigation(Screen selected) {
        LinearLayout nav = row();
        View divider = new View(this);
        divider.setBackgroundColor(line);
        footer.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        if (store.role() == Role.ADMIN) {
            tab(nav, selected, Screen.ADMIN, "Accounts", R.drawable.ic_crew);
            tab(nav, selected, Screen.PROFILE, "Profile", R.drawable.ic_info);
        } else if (store.role() == Role.COORDINATOR) {
            tab(nav, selected, Screen.COORDINATOR, "Home", R.drawable.ic_home);
            tab(nav, selected, Screen.MANAGE_EVENTS, "Events", R.drawable.ic_calendar);
            tab(nav, selected, Screen.PICK_CREW, "Crew", R.drawable.ic_crew);
            tab(nav, selected, Screen.PICK_ALERTS, "Alerts", R.drawable.ic_bell);
            tab(nav, selected, Screen.COORDINATOR_MORE, "More", R.drawable.ic_more);
        } else {
            tab(nav, selected, Screen.HOME, "Home", R.drawable.ic_home);
            tab(nav, selected, Screen.RUNDOWN, "Rundown", R.drawable.ic_calendar);
            tab(nav, selected, Screen.TASKS, "Tasks", R.drawable.ic_tasks);
            tab(nav, selected, Screen.ALERTS, "Alerts", R.drawable.ic_bell);
            tab(nav, selected, Screen.MORE, "More", R.drawable.ic_more);
        }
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
            chip.setTextColor(selected ? navy : white);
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
        long completed = tasks.stream().filter(task -> task.status() == TaskStatus.COMPLETED).count();
        label(body, completed + " of " + tasks.size() + " completed", 18, ink, true);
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
        workspace("Task details", "My assignment");
        LinearLayout summary = hero(task.status().label, task.title(), task.description());
        info(summary, R.drawable.ic_clock, "Due time", task.deadline());
        info(summary, R.drawable.ic_location, "Location", task.location());
        section("Assignment information");
        LinearLayout content = surface(body);
        info(content, R.drawable.ic_calendar, "Assigned event", store.event(eventId).name());
        info(content, R.drawable.ic_crew, "Assigned crew", store.account().name() + " · " + task.division());
        info(content, R.drawable.ic_info, "Priority", task.priority().name());
        section("Task status");
        content = surface(body);
        label(content, task.status().label, 18, done ? turquoise : amber, true);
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
        card(body, R.drawable.ic_info, "Profile", store.account().name() + " · "
                        + AdminUi.displayRole(store.account()),
                ink, pale, false, () -> open(Screen.PROFILE));
    }

    private void directory() {
        section("Division contacts");
        for (int i = 0; i < CONTACTS.length; i++) {
            int index = i;
            Contact contact = CONTACTS[i];
            card(body, R.drawable.ic_crew, contact.team, contact.name + "  •  " + contact.role,
                    ink, pale, false, () -> open(Screen.CONTACT, index));
        }
        section("Crew members");
        List<Member> members = store.members();
        for (int i = 0; i < members.size(); i++) {
            int index = i;
            Member member = members.get(i);
            card(body, R.drawable.ic_crew, member.name(), member.division(), ink, pale, false,
                    () -> open(Screen.MEMBER_CONTACT, index));
        }
    }

    private void memberContact(int index) {
        Member member = store.members().get(index);
        LinearLayout content = detailCard();
        label(content, member.name(), 23, ink, true);
        info(content, R.drawable.ic_crew, "Division", member.division());
        if (member.email().contains("@")) {
            info(content, R.drawable.ic_info, "Email", member.email());
            textAction(content, "Copy email", () -> copy("Email", member.email()));
        }
        if (!member.phone().isEmpty()) {
            info(content, R.drawable.ic_info, "Phone", member.phone());
            textAction(content, "Copy phone number", () -> copy("Phone number", member.phone()));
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
        LocalAccounts.Account account = store.account();
        workspace("Profile", AdminUi.displayRole(account));
        LinearLayout content = detailCard();
        label(content, account.name(), 24, white, true);
        info(content, R.drawable.ic_info, "Login", account.login());
        if (account.role() == Role.CREW) {
            info(content, R.drawable.ic_crew, "Crew ID", account.id());
            info(content, R.drawable.ic_crew, "Division", account.division());
            if (EventData.CREW_ID.equals(account.id())) info(content, R.drawable.ic_crew, "Radio", "Channel 2");
        }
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
        AlertDialog shown = dialog.show();
        if (action.equals("Remove") || action.equals("Reset")) {
            shown.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(red);
        }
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
        content.setBackground(shape(panel, 15, line));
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
                captionColor == red ? red : periwinkle), square(34));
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
        if (action == null) card.setBackground(shape(panel, 14, line));
        else clickable(card, panel, 14, action, line);
        card.addView(iconCircle(drawable, tint, color == red ? red : periwinkle), square(32));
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
        styleSecondary(button, turquoise);
        gap(content, 8);
        add(content, button);
    }

    Button button(String label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(navy);
        button.setTextSize(14);
        button.setStateListAnimator(null);
        button.setAllCaps(false);
        button.setTypeface(null, Typeface.BOLD);
        button.setMinHeight(dp(48));
        button.setMinimumHeight(dp(48));
        padding(button, 8, 7, 8, 7);
        android.graphics.drawable.StateListDrawable background = new android.graphics.drawable.StateListDrawable();
        background.addState(new int[]{-android.R.attr.state_enabled}, shape(line, 14, 0));
        background.addState(new int[]{}, ripple(turquoise, 14));
        button.setBackground(background);
        button.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{muted, navy}));
        button.setOnClickListener(view -> action.run());
        return button;
    }

    void styleSecondary(Button button, int color) {
        button.setTextColor(color);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x2262E4D5),
                shape(panel, 14, line), null));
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
