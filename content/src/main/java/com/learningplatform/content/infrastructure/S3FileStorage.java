package com.learningplatform.content.infrastructure;

import com.learningplatform.content.api.StorageReference;
import com.learningplatform.content.application.port.FileStorage;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Files in Cloudflare R2 (SRS 9.3, 15 "Cloud storage"), or in any S3-compatible store: the bucket is addressed in
 * the path, as {@code https://<account>.r2.cloudflarestorage.com/<bucket>/<key>}, and R2's region is "auto".
 * The keys and the endpoint come from environment variables (see Dockerfile); they are never written in code.
 */
public final class S3FileStorage implements FileStorage {

    private final String base;
    private final String bucket;
    private final SignatureV4 signer;
    private final Clock clock;

    public S3FileStorage(URI endpoint, String bucket, String region, String accessKey, String secretKey, Clock clock) {
        this.base = endpoint.toString().replaceAll("/+$", "");
        this.bucket = bucket;
        this.signer = new SignatureV4(region, accessKey, secretKey);
        this.clock = clock;
    }

    @Override
    public URI uploadLink(StorageReference location, Duration validFor) {
        return signer.presign("PUT", objectUrl(location), clock.instant(), validFor);
    }

    @Override
    public URI downloadLink(StorageReference location, Duration validFor) {
        return signer.presign("GET", objectUrl(location), clock.instant(), validFor);
    }

    private URI objectUrl(StorageReference location) {
        String path = Arrays.stream(location.key().split("/", -1)).map(SignatureV4::encode).collect(Collectors.joining("/"));
        return URI.create(base + "/" + SignatureV4.encode(bucket) + "/" + path);
    }
}
