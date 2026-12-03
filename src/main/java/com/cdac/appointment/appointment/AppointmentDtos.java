package com.cdac.appointment.appointment;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Request and response bodies for appointments. */
public final class AppointmentDtos {

    private AppointmentDtos() {
    }

    /**
     * {@code POST /api/appointments} (FR-APT-1, 2; SRS 8.5). A patient books for themselves and omits
     * {@code patientId}; a receptionist (assigned doctors only) or admin must give it.
     */
    public record BookRequest(
            @NotNull UUID doctorId,
            @NotNull UUID clinicId,
            @NotNull Instant startAt,
            @Size(max = 500) String reason,
            UUID patientId) {
    }

    /** {@code PATCH /api/appointments/{id}/status}: CONFIRMED, CHECKED_IN, COMPLETED or NO_SHOW (FR-APT-5, 7). */
    public record StatusChangeRequest(@NotNull AppointmentStatus status, @Size(max = 4000) String doctorNotes) {
    }

    /** {@code POST /api/appointments/{id}/cancel} (FR-APT-6). */
    public record CancelRequest(@Size(max = 500) String reason) {
    }

    /** {@code POST /api/appointments/{id}/reschedule}: a new free slot, same doctor (FR-APT-6). */
    public record RescheduleRequest(@NotNull UUID clinicId, @NotNull Instant startAt) {
    }

    /**
     * One appointment as a list row or detail. Names are filled from auth- and clinic-doctor-service.
     * {@code allowedActions} comes from {@link AppointmentStateMachine#allowedActions} for the viewer.
     */
    public record AppointmentResponse(
            UUID id,
            UUID patientId,
            String patientName,
            UUID doctorId,
            String doctorName,
            UUID clinicId,
            String clinicName,
            String clinicTimezone,
            Instant startAt,
            Instant endAt,
            AppointmentStatus status,
            String reason,
            String doctorNotes,
            String cancelReason,
            Instant checkedInAt,
            Instant completedAt,
            boolean hasPrescription,
            boolean reviewed,
            Set<String> allowedActions) {
    }

    /** List filter: {@code status} may repeat; tabs map to it (Upcoming = BOOKED, CONFIRMED, CHECKED_IN). */
    public record AppointmentQuery(
            List<AppointmentStatus> status,
            Instant from,
            Instant to,
            UUID doctorId,                  // receptionist/admin: narrow to one doctor
            int page,
            int size) {
    }

    /** Patient dashboard (FR-PAT-3). */
    public record PatientDashboard(
            AppointmentResponse next,
            List<AppointmentResponse> upcoming,        // five
            List<PrescriptionSummary> recentPrescriptions,  // five
            List<AppointmentResponse> awaitingReview) {
    }

    /** Doctor dashboard (FR-ADM-4): today's queue and this week's counts. */
    public record DoctorDashboard(List<AppointmentResponse> today, long weekBooked, long weekCompleted,
                                  long weekCancelled, long weekNoShow) {
    }

    /** Front desk (FR-APT-9): today across assigned doctors, grouped by doctor in the client. */
    public record FrontDeskDashboard(List<AppointmentResponse> today, long checkedIn, long waiting, long noShows) {
    }

    public record PrescriptionSummary(UUID id, UUID appointmentId, String doctorName, String diagnosis,
                                      Instant createdAt) {
    }
}
