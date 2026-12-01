package com.eventflow.app;

final class EventData {
    static final String EMAIL = "alya@eventflow.example";
    static final String CREW_ID = "EF-024";
    static final String PASSWORD = "EventFlow24";
    static final String EVENT = "Campus Arts Festival";
    static final String OLD_TIME = "19:30";
    static final String NEW_TIME = "19:45";
    static final String CHANGE = "+15min";
    static final String MAIN_STAGE = "Main Stage";
    static final String REASON = "The performer is running behind schedule.";
    static final String AFFECTED = "Stage Crew, Security";

    static final class Alert {
        final String title, preview, age, type, information, crew;
        final int icon;

        Alert(String title, String preview, String age, String type, String information,
              String crew, int icon) {
            this.title = title;
            this.preview = preview;
            this.age = age;
            this.type = type;
            this.information = information;
            this.crew = crew;
            this.icon = icon;
        }
    }

    static final Alert[] ALERTS = {
        new Alert("Main Performance", "moved to " + NEW_TIME, "10 min ago", "Schedule",
                REASON, AFFECTED, R.drawable.ic_bell),
        new Alert("Weather update", "Possible rain at 21:00", "30 min ago", "Weather",
                "Move spare radios and sign-in sheets under the Gate A canopy by 20:45.",
                "Event Operations, Guest Services", R.drawable.ic_weather),
        new Alert("Security briefing", "Backstage area", "1 hr ago", "Security",
                "Use the east corridor for backstage access. Check crew passes at the stage door.",
                "Security", R.drawable.ic_shield),
        new Alert("New task assigned", "Distribute wristbands", "2 hr ago", "Task",
                "Pick up the wristband box from Mika at Gate A before gates open.",
                "Stage Crew", R.drawable.ic_tasks)
    };

    static final class Task {
        final String title, time, location, instructions;
        final boolean initiallyDone;

        Task(String title, String time, String location, String instructions, boolean initiallyDone) {
            this.title = title;
            this.time = time;
            this.location = location;
            this.instructions = instructions;
            this.initiallyDone = initiallyDone;
        }
    }

    static final Task[] TASKS = {
        new Task("Distribute wristbands", "17:50", "Gate A",
                "Collect the box from Mika. Give one blue wristband to each checked-in guest.", false),
        new Task("Check backstage access", "18:20", "East corridor",
                "Test the pass scanner with Nara and confirm the corridor is clear.", false),
        new Task("Assist stage setup", "19:25", MAIN_STAGE,
                "Set two microphone stands and mark the stage positions with tape.", false),
        new Task("Attend crew briefing", "17:00", "Crew tent",
                "Check in with Rafi and confirm your radio channel and call sign.", true),
        new Task("Inventory stage equipment", "16:00", "Stage store",
                "Count stands, cables, and spare microphones against the equipment sheet.", true),
        new Task("Label radio chargers", "16:10", "Crew tent",
                "Label the chargers with the radio numbers and leave one spare slot.", true),
        new Task("Walk the load-in route", "16:15", "West entrance",
                "Clear the ramp and confirm the cart route with Event Operations.", true),
        new Task("Place directional signs", "16:25", "East corridor",
                "Place the staff-only signs at both corridor entrances.", true),
        new Task("Tape cable runs", "16:35", MAIN_STAGE,
                "Secure the audio cables along the stage edge and check the crossing covers.", true),
        new Task("Collect production passes", "16:45", "Crew tent",
                "Count the passes and put the extras in the labeled pouch.", true),
        new Task("Confirm soundcheck cue", "16:55", MAIN_STAGE,
                "Confirm the cue order with the audio technician over radio channel 2.", true),
        new Task("Return stage radios", "22:30", "Crew tent",
                "Return the radios to their labeled chargers and report any faults to Rafi.", false)
    };

    static final class Contact {
        final String team, name, role, initials, email, phone, location;
        final int channel, members;

        Contact(String team, String name, String role, String initials, String email,
                String phone, String location, int channel, int members) {
            this.team = team;
            this.name = name;
            this.role = role;
            this.initials = initials;
            this.email = email;
            this.phone = phone;
            this.location = location;
            this.channel = channel;
            this.members = members;
        }
    }

    static final Contact[] CONTACTS = {
        new Contact("Stage Crew", "Rafi Pratama", "Stage manager", "RP",
                "rafi@eventflow.example", "+1 202 555 0101", MAIN_STAGE, 2, 8),
        new Contact("Security", "Nara Putri", "Security lead", "NP",
                "nara@eventflow.example", "+1 202 555 0102", "East corridor", 3, 6),
        new Contact("Event Operations", "Dimas Surya", "Operations coordinator", "DS",
                "dimas@eventflow.example", "+1 202 555 0103", "Crew tent", 1, 5),
        new Contact("Guest Services", "Mika Dewi", "Front-of-house lead", "MD",
                "mika@eventflow.example", "+1 202 555 0104", "Gate A", 4, 5)
    };

    static final String[][] RUNDOWN = {
        {"17:00", "Crew briefing", "Crew tent"},
        {"18:00", "Gates open", "Gate A"},
        {"18:30", "Opening act", MAIN_STAGE},
        {NEW_TIME, "Main Performance", MAIN_STAGE},
        {"21:00", "Closing performance", MAIN_STAGE},
        {"22:00", "Event closing", "Festival grounds"},
        {"22:30", "Equipment clearance", "West entrance"},
        {"23:00", "Crew debrief", "Crew tent"}
    };

    private EventData() {}
}
