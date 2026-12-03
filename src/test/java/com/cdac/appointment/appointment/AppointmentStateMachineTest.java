package com.cdac.appointment.appointment;

import com.cdac.appointment.appointment.AppointmentStateMachine.Refusal;
import com.cdac.appointment.security.Role;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static com.cdac.appointment.appointment.AppointmentStatus.BOOKED;
import static com.cdac.appointment.appointment.AppointmentStatus.CANCELLED;
import static com.cdac.appointment.appointment.AppointmentStatus.CHECKED_IN;
import static com.cdac.appointment.appointment.AppointmentStatus.COMPLETED;
import static com.cdac.appointment.appointment.AppointmentStatus.CONFIRMED;
import static com.cdac.appointment.appointment.AppointmentStatus.NO_SHOW;
import static org.assertj.core.api.Assertions.assertThat;

/** The lifecycle rules of SRS 9.2 and FR-APT-5, 6, 7. */
class AppointmentStateMachineTest {

    private static final Instant START = Instant.parse("2026-12-07T04:00:00Z");

    private static Optional<Refusal> check(AppointmentStatus from, AppointmentStatus to, Role actor, Duration beforeStart) {
        return AppointmentStateMachine.check(from, to, actor, START, START.minus(beforeStart));
    }

    @Test
    void happyPath() {
        assertThat(check(BOOKED, CONFIRMED, Role.RECEPTIONIST, Duration.ofDays(1))).isEmpty();
        assertThat(check(CONFIRMED, CHECKED_IN, Role.RECEPTIONIST, Duration.ofMinutes(30))).isEmpty();
        assertThat(check(CHECKED_IN, COMPLETED, Role.DOCTOR, Duration.ofMinutes(-20))).isEmpty();
    }

    @Test
    void checkInOpensSixtyMinutesBeforeStart() {
        assertThat(check(BOOKED, CHECKED_IN, Role.DOCTOR, Duration.ofMinutes(61))).get()
                .extracting(Refusal::status).isEqualTo(409);
        assertThat(check(BOOKED, CHECKED_IN, Role.DOCTOR, Duration.ofMinutes(60))).isEmpty();
    }

    @Test
    void onlyTheDoctorCompletes() {
        assertThat(check(CHECKED_IN, COMPLETED, Role.RECEPTIONIST, Duration.ZERO)).get()
                .extracting(Refusal::status).isEqualTo(403);
        assertThat(check(CHECKED_IN, COMPLETED, Role.ADMIN, Duration.ZERO)).get()
                .extracting(Refusal::status).isEqualTo(403);
        assertThat(check(BOOKED, COMPLETED, Role.DOCTOR, Duration.ZERO)).get()
                .extracting(Refusal::status).isEqualTo(409);
    }

    @Test
    void noShowOnlyAfterTheStart() {
        assertThat(check(BOOKED, NO_SHOW, Role.RECEPTIONIST, Duration.ofMinutes(1))).isPresent();
        assertThat(check(BOOKED, NO_SHOW, Role.RECEPTIONIST, Duration.ofMinutes(-1))).isEmpty();
        assertThat(check(CHECKED_IN, NO_SHOW, Role.RECEPTIONIST, Duration.ofMinutes(-1))).isPresent();
    }

    @Test
    void patientsCancelOnlyUpToTwoHoursBefore() {
        assertThat(check(BOOKED, CANCELLED, Role.PATIENT, Duration.ofHours(3))).isEmpty();
        assertThat(check(BOOKED, CANCELLED, Role.PATIENT, Duration.ofMinutes(119))).get()
                .extracting(Refusal::status).isEqualTo(409);
        // staff may cancel any active appointment, even late
        assertThat(check(CONFIRMED, CANCELLED, Role.RECEPTIONIST, Duration.ofMinutes(5))).isEmpty();
    }

    @Test
    void terminalStatesCannotChange() {
        for (AppointmentStatus to : AppointmentStatus.values()) {
            assertThat(check(COMPLETED, to, Role.ADMIN, Duration.ZERO)).isPresent();
            assertThat(check(CANCELLED, to, Role.ADMIN, Duration.ZERO)).isPresent();
            assertThat(check(NO_SHOW, to, Role.ADMIN, Duration.ZERO)).isPresent();
        }
    }

    @Test
    void patientsCannotDriveTheVisit() {
        assertThat(check(BOOKED, CONFIRMED, Role.PATIENT, Duration.ofDays(1))).get()
                .extracting(Refusal::status).isEqualTo(403);
        assertThat(check(BOOKED, CHECKED_IN, Role.PATIENT, Duration.ofMinutes(10))).get()
                .extracting(Refusal::status).isEqualTo(403);
    }

    @Test
    void rescheduleFollowsTheTwoHourRuleForPatients() {
        Instant now = START.minus(Duration.ofHours(1));
        assertThat(AppointmentStateMachine.canReschedule(BOOKED, Role.PATIENT, START, now)).isPresent();
        assertThat(AppointmentStateMachine.canReschedule(BOOKED, Role.RECEPTIONIST, START, now)).isEmpty();
        assertThat(AppointmentStateMachine.canReschedule(CHECKED_IN, Role.ADMIN, START, now)).isPresent();
    }

    @Test
    void allowedActionsForAPatientTheDayBefore() {
        assertThat(AppointmentStateMachine.allowedActions(BOOKED, Role.PATIENT, START, START.minus(Duration.ofDays(1))))
                .containsExactly("CANCEL", "RESCHEDULE");
    }
}
