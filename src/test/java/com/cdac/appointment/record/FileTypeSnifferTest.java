package com.cdac.appointment.record;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/** NFR-SEC-6: the real file type decides, not the name or Content-Type. */
class FileTypeSnifferTest {

    @Test
    void acceptsPdfPngAndJpeg() {
        assertThat(FileTypeSniffer.sniff("%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII))).contains(FileTypeSniffer.PDF);
        assertThat(FileTypeSniffer.sniff(new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'}))
                .contains(FileTypeSniffer.PNG);
        assertThat(FileTypeSniffer.sniff(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}))
                .contains(FileTypeSniffer.JPEG);
    }

    @Test
    void rejectsEverythingElse() {
        assertThat(FileTypeSniffer.sniff(new byte[]{'M', 'Z', (byte) 0x90, 0})).isEmpty();          // Windows executable
        assertThat(FileTypeSniffer.sniff("<html>".getBytes(StandardCharsets.US_ASCII))).isEmpty();
        assertThat(FileTypeSniffer.sniff(new byte[]{'%', 'P'})).isEmpty();                            // too short
        assertThat(FileTypeSniffer.sniff(null)).isEmpty();
    }
}
