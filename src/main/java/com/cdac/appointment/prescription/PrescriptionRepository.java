package com.cdac.appointment.prescription;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PrescriptionRepository extends JpaRepository<Prescription, UUID> {

    Optional<Prescription> findByAppointmentId(UUID appointmentId);

    Page<Prescription> findByPatientIdOrderByCreatedAtDesc(UUID patientId, Pageable pageable);

    Page<Prescription> findByPatientIdAndDoctorIdOrderByCreatedAtDesc(UUID patientId, UUID doctorId, Pageable pageable);
}
