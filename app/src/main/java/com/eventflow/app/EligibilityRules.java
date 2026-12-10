package com.eventflow.app;

import java.util.List;

import static com.eventflow.app.PlanData.*;

final class EligibilityRules {
    static Decision evaluate(Event event, Requirement requirement, Member member,
                             boolean alreadyAssigned, List<Event> otherEvents, int filled) {
        if (alreadyAssigned) return new Decision(Eligibility.ASSIGNED, "Already on this event’s roster.");
        if (!member.active()) return new Decision(Eligibility.INACTIVE, "This crew profile is inactive.");
        if (!member.division().equals(requirement.division())) {
            return new Decision(Eligibility.DIVISION,
                    "Requires " + requirement.division() + "; this member is in " + member.division() + ".");
        }
        if (!member.hasSkill(requirement.skill())) {
            return new Decision(Eligibility.SKILL, "Required skill: " + requirement.skill() + ".");
        }
        if (!member.availability().covers(event)) {
            return new Decision(Eligibility.UNAVAILABLE,
                    "Available " + member.availability().summary() + "; event needs "
                            + event.date() + " · " + event.start() + "–" + event.end() + ".");
        }
        for (Event other : otherEvents) {
            if (overlaps(event, other)) {
                return new Decision(Eligibility.CONFLICT, "Assigned to " + other.name() + " ("
                        + other.start() + "–" + other.end() + ") on the same date.");
            }
        }
        if (filled >= requirement.capacity()) {
            return new Decision(Eligibility.NOT_SELECTED,
                    "Matches division, skill, and availability; all positions are filled.");
        }
        return new Decision(Eligibility.ELIGIBLE,
                "Division and required skills match; available throughout with no schedule conflict.");
    }

    // Half-open intervals let a shift end when the next one begins.
    static boolean overlaps(Event first, Event second) {
        return first.date().equals(second.date()) && first.start().compareTo(second.end()) < 0
                && second.start().compareTo(first.end()) < 0;
    }

    private EligibilityRules() {}
}
