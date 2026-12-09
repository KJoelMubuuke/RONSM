package com.learningplatform.restapi.accounts;

import com.learningplatform.accounts.application.ProfileView;

import java.util.List;

/**
 * An account as JSON, for "My Account" and the administrators' lists. Ids are UUID text; a choice not made yet is
 * null; the subject ids are sorted so the order is stable.
 */
public record ProfileJson(String userId, String contact, String role, String status, String displayName,
                          String educationLevelId, List<String> preferredSubjectIds) {

    static ProfileJson from(ProfileView view) {
        return new ProfileJson(
                view.userId().value().toString(),
                view.contact(),
                view.role().name(),
                view.status().name(),
                view.displayName().orElse(null),
                view.educationLevel().map(level -> level.value().toString()).orElse(null),
                view.preferredSubjects().stream().map(subject -> subject.value().toString()).sorted().toList());
    }
}
