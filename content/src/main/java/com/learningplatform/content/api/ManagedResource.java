package com.learningplatform.content.api;

/**
 * A resource as an administrator manages it (SRS 6.10, 14.1): its summary, in any status, with what the review of
 * its rights needs (SRS 16.1, FR-038): where it comes from and whether its distribution rights are confirmed.
 */
public record ManagedResource(ResourceSummary summary, ContentOrigin origin, boolean distributionRightsConfirmed) {
}
