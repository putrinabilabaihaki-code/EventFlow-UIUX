package com.eventflow.app;

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static com.eventflow.app.MainActivity.Screen;
import static com.eventflow.app.PlanData.*;

final class AdminUi {
    private final MainActivity app;
    private final LocalAccounts accounts;

    AdminUi(MainActivity app, LocalAccounts accounts) {
        this.app = app;
        this.accounts = accounts;
    }

    void directory() {
        app.workspace("Account management", "Create accounts for your event team.");
        app.section("Account overview");
        List<LocalAccounts.Account> directory = accounts.directory();
        LinearLayout overview = app.row();
        app.metric(overview, Long.toString(directory.stream().filter(a -> a.role() == Role.COORDINATOR).count()),
                "Coordinators", app.turquoise);
        app.metric(overview, Long.toString(directory.stream().filter(a -> a.role() == Role.CREW).count()),
                "Crew accounts", app.periwinkle);
        app.add(app.body, overview);
        app.gap(app.body, 14);
        app.add(app.body, app.button("+  Create account", () -> app.open(Screen.CREATE_ACCOUNT)));
        app.section("Account directory");
        EditText search = app.input(app.body, "Search accounts", "", InputType.TYPE_CLASS_TEXT);
        LinearLayout results = app.column();
        app.add(app.body, results);
        Runnable refresh = () -> {
            results.removeAllViews();
            String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
            for (LocalAccounts.Account account : directory) {
                if (!(account.name() + " " + account.login()).toLowerCase(Locale.ROOT).contains(query)) continue;
                app.card(results, R.drawable.ic_crew, account.name(), displayRole(account)
                        + "\n" + account.login(), account.role() == Role.CREW ? app.periwinkle : app.turquoise,
                        app.pale, false, null);
            }
            if (results.getChildCount() == 0) app.label(results, "No matching accounts.", 15, app.muted, false);
        };
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { refresh.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        refresh.run();
    }

    void create() {
        app.workspace("Create account", "Add a Coordinator or Crew account.");
        app.section("Account information");
        EditText name = app.input(app.body, "Full name", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText login = app.input(app.body, "Email / login ID", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        Spinner role = choice(app.body, "Role", Arrays.asList("Crew Member", "Event Coordinator"));
        LinearLayout crew = app.column();
        app.add(app.body, crew);
        List<String> divisions = new ArrayList<>();
        divisions.add("Select division");
        divisions.addAll(DIVISIONS);
        Spinner division = choice(crew, "Division", divisions);
        EditText skills = app.input(crew, "Skills (optional, comma-separated)", "", InputType.TYPE_CLASS_TEXT);
        EditText start = app.input(crew, "Daily availability start (HH:mm)", "08:00", InputType.TYPE_CLASS_TEXT | InputType.TYPE_DATETIME_VARIATION_TIME);
        EditText end = app.input(crew, "Daily availability end (HH:mm)", "23:59", InputType.TYPE_CLASS_TEXT | InputType.TYPE_DATETIME_VARIATION_TIME);
        role.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                crew.setVisibility(pos == 0 ? View.VISIBLE : View.GONE);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        int passwordType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
        EditText password = app.input(app.body, "Password", "", passwordType);
        EditText confirmation = app.input(app.body, "Confirm password", "", passwordType);
        password.setSaveEnabled(false);
        confirmation.setSaveEnabled(false);
        TextView error = app.text("", 14, app.red, true);
        error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        app.add(app.body, error);
        Button create = app.button("+  Create account", () -> {});
        create.setOnClickListener(view -> {
            create.setEnabled(false);
            try {
                LocalAccounts.Account account = accounts.create(value(name), value(login),
                        role.getSelectedItemPosition() == 0 ? Role.CREW : Role.COORDINATOR,
                        (String) division.getSelectedItem(), value(skills), value(start).trim(), value(end).trim(),
                        value(password), value(confirmation));
                app.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(view.getWindowToken(), 0);
                app.onBackPressed();
                app.feedback("Account created for " + account.name());
            } catch (IllegalArgumentException e) {
                error.setText(e.getMessage());
                error.requestRectangleOnScreen(new android.graphics.Rect(0, 0, error.getWidth(), app.dp(72)));
                create.setEnabled(true);
            }
        });
        app.add(app.body, create);
        app.textAction(app.body, "Cancel", app::onBackPressed);
    }

    static String displayRole(LocalAccounts.Account account) {
        switch (account.role()) {
            case ADMIN: return "Administrator";
            case COORDINATOR: return "Event Coordinator";
            default: return account.division() + " Crew";
        }
    }

    private Spinner choice(LinearLayout parent, String title, List<String> items) {
        Spinner field = new Spinner(app);
        field.setId(View.generateViewId());
        field.setMinimumHeight(app.dp(48));
        field.setBackground(app.shape(app.panel, 14, app.line));
        app.padding(field, 12, 0, 12, 0);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(app, android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        field.setAdapter(adapter);
        TextView label = app.text(title, 14, app.muted, false);
        label.setLabelFor(field.getId());
        app.add(parent, label);
        app.add(parent, field);
        app.gap(parent, 10);
        return field;
    }

    private static String value(EditText field) { return field.getText().toString(); }
}
