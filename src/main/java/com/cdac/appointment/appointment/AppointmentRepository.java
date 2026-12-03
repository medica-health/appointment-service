package com.cdac.appointment.appointment;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    /** {@code SELECT ... FOR UPDATE}, used by cancel, reschedule and status changes (SRS 8.6). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Appointment a where a.id = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") UUID id);

    /** Active appointments of a doctor overlapping {@code [from, to)}: the busy ranges for free slots. */
    @Query("""
            select a from Appointment a
            where a.doctorId = :doctorId and a.startAt < :to and a.endAt > :from
              and a.status not in (com.cdac.appointment.appointment.AppointmentStatus.CANCELLED,
                                   com.cdac.appointment.appointment.AppointmentStatus.NO_SHOW)
            order by a.startAt
            """)
    List<Appointment> findActiveOverlapping(@Param("doctorId") UUID doctorId, @Param("from") Instant from,
                                            @Param("to") Instant to);

    @Query("""
            select count(a) > 0 from Appointment a
            where a.doctorId = :doctorId and a.clinicId = :clinicId and a.startAt > :now
              and a.status in (com.cdac.appointment.appointment.AppointmentStatus.BOOKED,
                               com.cdac.appointment.appointment.AppointmentStatus.CONFIRMED)
            """)
    boolean existsUpcomingAt(@Param("doctorId") UUID doctorId, @Param("clinicId") UUID clinicId,
                             @Param("now") Instant now);

    /** "Treated" = at least one CHECKED_IN or COMPLETED visit with this doctor (FR-RX-3). */
    @Query("""
            select count(a) > 0 from Appointment a
            where a.doctorId = :doctorId and a.patientId = :patientId
              and a.status in (com.cdac.appointment.appointment.AppointmentStatus.CHECKED_IN,
                               com.cdac.appointment.appointment.AppointmentStatus.COMPLETED)
            """)
    boolean hasTreated(@Param("doctorId") UUID doctorId, @Param("patientId") UUID patientId);

    @Query("""
            select distinct a.patientId from Appointment a
            where a.doctorId = :doctorId
              and a.status in (com.cdac.appointment.appointment.AppointmentStatus.CHECKED_IN,
                               com.cdac.appointment.appointment.AppointmentStatus.COMPLETED)
            """)
    List<UUID> treatedPatientIds(@Param("doctorId") UUID doctorId);

    /** Reminder candidates: start within the window, active, not yet reminded (FR-NOT-3). */
    @Query("""
            select a from Appointment a
            where a.startAt >= :from and a.startAt < :to and a.reminderSentAt is null
              and a.status in (com.cdac.appointment.appointment.AppointmentStatus.BOOKED,
                               com.cdac.appointment.appointment.AppointmentStatus.CONFIRMED)
            order by a.startAt
            """)
    List<Appointment> findDueReminders(@Param("from") Instant from, @Param("to") Instant to);

    List<Appointment> findByDoctorIdInAndStartAtBetweenOrderByStartAtAsc(Collection<UUID> doctorIds, Instant from,
                                                                        Instant to);
}
