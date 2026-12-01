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

import static com.eventflow.app.EventData.*;

public class MainActivity extends Activity {
    private enum Screen {
        LOGIN("Sign In"), HOME("Home"), RUNDOWN("Live Rundown"), TASKS("My Assignments"),
        ALERTS("Alerts"), MORE("More"), ALERT("Alert Details"), CHANGE("Schedule Change"),
        TASK("Task Details"), DIRECTORY("Crew Directory"), CONTACT("Contact Details"),
        PROFILE("Profile");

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
    private LinearLayout root, body, footer;
    private ScrollView scroll;
    private int navy, panel, turquoise, white, ink, muted, lightMuted, rose, red, pale, line;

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

        if (state != null && store.signedIn()) {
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
            history.add(route(store.signedIn() ? Screen.HOME : Screen.LOGIN, 0));
        }
        render();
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
    }

    private Route current() { return history.get(history.size() - 1); }

    private Route route(Screen screen, int index) {
        return new Route(screen, index, Filter.All, 0);
    }

    private void open(Screen screen) { open(screen, 0); }

    private void open(Screen screen, int index) {
        current().scrollY = scroll.getScrollY();
        history.add(route(screen, index));
        if (screen == Screen.ALERT) store.markOpened(index);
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
        if (history.size() > 1) {
            history.remove(history.size() - 1);
            render();
        } else {
            super.onBackPressed();
        }
    }

