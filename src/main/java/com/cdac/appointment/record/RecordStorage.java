package com.cdac.appointment.record;

import java.io.InputStream;

/**
 * Where medical-record files are stored. <b>Open question (SRS 9.3):</b> MongoDB GridFS is gone; the team
 * must choose between Amazon S3 (recommended for AWS: server-side encryption, a private bucket, the key
 * as {@code records/{patientId}/{recordId}}) and Postgres large objects.
 *
 * <p>TODO: add one implementation as a {@code @Component}, e.g. {@code S3RecordStorage} (AWS SDK v2) with
 * a local-folder implementation for development, chosen by a {@code RECORD_STORAGE} env var. Files are
 * streamed through the BFF so the token never reaches the browser (FR-REC-2); never hand out public URLs.
 */
public interface RecordStorage {

    /** Store the bytes and return the key saved in {@code medical_records.storage_key}. */
    String put(String suggestedKey, InputStream content, long size, String mimeType);

    InputStream get(String storageKey);

    void delete(String storageKey);
}
