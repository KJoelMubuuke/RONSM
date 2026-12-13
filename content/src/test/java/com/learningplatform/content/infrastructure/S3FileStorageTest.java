package com.learningplatform.content.infrastructure;

import com.learningplatform.content.api.StorageReference;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Signed links to Cloudflare R2, or any S3-compatible store (SRS 9.3). The expected links were made by Amazon's
 * own Python library, botocore, from the same inputs; the first is also the example in Amazon's documentation
 * ("Authenticating Requests: Using Query Parameters (AWS Signature Version 4)").
 */
class S3FileStorageTest {

    private static final String ACCESS_KEY = "AKIAIOSFODNN7EXAMPLE";
    private static final String SECRET_KEY = "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY";

    @Test
    void signsAmazonsDocumentedExample() {
        SignatureV4 signer = new SignatureV4("us-east-1", ACCESS_KEY, SECRET_KEY);

        URI signed = signer.presign("GET", URI.create("https://examplebucket.s3.amazonaws.com/test.txt"),
                Instant.parse("2013-05-24T00:00:00Z"), Duration.ofDays(1));

        assertEquals("https://examplebucket.s3.amazonaws.com/test.txt"
                + "?X-Amz-Algorithm=AWS4-HMAC-SHA256"
                + "&X-Amz-Credential=AKIAIOSFODNN7EXAMPLE%2F20130524%2Fus-east-1%2Fs3%2Faws4_request"
                + "&X-Amz-Date=20130524T000000Z&X-Amz-Expires=86400&X-Amz-SignedHeaders=host"
                + "&X-Amz-Signature=aeeed9bbccd4d02ee5c0109b86d86835f995330da4c265957d157751f604d404", signed.toString());
    }

    /** As R2 is addressed: the bucket in the path, region "auto"; here with a port, as a local test store has. */
    @Test
    void anUploadLinkIsASignedPutToTheObjectInTheBucket() {
        S3FileStorage storage = storage("http://127.0.0.1:9000");

        URI link = storage.uploadLink(new StorageReference("documents/3f1c-a.pdf"), Duration.ofHours(1));

        assertEquals("http://127.0.0.1:9000/ronsm-content/documents/3f1c-a.pdf"
                + "?X-Amz-Algorithm=AWS4-HMAC-SHA256"
                + "&X-Amz-Credential=AKIAIOSFODNN7EXAMPLE%2F20261212%2Fauto%2Fs3%2Faws4_request"
                + "&X-Amz-Date=20261212T150000Z&X-Amz-Expires=3600&X-Amz-SignedHeaders=host"
                + "&X-Amz-Signature=7a300cbe853673aca4a4d512bbcf7f2a0a8ea680d0edc01e1b6f917971808b49", link.toString());
    }

    @Test
    void aDownloadLinkIsASignedGetOfTheSameObject() {
        URI link = storage("http://127.0.0.1:9000/").downloadLink(new StorageReference("documents/3f1c-a.pdf"), Duration.ofMinutes(15));

        assertEquals("http://127.0.0.1:9000/ronsm-content/documents/3f1c-a.pdf", link.toString().substring(0, link.toString().indexOf('?')));
        assertEquals(true, link.getRawQuery().contains("X-Amz-Expires=900&"));
    }

    @Test
    void keysAreEncodedSegmentBySegment() {
        URI link = storage("https://account.r2.cloudflarestorage.com").downloadLink(new StorageReference("notes/S4 physics+waves.pdf"), Duration.ofMinutes(1));

        assertEquals("/ronsm-content/notes/S4%20physics%2Bwaves.pdf", link.getRawPath());
    }

    /** Signature Version 4 allows links of up to seven days. */
    @Test
    void aLinkLastsBetweenOneSecondAndSevenDays() {
        S3FileStorage storage = storage("https://account.r2.cloudflarestorage.com");
        StorageReference file = new StorageReference("documents/a.pdf");

        assertThrows(IllegalArgumentException.class, () -> storage.downloadLink(file, Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> storage.downloadLink(file, Duration.ofDays(8)));
    }

    private static S3FileStorage storage(String endpoint) {
        Clock clock = Clock.fixed(Instant.parse("2026-12-12T15:00:00Z"), ZoneOffset.UTC);
        return new S3FileStorage(URI.create(endpoint), "ronsm-content", "auto", ACCESS_KEY, SECRET_KEY, clock);
    }
}
