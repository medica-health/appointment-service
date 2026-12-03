package com.cdac.appointment.record;

import com.cdac.appointment.appointment.Appointment;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * Metadata of an uploaded medical record (FR-REC-1). The bytes are in {@link RecordStorage} under
 * {@code storageKey}.
 */
@Entity
@Table(name = "medical_records")
@Getter
@Setter
@NoArgsConstructor
public class MedicalRecord {

    @Id
    private UUID id;

    @Column(name = "patient_id", nullable = false, updatable = false)
    private UUID patientId;

    @Column(name = "uploaded_by", nullable = false, updatable = false)
    private UUID uploadedBy;

    @Column(name = "appointment_id")
    private UUID appointmentId;

    /** The visit this file is attached to, if any (ON DELETE SET NULL). Read-only: change it through the appointment_id column above. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id", insertable = false, updatable = false)
    @Setter(AccessLevel.NONE)
    private Appointment appointment;

    @Column(nullable = false, length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "record_type", nullable = false, length = 20)
    private RecordType recordType = RecordType.OTHER;

    @Column(length = 1000)
    private String description;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    /** Sniffed from the bytes by {@link FileTypeSniffer}, not taken from the client. */
    @Column(name = "mime_type", nullable = false, length = 50)
    private String mimeType;

    @Column(name = "size_bytes", nullable = false)
    private int sizeBytes;

    @Column(name = "storage_key", nullable = false, length = 500)
    private String storageKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        createdAt = Instant.now();
    }

    public enum RecordType { LAB_REPORT, IMAGING, PRESCRIPTION, DISCHARGE_SUMMARY, OTHER }
}
