package com.learningplatform.content.api;

/**
 * The stages every resource moves through (SRS 6.10: "Draft, Submitted for Review, Approved, Published
 * or Archived"). Formerly LessonStatus; renamed because the SRS gives the same lifecycle to all resources.
 * Which transitions are allowed is enforced by the Resource entity, not here.
 */
public enum PublicationStatus {
    DRAFT,
    SUBMITTED_FOR_REVIEW,
    APPROVED,
    PUBLISHED,
    ARCHIVED
}
