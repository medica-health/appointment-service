package com.cdac.appointment.appointment;

import com.cdac.appointment.appointment.AppointmentDtos.AppointmentQuery;
import com.cdac.appointment.appointment.AppointmentDtos.AppointmentResponse;
import com.cdac.appointment.appointment.AppointmentDtos.BookRequest;
import com.cdac.appointment.appointment.AppointmentDtos.CancelRequest;
import com.cdac.appointment.appointment.AppointmentDtos.RescheduleRequest;
import com.cdac.appointment.appointment.AppointmentDtos.StatusChangeRequest;
import com.cdac.appointment.audit.AuditService;
import com.cdac.appointment.client.AuthServiceClient;
import com.cdac.appointment.client.ClinicDoctorClient;
import com.cdac.appointment.client.NotificationClient;
import com.cdac.appointment.client.UserServiceClient;
import com.cdac.appointment.common.ApiException;
import com.cdac.appointment.common.PageResponse;
import com.cdac.appointment.hold.SlotHoldService;
import com.cdac.appointment.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Booking and the appointment lifecycle (FR-APT-1..9; SRS 8.5, 8.6, 9.2). This service makes the
 * <b>final</b> booking decision; Postgres' exclusion constraints are the referee (NFR-REL-1).
 *
 * <h2>After-commit work (every write)</h2>
 * Run these only after the transaction commits (use {@code TransactionSynchronization.afterCommit} or
 * {@code @TransactionalEventListener(phase = AFTER_COMMIT)}), and never let them fail the request:
 * <ol>
 *   <li>{@code holds.releaseFor(userId, doctorId, startAt)}: release the booker's hold on that slot.</li>
 *   <li>{@code SlotCacheVersion.bump(doctorId)}: {@code INCR slots:v:{doctorId}} (SRS 8.4).</li>
 *   <li>{@code audit.record(...)} (FR-ADM-3).</li>
 *   <li>{@code notifications.send(APPOINTMENT_BOOKED | CANCELLED | RESCHEDULED, ...)}: a failure is
 *       logged as FAILED and never undoes the booking (SRS 8.5).</li>
 * </ol>
 */
@Service
public class AppointmentService {

    private final AppointmentRepository appointments;
    private final ClinicDoctorClient clinicDoctor;
    private final UserServiceClient users;
    private final AuthServiceClient auth;
    private final NotificationClient notifications;
    private final SlotHoldService holds;
    private final AuditService audit;

    public AppointmentService(AppointmentRepository appointments, ClinicDoctorClient clinicDoctor,
                              UserServiceClient users, AuthServiceClient auth, NotificationClient notifications,
                              SlotHoldService holds, AuditService audit) {
        this.appointments = appointments;
        this.clinicDoctor = clinicDoctor;
        this.users = users;
        this.auth = auth;
        this.notifications = notifications;
        this.holds = holds;
        this.audit = audit;
    }

    /**
     * FR-APT-1, 2, 3: book a slot. One database transaction, SRS 8.5:
     * <table>
     *   <caption>Booking steps</caption>
     *   <tr><th>#</th><th>Check</th><th>Failure</th></tr>
     *   <tr><td>1</td><td>Who books: a PATIENT for themselves ({@code patientId} must be absent or equal to
     *       their id); a RECEPTIONIST only for an assigned doctor ({@code users.isAssigned}) and must give
     *       {@code patientId}; an ADMIN must give {@code patientId}. DOCTORs can't book.</td>
     *       <td>400 / 403</td></tr>
     *   <tr><td>2</td><td>The patient exists, enabled, role PATIENT ({@code auth.findUser})</td><td>404</td></tr>
     *   <tr><td>3-7</td><td>{@code clinicDoctor.resolveSlot(doctorId, clinicId, startAt)}: doctor APPROVED,
     *       start in the future, doctor practises at the clinic, exact generated slot, no time off.
     *       Pass its 400/404/409 through unchanged. Also check the doctor is enabled ({@code auth.findUser}).</td>
     *       <td>400 / 404 / 409</td></tr>
     *   <tr><td>8</td><td>{@code holds.heldByOther(doctorId, slot, patientOrBookerId)}: another user's hold
     *       overlaps (skipped if Redis is down)</td><td>409 with {@code heldUntil}</td></tr>
     *   <tr><td>9</td><td>INSERT with status BOOKED, {@code endAt} from the resolved slot, {@code bookedBy = me}</td>
     *       <td>409 from the exclusion constraints</td></tr>
     * </table>
     * Map {@code appointments_doctor_no_overlap} to 409 "This slot has just been booked. Please pick another"
     * and {@code appointments_patient_no_overlap} to 409 "The patient already has an appointment at this time".
     * Two patients racing for one slot both pass 1-8; the second INSERT fails and the client reloads slots.
     * Then run the after-commit work (class doc). Return 201 with the appointment.
     */
    @Transactional
    public AppointmentResponse book(CurrentUser me, BookRequest request) {
        throw ApiException.notImplemented("FR-APT-1, FR-APT-2, FR-APT-3");
    }

