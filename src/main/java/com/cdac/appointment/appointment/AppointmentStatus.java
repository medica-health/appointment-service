package com.cdac.appointment.appointment;

/** Appointment lifecycle states (SRS 9.2). CANCELLED and NO_SHOW leave the double-booking constraints. */
public enum AppointmentStatus {
    BOOKED, CONFIRMED, CHECKED_IN, COMPLETED, CANCELLED, NO_SHOW;

    /** Still occupies its slot (counts as busy, blocks double booking). */
    public boolean isActive() {
        return this != CANCELLED && this != NO_SHOW;
    }

    /** May still be cancelled or rescheduled (SRS 8.6). */
    public boolean isChangeable() {
        return this == BOOKED || this == CONFIRMED;
    }
}
