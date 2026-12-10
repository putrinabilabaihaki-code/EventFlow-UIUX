package com.eventflow.app;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Map;

import static com.eventflow.app.EventStore.*;
import static com.eventflow.app.PlanData.*;

final class DemoPlan {
    static final int ORIGINAL_EVENT = 1;
    static final int PLANNING_EVENT = 2;
    private static final int OVERLAP_EVENT = 3;
    private static final long SAMPLE_TIME = 1778863500000L;

    static JSONObject seed(SharedPreferences legacy) {
        Map<String, ?> old = legacy == null ? java.util.Collections.emptyMap() : legacy.getAll();
        JSONArray events = new JSONArray()
                .put(eventRow(ORIGINAL_EVENT, EventData.EVENT, "Original crew demo and wristband distribution.",
                        "2026-05-15", "16:00", "23:59", EventData.MAIN_STAGE, EventStatus.PUBLISHED))
                .put(eventRow(PLANNING_EVENT, EventData.EVENT, "Planning edition for the coordinator demo.",
                        DEMO_DATE, "16:00", "23:00", EventData.MAIN_STAGE, EventStatus.DRAFT))
                .put(eventRow(OVERLAP_EVENT, "Media Night Rehearsal", "An existing crew commitment.",
                        DEMO_DATE, "18:00", "21:00", "Studio B", EventStatus.PUBLISHED));
        JSONArray requirements = new JSONArray()
                .put(requirementRow(ORIGINAL_EVENT, "Stage", 3, STAGE_SKILL))
                .put(requirementRow(PLANNING_EVENT, "Stage", 3, STAGE_SKILL))
                .put(requirementRow(OVERLAP_EVENT, "Stage", 1, STAGE_SKILL));
        JSONArray assignments = new JSONArray()
                .put(assignmentRow(ORIGINAL_EVENT, EventData.CREW_ID, "Stage"))
                .put(assignmentRow(OVERLAP_EVENT, "EF-028", "Stage"));
        JSONArray tasks = new JSONArray();
        for (int index = 0; index < EventData.TASKS.length; index++) {
            EventData.Task task = EventData.TASKS[index];
            boolean done = flag(old, "task" + index, task.initiallyDone);
            tasks.put(taskRow(100 + index, ORIGINAL_EVENT, task.title, task.instructions,
                    EventData.CREW_ID, "Stage", task.time, task.location, Priority.Normal,
                    done ? TaskStatus.COMPLETED : TaskStatus.PENDING));
        }
        JSONArray rundown = new JSONArray();
        for (int index = 0; index < EventData.RUNDOWN.length; index++) {
            String[] entry = EventData.RUNDOWN[index];
            boolean changed = entry[1].equals("Main Performance");
            rundown.put(rundownRow(200 + index, ORIGINAL_EVENT, entry[1], entry[0], entry[2],
                    changed ? EventData.OLD_TIME : "", changed ? EventData.REASON : "", changed ? 300 : 0));
        }
        rundown.put(rundownRow(220, PLANNING_EVENT, "Main Performance", EventData.OLD_TIME,
                EventData.MAIN_STAGE, "", "", 0));
        JSONArray alerts = new JSONArray();
        for (int index = 0; index < EventData.ALERTS.length; index++) {
            EventData.Alert alert = EventData.ALERTS[index];
            boolean read = flag(old, "read" + index, index >= 2);
            boolean acknowledged = flag(old, "ack" + index, flag(old, "read" + index, false));
            int status = acknowledged ? ACKNOWLEDGED : read ? READ : UNREAD;
            boolean schedule = index == 0;
            alerts.put(alertRow(300 + index, ORIGINAL_EVENT, alert.type, alert.title, alert.information,
                    alert.preview, schedule ? Priority.High : Priority.Normal,
                    SAMPLE_TIME - index * 1800000L, schedule ? 203 : 0,
                    schedule ? EventData.OLD_TIME : "", schedule ? EventData.NEW_TIME : "",
                    schedule ? EventData.MAIN_STAGE : "", schedule ? EventData.REASON : "",
                    object(EventData.CREW_ID, status)));
        }
        return object("schema", 1, "next", 1000, "events", events, "requirements", requirements,
                "assignments", assignments, "tasks", tasks, "rundown", rundown, "alerts", alerts);
    }

    private static boolean flag(Map<String, ?> values, String key, boolean fallback) {
        Object value = values.get(key);
        return value instanceof Boolean ? (Boolean) value : fallback;
    }

    private DemoPlan() {}
}
