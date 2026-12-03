package com.cdac.appointment.record;

import com.cdac.appointment.common.ApiException;
import com.cdac.appointment.common.ApiResponse;
import com.cdac.appointment.common.PageResponse;
import com.cdac.appointment.record.MedicalRecord.RecordType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.UUID;

/**
 * Medical records under {@code /api/appointments/records} (FR-REC-1, 2). Visible only to the patient,
 * doctors who treated them, and admins; anyone else gets 404 (NFR-SEC-4, 7). Every download is audited
 * as "RECORD_DOWNLOADED" (FR-ADM-3).
 *
 * <table>
 *   <caption>Endpoints</caption>
 *   <tr><th>Method and path</th><th>Who</th></tr>
 *   <tr><td>GET /api/appointments/records?patientId=&amp;type=&amp;from=&amp;to=&amp;page=&amp;size=</td>
 *       <td>PATIENT (own); DOCTOR ({@code patientId} they treated)</td></tr>
 *   <tr><td>POST /api/appointments/records (multipart: file, title, type, description?, appointmentId?, patientId?)</td>
 *       <td>PATIENT for themselves; DOCTOR for a patient they treat</td></tr>
 *   <tr><td>GET /api/appointments/records/{id}/file</td><td>download (streamed)</td></tr>
 *   <tr><td>DELETE /api/appointments/records/{id}</td><td>the PATIENT who owns it</td></tr>
 * </table>
 */
@RestController
@RequestMapping("/api/appointments/records")
@Validated
public class RecordController {

    /** TODO: resolve whose records (see class doc); filter with a Specification; newest first. */
    @GetMapping
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR', 'ADMIN')")
    public ApiResponse<PageResponse<RecordResponse>> list(@AuthenticationPrincipal Jwt jwt,
                                                          @RequestParam(required = false) UUID patientId,
                                                          @RequestParam(required = false) RecordType type,
                                                          @RequestParam(required = false) Instant from,
                                                          @RequestParam(required = false) Instant to,
                                                          @PageableDefault(size = 20) Pageable pageable) {
        throw ApiException.notImplemented("FR-REC-2");
    }

    /**
     * TODO:
     * <ol>
     *   <li>Resolve the patient: PATIENT → self; DOCTOR → {@code patientId} required and
     *       {@code hasTreated(me, patientId)} else 404.</li>
     *   <li>Size: 1 byte to {@code app.records.max-size-bytes} (10 MB), else 400. (Multipart already caps it.)</li>
     *   <li>Read the first 8 bytes; {@code FileTypeSniffer.sniff} → 400 "Only PDF, PNG or JPEG files are
     *       allowed" if empty. Store the sniffed type, not {@code file.getContentType()}.</li>
     *   <li>If {@code appointmentId} is given it must belong to this patient (and, for a doctor, be theirs).</li>
     *   <li>{@code storage.put(...)}, then save the row. If the save fails, delete the stored file.</li>
     *   <li>Audit "RECORD_UPLOADED". Return 201.</li>
     * </ol>
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<RecordResponse> upload(@AuthenticationPrincipal Jwt jwt,
                                              @RequestPart("file") MultipartFile file,
                                              @RequestParam @NotBlank @Size(max = 200) String title,
                                              @RequestParam(defaultValue = "OTHER") RecordType type,
                                              @RequestParam(required = false) @Size(max = 1000) String description,
                                              @RequestParam(required = false) UUID appointmentId,
                                              @RequestParam(required = false) UUID patientId) {
        throw ApiException.notImplemented("FR-REC-1");
    }

    /**
     * TODO: access check (class doc) → 404; stream {@code storage.get(key)} with the stored MIME type and
     * {@code Content-Disposition: attachment; filename="..."} (sanitised); audit "RECORD_DOWNLOADED".
     */
    @GetMapping("/{id}/file")
    public ResponseEntity<Resource> download(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        throw ApiException.notImplemented("FR-REC-2");
    }

    /** TODO: 404 unless the caller is the owning patient; delete the row, then the file; audit. */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        throw ApiException.notImplemented("FR-REC-2");
    }

    public record RecordResponse(UUID id, UUID patientId, UUID uploadedBy, UUID appointmentId, String title,
                                 RecordType type, String description, String fileName, String mimeType,
                                 int sizeBytes, Instant createdAt) {
    }
}
