package com.eventflow.app;

import android.content.SharedPreferences;

final class EventStore {
    private final SharedPreferences prefs;

    EventStore(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    boolean signedIn() {
        return prefs.getBoolean("login", false);
    }

    void setSignedIn(boolean signedIn) {
        prefs.edit().putBoolean("login", signedIn).apply();
    }

    boolean done(int index) {
        return prefs.getBoolean("task" + index, EventData.TASKS[index].initiallyDone);
    }

    void setDone(int index, boolean done) {
        prefs.edit().putBoolean("task" + index, done).apply();
    }

    int completed() {
        int total = 0;
        for (int index = 0; index < EventData.TASKS.length; index++) {
            if (done(index)) total++;
        }
        return total;
    }

    boolean read(int index) {
        return prefs.getBoolean("read" + index, index >= 2);
    }

    void markOpened(int index) {
        migrateAcknowledgment(index);
        prefs.edit().putBoolean("read" + index, true).apply();
    }

    boolean acknowledged(int index) {
        migrateAcknowledgment(index);
        return prefs.getBoolean("ack" + index, false);
    }

    void acknowledge(int index) {
        prefs.edit().putBoolean("read" + index, true).putBoolean("ack" + index, true).apply();
    }

    private void migrateAcknowledgment(int index) {
        String key = "ack" + index;
        if (!prefs.contains(key)) {
            // The original prototype only persisted read=true when acknowledged.
            boolean wasAcknowledged = prefs.getBoolean("read" + index, false);
            prefs.edit().putBoolean(key, wasAcknowledged).apply();
        }
    }

    int unread() {
        int total = 0;
        for (int index = 0; index < EventData.ALERTS.length; index++) {
            if (!read(index)) total++;
        }
        return total;
    }
}