    /**
     * FR-APT-8: role-scoped list. PATIENT: own appointments. DOCTOR: own schedule. RECEPTIONIST: their
     * assigned doctors ({@code users.doctorsOf}), optionally one of them. ADMIN: all.
     * TODO: build a JPA Specification from {@link AppointmentQuery}; order Upcoming ascending and Past
     * descending; fill names in batches; add {@code allowedActions} per row for this viewer.
     */
    public PageResponse<AppointmentResponse> list(CurrentUser me, AppointmentQuery query) {
        throw ApiException.notImplemented("FR-APT-8");
    }

    /**
     * FR-APT-8: one appointment. Visible to its patient, its doctor, receptionists assigned to that
     * doctor and admins; anyone else gets <b>404</b> (NFR-SEC-4). Record access is audited.
     */
    public AppointmentResponse get(CurrentUser me, UUID id) {
        throw ApiException.notImplemented("FR-APT-8");
    }

    /**
     * FR-APT-5, 7: confirm, check in, complete or mark no-show.
     * TODO: {@code findByIdForUpdate}; record-level access as in {@link #get} (a DOCTOR only on their own);
     * {@code AppointmentStateMachine.check(...)} → throw its 403/409; set {@code checkedInAt} /
     * {@code completedAt}; COMPLETED may also save {@code doctorNotes}. NO_SHOW frees the slot: bump the
     * cache version after commit. Audit "APPOINTMENT_STATUS_CHANGED" with from/to.
     */
    @Transactional
    public AppointmentResponse changeStatus(CurrentUser me, UUID id, StatusChangeRequest request) {
        throw ApiException.notImplemented("FR-APT-5, FR-APT-7");
    }

    /**
     * FR-APT-6, SRS 8.6: cancel. Lock the row ({@code findByIdForUpdate}); access check; state machine
     * (patients only up to 2 h before the start); set CANCELLED, {@code cancelReason}, {@code cancelledBy},
     * {@code cancelledAt}. The cancelled row leaves the exclusion constraints, freeing the slot at once.
     * After commit: bump the cache version, audit, notify the patient (and doctor if a patient cancelled).
     */
    @Transactional
    public AppointmentResponse cancel(CurrentUser me, UUID id, CancelRequest request) {
        throw ApiException.notImplemented("FR-APT-6");
    }

    /**
     * FR-APT-6, SRS 8.6: reschedule to another slot of the same doctor.
     * TODO: lock; access check; {@code AppointmentStateMachine.canReschedule}; run booking steps 3-8 for
     * the new time; then ONE UPDATE of {@code clinicId, startAt, endAt}, {@code status = BOOKED},
     * {@code reminderSentAt = null}. Because the row is updated in place, its old time never conflicts with
     * the new one; a clash with someone else still raises the exclusion constraint → 409.
     * After commit: release the hold, bump the cache version, audit, notify.
     */
    @Transactional
    public AppointmentResponse reschedule(CurrentUser me, UUID id, RescheduleRequest request) {
        throw ApiException.notImplemented("FR-APT-6");
    }
}
