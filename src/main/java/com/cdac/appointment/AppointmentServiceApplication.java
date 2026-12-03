package com.cdac.appointment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * appointment-service (port 8084): slot holds, booking, the appointment lifecycle, prescriptions,
 * reviews, medical records and the audit log. Owns the {@code appointments} schema and makes the
 * final booking decision. Design document 9.6; SRS 4.5-4.7, 8.3, 8.5, 8.6, 9.2.
 */
@SpringBootApplication
public class AppointmentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AppointmentServiceApplication.class, args);
    }
}
