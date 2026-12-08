package com.learningplatform.accounts.domain;

public enum AccountStatus {
    ACTIVE,
    /** FR-008: the user asked for their account to be deleted (assumption A-11). */
    DELETION_REQUESTED
}
