# appointment-service

MediCare's bookings, slot holds, the appointment lifecycle, prescriptions, reviews, medical records and the audit log. Spring Boot 4.2, Java 21, port **8084**. Owns the `appointments` schema (Flyway) and makes the **final booking decision**. Design document 9.6; SRS 4.5–4.7, 8.3, 8.5, 8.6, 9.2.

## Status

The skeleton is in place, plus the parts the SRS defines exactly:

- **Double booking is impossible at the database level.** Two `EXCLUDE USING gist` constraints cover active appointments, per doctor and per patient. They were checked against PostGIS: a second booking of the same slot is refused, and a cancellation frees it at once.
- **Status lifecycle** (`appointment/AppointmentStateMachine`): every transition, the 60-minute check-in window, the 2-hour patient cutoff, doctor-only completion, and `allowedActions`. It has 9 unit tests.
- **Slot holds** (`hold/`): the two Lua scripts from SRS 8.3 were tested against Redis 7.4 (conflict with `heldUntil`, one hold per user, release). `GET /holds/me` and `DELETE /holds/{id}` work.
- **Upload type check** (`record/FileTypeSniffer`): PDF, PNG and JPEG are recognised by their bytes, with unit tests.
- **Audit log writer**, and every internal read endpoint the other services call.

Booking, cancel, reschedule, lists, prescriptions, reviews, records and dashboards are **stubs** that answer 501. Each one's Javadoc has the full step list: `AppointmentService.book` follows SRS 8.5 step by step.

## Endpoints

Through the gateway (`/api/appointments/**`, `/api/prescriptions/**`):

| Method and path | Who | FR |
|---|---|---|
| `POST /api/appointments/holds`, `GET …/holds/me`, `DELETE …/holds/{holdId}` | PATIENT, RECEPTIONIST | FR-APT-4 |
| `POST /api/appointments` | PATIENT, RECEPTIONIST (assigned), ADMIN | FR-APT-1, 2, 3 |
| `GET /api/appointments?status=&from=&to=&doctorId=` | all roles, scoped | FR-APT-8, 9 |
| `GET /api/appointments/{id}` | participants, assigned staff, ADMIN | FR-APT-8 |
| `PATCH /api/appointments/{id}/status` | DOCTOR, RECEPTIONIST, ADMIN | FR-APT-5, 7 |
| `POST /api/appointments/{id}/cancel`, `POST …/{id}/reschedule` | all roles / patient + staff | FR-APT-6 |
| `GET /api/appointments/dashboard/{patient,doctor,front-desk}` | per role | FR-PAT-3, FR-ADM-4, FR-APT-9 |
| `GET, PUT /api/appointments/{id}/prescription` | patient, doctor / DOCTOR | FR-RX-1 |
| `GET /api/prescriptions`, `GET /api/prescriptions/{id}` | PATIENT, treating DOCTOR, ADMIN | FR-RX-2, 3 |
| `POST /api/appointments/{id}/review` | PATIENT | FR-REV-1 |
| `GET /api/appointments/reviews?doctorId=` | public | FR-DOC-7, FR-REV-2 |
| `DELETE /api/appointments/admin/reviews/{id}` | ADMIN | FR-REV-3 |
| `GET, POST /api/appointments/records`, `GET …/{id}/file`, `DELETE …/{id}` | PATIENT, treating DOCTOR | FR-REC-1, 2 |
| `GET /api/appointments/admin/audit-logs` | ADMIN | FR-ADM-3 |
| `GET /api/appointments/admin/stats` | ADMIN | FR-ADM-1, 2 |

Internal (`X-Api-Key`): `GET /api/internal/appointments/{busy,active,upcoming-exists,treated,treated-patients,due-reminders}`, `POST /api/internal/appointments/{id}/reminder-sent`, `POST /api/internal/audit`.

## Open questions (SRS 9.3)

- **Where medical-record files live** now that GridFS is gone: S3 or Postgres large objects. `record/RecordStorage` is the interface to implement. `medical_records.storage_key` holds whatever key the implementation returns.
- **Who owns the audit log.** It lives here for now, because most audited events are appointment events. Other services write to it with `POST /api/internal/audit`.

## Rules that must hold

- Redis is never the source of truth: holds and the cache are advisory, and Postgres re-validates every booking.
- After a booking, cancel, reschedule or no-show commits: release the hold, bump `slots:v:{doctorId}`, write the audit entry, and notify. None of these may fail the request.
- A record the caller may not see answers **404**, not 403 (NFR-SEC-4).

## Run

```bash
cp .env.example .env
./mvnw spring-boot:run
./mvnw test
```

Needs PostgreSQL 16 (with `btree_gist`) and Redis 7.4, single node.
