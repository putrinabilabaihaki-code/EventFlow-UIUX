package com.eventflow.app;

import java.util.Arrays;
import java.util.List;

final class PlanData {
    static final String COORDINATOR_EMAIL = "coordinator@eventflow.example";
    static final String DEMO_DATE = "2027-05-15";
    static final String STAGE_SKILL = "Stage setup";
    static final List<String> DIVISIONS = Arrays.asList(
            "Stage", "Logistics", "Security", "Registration", "Technical / Audio Visual",
            "Documentation", "General Operations");

    enum Role { CREW, COORDINATOR, ADMIN }

    enum EventStatus {
        DRAFT("Draft"), PUBLISHED("Published"), IN_PROGRESS("In Progress"), COMPLETED("Completed");

        final String label;

        EventStatus(String label) { this.label = label; }
    }

    enum TaskStatus {
        PENDING("Pending"), IN_PROGRESS("In Progress"), COMPLETED("Completed");

        final String label;

        TaskStatus(String label) { this.label = label; }
    }

    enum Priority { Normal, High, Urgent }

    enum Eligibility {
        ELIGIBLE("Eligible"), NOT_SELECTED("Eligible but not selected"),
        ASSIGNED("Already assigned"), UNAVAILABLE("Unavailable"), CONFLICT("Schedule conflict"),
        SKILL("Missing required skill"), DIVISION("Division mismatch"), INACTIVE("Inactive");

        final String label;

        Eligibility(String label) { this.label = label; }
    }

    record Decision(Eligibility status, String reason) {
        boolean selectable() { return status == Eligibility.ELIGIBLE; }
    }

    record Event(int id, String name, String description, String date, String start,
                 String end, String venue, EventStatus status) {
        boolean visibleToCrew() { return status != EventStatus.DRAFT; }
    }

    record Requirement(String division, int capacity, String skill) {}

    record Availability(String date, String start, String end) {
        boolean covers(Event event) {
            return (date.isEmpty() || date.equals(event.date()))
                    && start.compareTo(event.start()) <= 0 && end.compareTo(event.end()) >= 0;
        }

        String summary() {
            return (date.isEmpty() ? "Daily" : date) + " · " + start + "–" + end;
        }
    }

    record Member(String id, String name, String email, String division, List<String> skills,
                  Availability availability, String phone, boolean active) {
        boolean hasSkill(String skill) {
            return skill.isEmpty() || skills.stream().anyMatch(skill::equalsIgnoreCase);
        }
    }

    record Assignment(String crewId, String division) {}

    record Task(int id, int eventId, String title, String description, String crewId,
                String division, String deadline, String location, Priority priority,
                TaskStatus status) {}

    record Rundown(int id, int eventId, String title, String time, String location,
                   String previousTime, String reason, int alertId) {
        boolean changed() { return !previousTime.isEmpty(); }
    }

    record Alert(int id, int eventId, String category, String title, String message, String preview,
                 Priority priority, long createdAt, int rundownId, String oldTime, String newTime,
                 String location, String reason) {}

    static final List<Member> MEMBERS = Arrays.asList(
            member("024", "Alya Maesaroh", "alya", 0, "", "08:00", "23:59", true,
                    STAGE_SKILL, "Cue coordination"),
            member("025", "Maya Anggraini", "maya", 0, "", "08:00", "23:59", true,
                    STAGE_SKILL, "Props handling"),
            member("026", "Faris Wijaya", "faris", 0, "", "10:00", "23:59", true,
                    STAGE_SKILL, "Cue coordination"),
            member("027", "Nadia Rahma", "nadia", 0, DEMO_DATE, "08:00", "17:00", true,
                    STAGE_SKILL),
            member("028", "Raka Pratama", "raka", 0, "", "07:00", "23:59", true,
                    STAGE_SKILL, "Props handling"),
            member("029", "Kirana Putri", "kirana", 0, "", "08:00", "23:59", true,
                    "Cue coordination"),
            member("030", "Yusuf Aditya", "yusuf", 0, "", "08:00", "23:59", false,
                    STAGE_SKILL),
            member("031", "Rafi Pratama", "rafi", 0, "", "08:00", "23:59", true,
                    STAGE_SKILL, "Stage management"),
            member("032", "Bagas Setiawan", "bagas", 1, "", "08:00", "23:59", true,
                    "Inventory", "Load-in"),
            member("033", "Laras Dewi", "laras", 1, "", "11:00", "22:00", true,
                    "Inventory", "Transport"),
            member("034", "Nara Putri", "nara", 2, "", "09:00", "23:59", true,
                    "Access control", "First aid"),
            member("035", "Rizky Saputra", "rizky", 2, "", "15:00", "23:59", true,
                    "Access control", "Crowd management"),
            member("036", "Mika Dewi", "mika", 3, "", "09:00", "23:59", true,
                    "Guest check-in", "Ticketing"),
            member("037", "Sinta Kusuma", "sinta", 3, "", "09:00", "21:00", true,
                    "Guest check-in", "Guest support"),
            member("038", "Arif Wibowo", "arif", 4, "", "08:00", "23:59", true,
                    "Sound mixing", "Lighting"),
            member("039", "Wulan Sari", "wulan", 4, "", "08:00", "23:59", true,
                    "Lighting", "Projection"),
            member("040", "Intan Lestari", "intan", 5, "", "10:00", "23:59", true,
                    "Photography", "Video"),
            member("041", "Fajar Nugraha", "fajar", 5, "", "09:00", "22:00", true,
                    "Video", "Editing"),
            member("042", "Dimas Surya", "dimas", 6, "", "08:00", "23:59", true,
                    "Radio coordination", "First aid"),
            member("043", "Amelia Zahra", "amelia", 6, "", "12:00", "23:59", true,
                    "First aid", "Guest support")
    );

    static Member member(String id) {
        for (Member member : MEMBERS) {
            if (member.id().equals(id)) return member;
        }
        return null;
    }

    private static Member member(String number, String name, String email, int division,
                                 String date, String start, String end, boolean active,
                                 String... skills) {
        return new Member("EF-" + number, name, email + "@eventflow.example",
                DIVISIONS.get(division), Arrays.asList(skills), new Availability(date, start, end),
                "+1 202 555 01" + number.substring(1), active);
    }

    private PlanData() {}
}
