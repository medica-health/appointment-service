-- appointment-service owns the `appointments` schema: appointments, prescriptions, reviews, medical
-- records and the audit log (design document 8.0 and 9.6).
--
-- Patients, doctors and clinics are referred to by UUID only: no foreign keys into the auth or
-- clinics schemas (SRS 7). The doctor and clinic are validated through clinic-doctor-service's
-- internal API (POST /api/internal/slots/resolve) before every booking.

-- btree_gist lets uuid equality sit in a GiST exclusion constraint. Installed in `public`, never here.
CREATE EXTENSION IF NOT EXISTS btree_gist SCHEMA public;

CREATE SCHEMA IF NOT EXISTS appointments;

-- ---------------------------------------------------------------- appointments (FR-APT-1..9)
CREATE TABLE appointments.appointments (
  id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  patient_id       uuid NOT NULL,
  doctor_id        uuid NOT NULL,
  clinic_id        uuid NOT NULL,
  booked_by        uuid NOT NULL,                       -- patient, receptionist or admin
  start_at         timestamptz NOT NULL,                -- exactly a generated slot (resolveSlot)
  end_at           timestamptz NOT NULL,
  status           varchar(12) NOT NULL DEFAULT 'BOOKED'
                   CHECK (status IN ('BOOKED', 'CONFIRMED', 'CHECKED_IN', 'COMPLETED', 'CANCELLED', 'NO_SHOW')),
  reason           varchar(500),
  doctor_notes     text,
  cancel_reason    varchar(500),
  cancelled_by     uuid,
  cancelled_at     timestamptz,
  checked_in_at    timestamptz,
  completed_at     timestamptz,
  reminder_sent_at timestamptz,                          -- cleared by a reschedule (SRS 8.6)
  created_at       timestamptz NOT NULL DEFAULT now(),
  updated_at       timestamptz NOT NULL DEFAULT now(),
  CHECK (end_at > start_at),
  -- The final guarantee against double booking (NFR-REL-1, SRS 8.5), whatever Redis says.
  -- Cancelled and no-show rows leave the constraints, which frees the slot at once.
  CONSTRAINT appointments_doctor_no_overlap EXCLUDE USING gist (
    doctor_id WITH =, tstzrange(start_at, end_at) WITH &&
  ) WHERE (status NOT IN ('CANCELLED', 'NO_SHOW')),
  CONSTRAINT appointments_patient_no_overlap EXCLUDE USING gist (
    patient_id WITH =, tstzrange(start_at, end_at) WITH &&
  ) WHERE (status NOT IN ('CANCELLED', 'NO_SHOW'))
);
CREATE INDEX appointments_doctor_start_idx  ON appointments.appointments (doctor_id, start_at);
CREATE INDEX appointments_patient_start_idx ON appointments.appointments (patient_id, start_at);
CREATE INDEX appointments_clinic_start_idx  ON appointments.appointments (clinic_id, start_at);
-- the hourly reminder job (FR-NOT-3)
CREATE INDEX appointments_reminder_idx      ON appointments.appointments (start_at)
  WHERE reminder_sent_at IS NULL AND status IN ('BOOKED', 'CONFIRMED');

-- ---------------------------------------------------------------- prescriptions (FR-RX-1, 2)
CREATE TABLE appointments.prescriptions (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  appointment_id uuid NOT NULL UNIQUE REFERENCES appointments.appointments(id) ON DELETE CASCADE,
  doctor_id      uuid NOT NULL,
  patient_id     uuid NOT NULL,
  diagnosis      text NOT NULL,
  notes          text,
  advice         text,
  follow_up_date date,
  created_at     timestamptz NOT NULL DEFAULT now(),
  updated_at     timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX prescriptions_patient_idx ON appointments.prescriptions (patient_id, created_at DESC);
CREATE INDEX prescriptions_doctor_idx  ON appointments.prescriptions (doctor_id, created_at DESC);

CREATE TABLE appointments.prescription_items (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  prescription_id uuid NOT NULL REFERENCES appointments.prescriptions(id) ON DELETE CASCADE,
  medicine        varchar(200) NOT NULL,
  dosage          varchar(100) NOT NULL,
  frequency       varchar(100) NOT NULL,
  duration        varchar(100) NOT NULL,
  instructions    varchar(500),
  position        smallint NOT NULL DEFAULT 0
);
CREATE INDEX prescription_items_rx_idx ON appointments.prescription_items (prescription_id, position);

-- ---------------------------------------------------------------- reviews (FR-REV-1..3)
CREATE TABLE appointments.reviews (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  appointment_id uuid NOT NULL UNIQUE REFERENCES appointments.appointments(id) ON DELETE CASCADE,  -- once per visit
  doctor_id      uuid NOT NULL,
  patient_id     uuid NOT NULL,
  rating         smallint NOT NULL CHECK (rating BETWEEN 1 AND 5),
  comment        varchar(2000),
  created_at     timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX reviews_doctor_idx ON appointments.reviews (doctor_id, created_at DESC);

-- ---------------------------------------------------------------- medical records (FR-REC-1, 2)
-- Metadata and access rules live here. Where the file bytes live (S3 or Postgres large objects) is an
-- open question (SRS 9.3): storage_key is whatever the RecordStorage implementation returns.
CREATE TABLE appointments.medical_records (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  patient_id     uuid NOT NULL,
  uploaded_by    uuid NOT NULL,                         -- the patient or a treating doctor
  appointment_id uuid REFERENCES appointments.appointments(id) ON DELETE SET NULL,
  title          varchar(200) NOT NULL,
  record_type    varchar(20) NOT NULL DEFAULT 'OTHER'
                 CHECK (record_type IN ('LAB_REPORT', 'IMAGING', 'PRESCRIPTION', 'DISCHARGE_SUMMARY', 'OTHER')),
  description    varchar(1000),
  file_name      varchar(255) NOT NULL,
  -- the type sniffed from the bytes on upload, not the client's Content-Type (NFR-SEC-6)
  mime_type      varchar(50) NOT NULL CHECK (mime_type IN ('application/pdf', 'image/png', 'image/jpeg')),
  size_bytes     int NOT NULL CHECK (size_bytes > 0 AND size_bytes <= 10485760),
  storage_key    varchar(500) NOT NULL,
  created_at     timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX medical_records_patient_idx ON appointments.medical_records (patient_id, created_at DESC);

-- ---------------------------------------------------------------- audit log (FR-ADM-3, NFR-AUD-1)
-- Bookings, status changes, record access and admin actions. Other services write here through
-- POST /api/internal/audit. (Owner of the audit log is an open question in SRS 9.3; it lives here
-- because most audited events are appointment events.)
CREATE TABLE appointments.audit_log (
  id             bigserial PRIMARY KEY,
  actor_id       uuid,                                  -- null for system jobs
  actor_role     varchar(20),
  action         varchar(60) NOT NULL,                  -- e.g. APPOINTMENT_BOOKED, RECORD_DOWNLOADED
  entity_type    varchar(40) NOT NULL,                  -- e.g. APPOINTMENT, MEDICAL_RECORD, USER
  entity_id      varchar(64),
  source_service varchar(40) NOT NULL,
  details        jsonb,                                 -- never medical content, only ids and changes
  created_at     timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX audit_log_entity_idx ON appointments.audit_log (entity_type, entity_id, created_at DESC);
CREATE INDEX audit_log_actor_idx  ON appointments.audit_log (actor_id, created_at DESC);
CREATE INDEX audit_log_action_idx ON appointments.audit_log (action, created_at DESC);
