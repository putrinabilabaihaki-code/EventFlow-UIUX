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
import android.widget.EditText;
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
    private EventStore store;

    @Before
    public void start() {
        Context context = RuntimeEnvironment.getApplication();
        var preferences = context.getSharedPreferences("eventflow", Context.MODE_PRIVATE);
        preferences.edit().clear().commit();
        store = new EventStore(preferences);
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
        assertFalse(store.signedIn());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.login_error).getVisibility());

        signIn();
        restart();
        assertTrue(store.signedIn());
        assertNotNull(find("8/12"));
        click("Alya Putri, Profile");
        click("Log out");
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertFalse(store.signedIn());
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
        assertFalse(store.done(0));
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
        assertTrue(store.read(0));
        assertFalse(store.acknowledged(0));
        assertEquals(0, ((ViewGroup) activity.findViewById(R.id.footer)).getChildCount());
        click("View schedule change");
        Bundle state = new Bundle();
        controller.pause().saveInstanceState(state).stop().destroy();
        controller = Robolectric.buildActivity(MainActivity.class).setup(state);
        activity = controller.get();
        assertNotNull(find("Schedule Change"));
        click("Acknowledge");
        assertTrue(store.acknowledged(0));
        assertNotNull(find("Alert Details"));
        activity.onBackPressed();
        assertNull(find("Main Performance"));
        click("Weather update");
        click(R.id.back);
        assertNotNull(find("No unread alerts"));
        restart();
        assertTrue(store.acknowledged(0));
        assertEquals(0, store.unread());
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

    private void signIn() {
        ((EditText) activity.findViewById(R.id.login_id)).setText(EventData.CREW_ID);
        ((EditText) activity.findViewById(R.id.password)).setText(EventData.PASSWORD);
        click(R.id.sign_in);
        assertTrue(store.signedIn());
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