    private void render() {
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
        boolean dark = screen == Screen.LOGIN || screen == Screen.HOME;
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
        switch (screen) {
            case LOGIN: login(); break;
            case HOME: home(); break;
            case RUNDOWN: rundown(); break;
            case TASKS: taskList(); break;
            case ALERTS: alerts(route.filter); break;
            case MORE: more(); break;
            case ALERT: alertDetails(route.index); break;
            case CHANGE: scheduleChange(); break;
            case TASK: taskDetails(route.index); break;
            case DIRECTORY: directory(); break;
            case CONTACT: contactDetails(route.index); break;
            case PROFILE: profile(); break;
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
            String id = email.getText().toString().trim();
            if (!(EMAIL.equalsIgnoreCase(id) || CREW_ID.equalsIgnoreCase(id))
                    || !PASSWORD.equals(password.getText().toString())) {
                error.setText(R.string.demo_login_error);
                error.setVisibility(View.VISIBLE);
                return;
            }
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(
                    password.getWindowToken(), 0);
            store.setSignedIn(true);
            startAt(Screen.HOME);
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
        int unread = store.unread();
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
        gap(body, 26);

        LinearLayout live = column();
        padding(live, 19, 19, 19, 22);
        clickable(live, panel, 15, () -> open(Screen.CHANGE));
        LinearLayout top = row();
        top.addView(text("Main Performance", 16, white, false), weighted());
        badge(top, "LIVE", 0xFFB73548, white);
        add(live, top);
        gap(live, 22);
        LinearLayout time = row();
        time.addView(text(NEW_TIME, 36, white, true), weighted());
        time.addView(icon(R.drawable.ic_next, lightMuted), square(24));
        add(live, time);
        label(live, MAIN_STAGE, 15, lightMuted, false);
        gap(live, 25);
        add(body, live);
        gap(body, 18);

        label(body, "Event Overview", 19, white, true);
        gap(body, 8);
        int completed = store.completed();
        int total = TASKS.length;
        int crewCount = 0;
        for (Contact contact : CONTACTS) crewCount += contact.members;
        LinearLayout first = row();
        metric(first, completed + "/" + total, "Tasks completed", turquoise);
        metric(first, Integer.toString(total - completed), "Pending tasks", 0xFFF0CA85);
        add(body, first);
        gap(body, 8);
        LinearLayout second = row();
        metric(second, Integer.toString(unread), "Unread alerts", 0xFFFF9BA7);
        metric(second, Integer.toString(crewCount), "Active crew", 0xFFA4C9F3);
        add(body, second);
        gap(body, 10);
        int percentage = Math.round(completed * 100f / total);
        label(body, "Task progress  •  " + percentage + "%", 14, white, true);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(total);
        bar.setProgress(completed);
        bar.setProgressTintList(ColorStateList.valueOf(turquoise));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF3F5161));
        bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        add(body, bar);
    }

    private void metric(LinearLayout container, String value, String caption, int color) {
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

        int visible = 0;
        for (int i = 0; i < ALERTS.length; i++) {
            Alert alert = ALERTS[i];
            boolean unread = !store.read(i);
            if (active == Filter.Unread && !unread
                    || active == Filter.Schedule && !alert.type.equals("Schedule")
                    || active == Filter.Task && !alert.type.equals("Task")) continue;
            int index = i;
            boolean urgent = i == 0;
            card(body, alert.icon, alert.title, alert.preview + "\n" + alert.age,
                    urgent ? red : ink, urgent ? rose : pale, unread,
                    () -> open(Screen.ALERT, index));
            visible++;
        }
        if (visible == 0) {
            gap(body, 24);
            label(body, "No unread alerts", 18, ink, true);
            label(body, "New alerts will appear here.", 14, muted, false);
        }
    }

    private void alertDetails(int index) {
        Alert alert = ALERTS[index];
        LinearLayout content = detailCard();
        LinearLayout metadata = row();
        metadata.addView(text(index == 0 ? "Schedule Change" : alert.type + " Update",
                14, index == 0 ? red : muted, true), weighted());
        metadata.addView(text(alert.age, 12, index == 0 ? red : muted, false));
        add(content, metadata);
        gap(content, 19);
        label(content, index == 0 ? alert.title + "\n" + alert.preview : alert.title,
                23, ink, true);
        gap(content, 22);

        if (index == 0) {
            LinearLayout time = row();
            time.addView(text(NEW_TIME, 16, ink, true));
            TextView old = text(strike(OLD_TIME), 13, muted, false);
            padding(old, 7, 0, 7, 0);
            time.addView(old);
            badge(time, CHANGE, rose, red);
            info(content, R.drawable.ic_clock, "New Time", time);
            info(content, R.drawable.ic_location, "Location", MAIN_STAGE);
        }
        info(content, R.drawable.ic_info, index == 0 ? "Reason" : "Information", alert.information);
        info(content, R.drawable.ic_crew, "Affected Crew", alert.crew);

        if (index == 0) {
            textAction(content, "View schedule change", () -> open(Screen.CHANGE));
        } else if (index == 3) {
            textAction(content, "View assignment", () -> open(Screen.TASK, 0));
        }
        acknowledgment(content, index);
    }

    private void scheduleChange() {
        LinearLayout content = detailCard();
        LinearLayout summary = column();
        summary.setBackground(shape(rose, 12, 0));
        padding(summary, 13, 4, 13, 16);
        info(summary, R.drawable.ic_calendar, "Schedule Update",
                text(ALERTS[0].age, 13, red, false), red, rose);
        gap(summary, 2);
        label(summary, "Main Performance\nmoved to " + NEW_TIME, 20, ink, true);
        LinearLayout times = row();
        times.addView(text(strike(OLD_TIME), 14, red, false));
        times.addView(text("  →  " + NEW_TIME, 14, ink, true));
        add(summary, times);
        add(content, summary);
        gap(content, 15);
        info(content, R.drawable.ic_crew, "Affected", AFFECTED);
        info(content, R.drawable.ic_info, "Reason", REASON);
        acknowledgment(content, 0);
    }

    private void acknowledgment(LinearLayout content, int index) {
        boolean acknowledged = store.acknowledged(index);
        footerButton(content, acknowledged ? "Back" : "Acknowledge", () -> {
            if (!acknowledged) {
                store.acknowledge(index);
                Toast.makeText(this, "Update acknowledged", Toast.LENGTH_SHORT).show();
            }
            onBackPressed();
        }, acknowledged ? "Acknowledged" : null);
    }

    private void rundown() {
        label(body, EVENT, 20, ink, true);
        label(body, "Show day  •  All times are local", 14, muted, false);
        gap(body, 14);
        for (String[] event : RUNDOWN) {
            boolean changed = event[0].equals(NEW_TIME);
            card(body, R.drawable.ic_clock, event[0] + "  " + event[1],
                    event[2] + (changed ? "  •  Updated " + CHANGE : ""),
                    ink, changed ? rose : pale, false, changed ? () -> open(Screen.CHANGE) : null);
        }
    }

    private void taskList() {
        label(body, store.completed() + " of " + TASKS.length + " completed", 18, ink, true);
        gap(body, 12);
        for (int i = 0; i < TASKS.length; i++) {
            int index = i;
            Task task = TASKS[i];
            String status = store.done(i) ? "Completed" : "Pending";
            card(body, R.drawable.ic_tasks, task.title, status + "  •  " + task.time
                    + "  •  " + task.location, ink, pale, false, () -> open(Screen.TASK, index));
        }
    }

    private void taskDetails(int index) {
        Task task = TASKS[index];
        boolean done = store.done(index);
        LinearLayout content = detailCard();
        label(content, task.title, 23, ink, true);
        gap(content, 14);
        info(content, R.drawable.ic_tasks, "Status", done ? "Completed" : "Pending");
        info(content, R.drawable.ic_clock, "Due time", task.time);
        info(content, R.drawable.ic_location, "Location", task.location);
        info(content, R.drawable.ic_info, "Instructions", task.instructions);
        footerButton(content, done ? "Reopen task" : "Mark as completed", () -> {
            store.setDone(index, !done);
            render();
        }, null);
    }

    private void more() {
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
        label(content, "Stage Crew  •  " + EVENT, 14, muted, false);
        gap(content, 14);
        info(content, R.drawable.ic_crew, "Crew ID", CREW_ID);
        info(content, R.drawable.ic_info, "Email", EMAIL);
        info(content, R.drawable.ic_crew, "Radio", "Channel 2");
        footerButton(content, "Log out", () -> new AlertDialog.Builder(this)
                .setTitle("Log out of EventFlow?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Log out", (dialog, which) -> {
                    store.setSignedIn(false);
                    startAt(Screen.LOGIN);
                }).show(), null);
    }

    private LinearLayout detailCard() {
        LinearLayout content = column();
        content.setBackground(shape(white, 15, line));
        padding(content, 16, 17, 16, 18);
        body.addView(content, new LinearLayout.LayoutParams(-1, -2, 1));
        return content;
    }

    private void info(LinearLayout parent, int drawable, String caption, String value) {
        info(parent, drawable, caption, text(value, 15, ink, false));
    }

    private void info(LinearLayout parent, int drawable, String caption, View value) {
        info(parent, drawable, caption, value, muted, pale);
    }

    private void info(LinearLayout parent, int drawable, String caption, View value,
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

    private void card(LinearLayout parent, int drawable, String title, String message, int color,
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

    private void textAction(LinearLayout content, String label, Runnable action) {
        Button button = button(label, action);
        button.setBackground(ripple(pale, 10));
        gap(content, 8);
        add(content, button);
    }

    private Button button(String label, Runnable action) {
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

    private TextView text(CharSequence value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(null, Typeface.BOLD);
        return text;
    }

    private void label(LinearLayout parent, CharSequence value, int size, int color, boolean bold) {
        add(parent, text(value, size, color, bold));
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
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

    private void add(LinearLayout parent, View child) {
        parent.addView(child, new LinearLayout.LayoutParams(-1, -2));
    }

    private void gap(LinearLayout parent, int height) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height)));
    }

    private void padding(View view, int start, int top, int end, int bottom) {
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

    private GradientDrawable shape(int color, int radius, int outline) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (outline != 0) drawable.setStroke(dp(1), outline);
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
