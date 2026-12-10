package com.eventflow.app;

import static org.junit.Assert.*;

import android.app.AlertDialog;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.os.Looper;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.ScrollView;
import android.widget.TextView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {24, 35})
public class EventFlowTest {
    private ActivityController<MainActivity> controller;
    private MainActivity activity;

    @Before
    public void start() {
        Context context = RuntimeEnvironment.getApplication();
        var preferences = context.getSharedPreferences("eventflow", Context.MODE_PRIVATE);
        preferences.edit().clear().commit();
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        activity = controller.get();
    }

    @After
    public void stop() {
        controller.pause().stop().destroy();
    }

    @Test
    public void loginTogglesPasswordValidatesAndLogsOut() {
        EditText password = activity.findViewById(R.id.password);
        password.setText("bad password");
        assertTrue(password.getTransformationMethod() instanceof PasswordTransformationMethod);
        activity.findViewById(R.id.password_visibility).performClick();
        assertNull(password.getTransformationMethod());
        activity.findViewById(R.id.password_visibility).performClick();
        assertTrue(password.getTransformationMethod() instanceof PasswordTransformationMethod);
        click(R.id.sign_in);
        assertFalse(store().signedIn());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.login_error).getVisibility());

        signIn();
        restart();
        assertTrue(store().signedIn());
        assertNotNull(find("8/12"));
        click("Alya Maesaroh, Profile");
        click("Log out");
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertFalse(store().signedIn());
        assertNotNull(activity.findViewById(R.id.sign_in));
    }

    @Test
    public void assignmentUpdatesDashboardAndSurvivesFreshLaunch() {
        signIn();
        click("Tasks");
        click("Distribute wristbands");
        click("Mark as completed");
        assertNotNull(find("Completed"));
        click(R.id.back);
        click("Home");
        assertNotNull(find("9/12"));
        restart();
        assertNotNull(find("Task progress  •  75%"));
        click("Tasks");
        click("Distribute wristbands");
        click("Reopen task");
        assertNotNull(find("Pending"));
        assertEquals(PlanData.TaskStatus.PENDING, store().task(DemoPlan.ORIGINAL_EVENT, 100).status());
    }

    @Test
    public void filtersAndAcknowledgmentSurviveNavigationAndRecreation() {
        signIn();
        click("Alerts");
        assertEquals(0, ((ViewGroup) activity.findViewById(R.id.footer)).getChildCount());
        click("Task");
        assertNotNull(find("New task assigned"));
        assertNull(find("Main Performance"));
        click("Schedule");
        assertNull(find("New task assigned"));
        assertNotNull(find("Main Performance"));
        click("Unread");
        click("Main Performance");
        assertEquals(EventStore.READ, store().crewAlertStatus(DemoPlan.ORIGINAL_EVENT, 300));
        assertNotEquals(EventStore.ACKNOWLEDGED, store().crewAlertStatus(DemoPlan.ORIGINAL_EVENT, 300));
        assertEquals(0, ((ViewGroup) activity.findViewById(R.id.footer)).getChildCount());
        click("View schedule change");
        Bundle state = new Bundle();
        controller.pause().saveInstanceState(state).stop().destroy();
        controller = Robolectric.buildActivity(MainActivity.class).setup(state);
        activity = controller.get();
        assertNotNull(find("Schedule Change"));
        click("Acknowledge");
        assertEquals(EventStore.ACKNOWLEDGED, store().crewAlertStatus(DemoPlan.ORIGINAL_EVENT, 300));
        assertNotNull(find("Alert Details"));
        activity.onBackPressed();
        assertNull(find("Main Performance"));
        click("Weather update");
        click(R.id.back);
        assertNotNull(find("No unread alerts"));
        restart();
        assertEquals(EventStore.ACKNOWLEDGED, store().crewAlertStatus(DemoPlan.ORIGINAL_EVENT, 300));
        assertEquals(EventStore.READ, store().crewAlertStatus(DemoPlan.ORIGINAL_EVENT, 301));
    }

    @Test
    public void rundownScrollsAndCrewContactCopiesToClipboard() {
        signIn();
        click("Rundown");
        ScrollView scroll = activity.findViewById(R.id.scroll);
        scroll.measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(390, View.MeasureSpec.EXACTLY));
        scroll.layout(0, 0, 360, 390);
        assertTrue(scroll.canScrollVertically(1));
        click("19:45  Main Performance");
        click(R.id.back);
        assertNotNull(find("Live Rundown"));
        click("More");
        click("Crew Directory");
        click("Security");
        assertNotNull(find("Nara Putri"));
        click("Copy email");
        var clipboard = activity.getSystemService(ClipboardManager.class);
        assertEquals(EventData.CONTACTS[1].email, clipboard.getPrimaryClip().getItemAt(0).getText());
        activity.onBackPressed();
        assertNotNull(find("Crew Directory"));
    }

    @Test
    public void adminFormCreatesBothAccountTypesAndNewCrewCanSignIn() {
        signIn(LocalAccounts.ADMIN_LOGIN);
        assertNotNull(find("Account management"));
        assertNull(find("Events"));
        click("+  Create account");
        rootField("Full name").setText("Stage Test Crew");
        rootField("Email / login ID").setText("stage-test");
        Spinner division = activity.findViewById(find("Division").getLabelFor());
        for (int option = 0; option < division.getCount(); option++) {
            if ("Stage".equals(division.getItemAtPosition(option))) division.setSelection(option);
        }
        rootField("Password").setText(EventData.PASSWORD);
        rootField("Confirm password").setText("Different");
        click("+  Create account");
        assertNotNull(find("Passwords do not match."));
        rootField("Confirm password").setText(EventData.PASSWORD);
        click("+  Create account");
        assertNotNull(find("Stage Test Crew"));

        click("+  Create account");
        setSpinner("Role", 1);
        rootField("Full name").setText("Test Coordinator");
        rootField("Email / login ID").setText("coordinator-test");
        rootField("Password").setText(EventData.PASSWORD);
        rootField("Confirm password").setText(EventData.PASSWORD);
        click("+  Create account");
        assertNotNull(find("Test Coordinator"));
        click("Profile");
        click("Log out");
        confirmDialog();

        signIn("stage-test");
        assertNotNull(find("Hello, Stage Test Crew!"));
        assertNotNull(find("No assigned events yet"));
        assertNull(find("Account management"));
    }

    private EditText rootField(String caption) {
        return activity.findViewById(find(caption).getLabelFor());
    }

    @Test
    public void coordinatorAndCrewCompleteTheDemoThroughTheUi() {
        signIn(PlanData.COORDINATOR_EMAIL);
        assertNotNull(find("Your command center."));
        click("Events");
        click("2027-05-15 · Draft\nMain Stage\n0/3 crew");
        click("Crew requirements and roster");
        click("Edit Stage requirement");
        dialogField("Required capacity").setText("0");
        confirmDialog();
        assertNotNull(find(dialogRoot(), "Crew capacity must be a positive whole number."));
        dialogField("Required capacity").setText("3");
        confirmDialog();

        click("Evaluate Stage crew");
        click("Show filters");
        setSpinner("Filter by division", 1);
        Spinner skill = activity.findViewById(find("Filter by skill").getLabelFor());
        for (int option = 0; option < skill.getCount(); option++) {
            if (PlanData.STAGE_SKILL.equals(skill.getItemAtPosition(option))) skill.setSelection(option);
        }
        assertNotNull(find("Nadia Rahma"));
        click("Nadia Rahma");
        assertTrue(((TextView) dialogRoot().findViewById(android.R.id.message)).getText()
                .toString().startsWith("Unavailable"));
        assertFalse(latestDialog().getButton(AlertDialog.BUTTON_POSITIVE) != null
                && latestDialog().getButton(AlertDialog.BUTTON_POSITIVE).isShown());
        latestDialog().dismiss();
        click("Raka Pratama");
        assertTrue(((TextView) dialogRoot().findViewById(android.R.id.message)).getText()
                .toString().startsWith("Schedule conflict"));
        latestDialog().dismiss();
        for (String candidate : new String[]{"Alya Maesaroh", "Maya Anggraini", "Faris Wijaya"}) {
            click(candidate);
            confirmDialog();
        }
        assertNotNull(find("3 selected · 3 positions available"));
        click("Confirm crew roster");
        confirmDialog();
        assertNotNull(find("3 of 3 assigned · Stage setup"));

        activity.onBackPressed();
        click("Task assignments");
        click("Create task");
        dialogField("Task title").setText("Verify stage marks");
        dialogField("Instructions").setText("Place three markers.");
        Spinner assignee = dialogRoot().findViewById(find(dialogRoot(), "Assigned crew").getLabelFor());
        assignee.setSelection(1);
        confirmDialog();
        assertNotNull(find("Verify stage marks"));

        activity.onBackPressed();
        click("Publish event");
        confirmDialog();
        click("Rundown management");
        click("19:30  Main Performance");
        dialogField("Time (HH:mm)").setText("19:45");
        dialogField("Reason for a time or location change").setText("Performer delayed.");
        findFirst(dialogRoot(), CheckBox.class).setChecked(true);
        confirmDialog();
        assertNotNull(find("19:45  Main Performance"));

        activity.onBackPressed();
        activity.onBackPressed();
        activity.onBackPressed();
        assertNotNull(find("Your command center."));
        click("More");
        click("Log out");
        confirmDialog();
        signIn();
        click("Switch event");
        click("2027-05-15 · 16:00–23:00 · Published\nMain Stage");
        assertNotNull(find("0/1"));
        click("Tasks");
        click("Verify stage marks");
        click("Mark as completed");
        assertNotNull(find("Completed"));
        click(R.id.back);
        click("Alerts");
        click("Main Performance");
        click("Acknowledge");
        activity.onBackPressed();
        click("More");
        click("Profile");
        click("Log out");
        confirmDialog();

        signIn(PlanData.COORDINATOR_EMAIL);
        click("More");
        click("Crew Monitoring");
        click("2027-05-15 · Published\nMain Stage");
        assertNotNull(find("3 assigned crew · 1 of 1 tasks completed"));
        assertNotNull(find("Schedule · High\n1 of 3 acknowledged"));
        restart();
        click("More");
        click("Crew Monitoring");
        click("2027-05-15 · Published\nMain Stage");
        assertNotNull(find("3 assigned crew · 1 of 1 tasks completed"));
        activity.onBackPressed();
        activity.onBackPressed();
        click("Reset Demo Data");
        confirmDialog();
        click("Crew");
        click("2027-05-15 · Draft\nMain Stage");
        assertNotNull(find("0 of 3 assigned · Stage setup"));
    }

    private void setSpinner(String caption, int position) {
        Spinner spinner = activity.findViewById(find(caption).getLabelFor());
        spinner.setSelection(position);
    }

    private AlertDialog latestDialog() { return ShadowAlertDialog.getLatestAlertDialog(); }

    private View dialogRoot() { return latestDialog().getWindow().getDecorView(); }

    private EditText dialogField(String caption) {
        View label = find(dialogRoot(), caption);
        assertNotNull(caption, label);
        return dialogRoot().findViewById(label.getLabelFor());
    }

    private void confirmDialog() {
        latestDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private <T extends View> T findFirst(View view, Class<T> kind) {
        if (kind.isInstance(view)) return kind.cast(view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) {
                T match = findFirst(group.getChildAt(index), kind);
                if (match != null) return match;
            }
        }
        return null;
    }

    private void signIn() {
        signIn(EventData.CREW_ID);
    }

    private void signIn(String account) {
        ((EditText) activity.findViewById(R.id.login_id)).setText(account);
        ((EditText) activity.findViewById(R.id.password)).setText(EventData.PASSWORD);
        click(R.id.sign_in);
        assertTrue(store().signedIn());
    }

    private EventStore store() {
        Context context = RuntimeEnvironment.getApplication();
        return new EventStore(context.getSharedPreferences("eventflow", Context.MODE_PRIVATE));
    }

    private void restart() {
        stop();
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        activity = controller.get();
    }

    private void click(int id) {
        assertTrue(activity.findViewById(id).performClick());
    }

    private void click(String value) {
        View view = find(value);
        assertNotNull(value, view);
        while (!view.isClickable() && view.getParent() instanceof View) {
            view = (View) view.getParent();
        }
        assertTrue(value, view.performClick());
    }

    private View find(String value) {
        return find(activity.findViewById(R.id.root), value);
    }

    private View find(View view, String value) {
        if (value.contentEquals(view.getContentDescription() == null ? "" : view.getContentDescription())
                || view instanceof TextView && value.contentEquals(((TextView) view).getText())) {
            return view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View match = find(group.getChildAt(i), value);
                if (match != null) return match;
            }
        }
        return null;
    }
}
