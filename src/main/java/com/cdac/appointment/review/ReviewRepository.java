package com.cdac.appointment.review;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface ReviewRepository extends JpaRepository<Review, UUID> {

    boolean existsByAppointmentId(UUID appointmentId);

    Page<Review> findByDoctorIdOrderByCreatedAtDesc(UUID doctorId, Pageable pageable);

    /** {@code [avg, count]} for the doctor, sent to clinic-doctor-service after every add or delete (FR-REV-2). */
    @Query("select coalesce(avg(r.rating), 0), count(r) from Review r where r.doctorId = :doctorId")
    Object[] ratingOf(@Param("doctorId") UUID doctorId);
}
