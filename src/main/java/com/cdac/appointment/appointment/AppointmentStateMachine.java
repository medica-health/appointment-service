package com.cdac.appointment.appointment;

import com.cdac.appointment.security.Role;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

import static com.cdac.appointment.appointment.AppointmentStatus.BOOKED;
import static com.cdac.appointment.appointment.AppointmentStatus.CANCELLED;
import static com.cdac.appointment.appointment.AppointmentStatus.CHECKED_IN;
import static com.cdac.appointment.appointment.AppointmentStatus.COMPLETED;
import static com.cdac.appointment.appointment.AppointmentStatus.CONFIRMED;
import static com.cdac.appointment.appointment.AppointmentStatus.NO_SHOW;

/**
 * The appointment status lifecycle (SRS 9.2, FR-APT-5, 6, 7). Pure: no I/O, unit tested in
 * {@code AppointmentStateMachineTest}. Record-level access (own appointment, assigned doctor) is
 * checked by the caller <i>before</i> this; here {@code actor} is already allowed to see the appointment.
 *
 * <pre>
 *   BOOKED ──► CONFIRMED ──► CHECKED_IN ──► COMPLETED
 *     │            │
 *     ├────────────┴──► CANCELLED   (patient: up to 2 h before start; staff: any time)
 *     └────────────┴──► NO_SHOW     (staff, only after the start time)
 * </pre>
 * Staff = the appointment's doctor, a receptionist assigned to that doctor, or an admin.
 * Check-in opens 60 minutes before the start; only the doctor may mark COMPLETED.
 * Any other change is refused with 409.
 */
public final class AppointmentStateMachine {

    public static final Duration PATIENT_CHANGE_CUTOFF = Duration.ofHours(2);
    public static final Duration CHECK_IN_WINDOW = Duration.ofMinutes(60);

    private static final Set<AppointmentStatus> FROM_ACTIVE_PRE_VISIT = EnumSet.of(BOOKED, CONFIRMED);

    private AppointmentStateMachine() {
    }

    /**
     * Why {@code actor} may not move {@code from} → {@code to} at {@code now}, or empty if allowed.
     * The message is returned to the client as the 409 (or 403) message.
     */
    public static Optional<Refusal> check(AppointmentStatus from, AppointmentStatus to, Role actor,
                                          Instant startAt, Instant now) {
        boolean staff = actor != Role.PATIENT;
        return switch (to) {
            case CONFIRMED -> !staff ? forbidden("Only staff can confirm an appointment")
                    : from != BOOKED ? conflict(from, to) : allowed();
            case CHECKED_IN -> !staff ? forbidden("Only staff can check a patient in")
                    : !FROM_ACTIVE_PRE_VISIT.contains(from) ? conflict(from, to)
                    : now.isBefore(startAt.minus(CHECK_IN_WINDOW))
                            ? conflict("Check-in opens 60 minutes before the appointment") : allowed();
            case COMPLETED -> actor != Role.DOCTOR ? forbidden("Only the doctor can complete an appointment")
                    : from != CHECKED_IN ? conflict(from, to) : allowed();
            case NO_SHOW -> !staff ? forbidden("Only staff can mark a no-show")
                    : !FROM_ACTIVE_PRE_VISIT.contains(from) ? conflict(from, to)
                    : now.isBefore(startAt) ? conflict("A no-show can only be marked after the start time") : allowed();
            case CANCELLED -> !FROM_ACTIVE_PRE_VISIT.contains(from) ? conflict(from, to)
                    : !staff && now.isAfter(startAt.minus(PATIENT_CHANGE_CUTOFF))
                            ? conflict("Appointments can only be cancelled up to 2 hours before the start")
                    : allowed();
            case BOOKED -> conflict(from, to);    // only a reschedule sets BOOKED again, see canReschedule
        };
    }

    /** Reschedule (SRS 8.6): only active pre-visit appointments; patients up to 2 h before the start. */
    public static Optional<Refusal> canReschedule(AppointmentStatus from, Role actor, Instant startAt, Instant now) {
        if (!FROM_ACTIVE_PRE_VISIT.contains(from)) {
            return conflict("Only booked or confirmed appointments can be rescheduled");
        }
        if (actor == Role.PATIENT && now.isAfter(startAt.minus(PATIENT_CHANGE_CUTOFF))) {
            return conflict("Appointments can only be rescheduled up to 2 hours before the start");
        }
        return allowed();
    }

    /** The actions the client may offer for this appointment (FR-APT-8: "each item carries its allowed actions"). */
    public static Set<String> allowedActions(AppointmentStatus status, Role actor, Instant startAt, Instant now) {
        Set<String> actions = new java.util.LinkedHashSet<>();
        for (AppointmentStatus to : AppointmentStatus.values()) {
            if (to != status && check(status, to, actor, startAt, now).isEmpty()) {
                actions.add(switch (to) {
                    case CONFIRMED -> "CONFIRM";
                    case CHECKED_IN -> "CHECK_IN";
                    case COMPLETED -> "COMPLETE";
                    case NO_SHOW -> "MARK_NO_SHOW";
                    case CANCELLED -> "CANCEL";
                    case BOOKED -> "BOOK";
                });
            }
        }
        if (canReschedule(status, actor, startAt, now).isEmpty()) {
            actions.add("RESCHEDULE");
        }
        return actions;
    }

    private static Optional<Refusal> allowed() {
        return Optional.empty();
    }

    private static Optional<Refusal> conflict(String message) {
        return Optional.of(new Refusal(409, message));
    }

    private static Optional<Refusal> conflict(AppointmentStatus from, AppointmentStatus to) {
        return conflict("Cannot change an appointment from " + from + " to " + to);
    }

    private static Optional<Refusal> forbidden(String message) {
        return Optional.of(new Refusal(403, message));
    }

    /** A refused change: HTTP status (403 or 409) and message. */
    public record Refusal(int status, String message) {
    }
}
