package com.learningplatform.restapi.accounts;

import com.learningplatform.accounts.application.ProfileService;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.Actor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.learningplatform.restapi.http.Fields.id;
import static com.learningplatform.restapi.http.Fields.required;

/** "My Account" (SRS 2.2, 6.1): the signed-in user's own profile and choices. Every route needs a session. */
@RestController
@Transactional // one request, one transaction: a request that fails part-way keeps none of its changes
@RequestMapping("/api/me")
class ProfileController {

    public record DisplayName(String displayName) {
    }

    public record EducationLevel(String educationLevelId) {
    }

    public record PreferredSubjects(List<String> subjectIds) {
    }

    private final ProfileService profiles;

    ProfileController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping
    ProfileJson profile(Actor actor) {
        return ProfileJson.from(profiles.profileOf(actor));
    }

    /** FR-004. */
    @PutMapping("/display-name")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeDisplayName(Actor actor, @RequestBody DisplayName body) {
        profiles.changeDisplayName(actor, required(body.displayName(), "displayName"));
    }

    /** FR-005: only a level the curriculum offers (404 otherwise). */
    @PutMapping("/education-level")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void selectEducationLevel(Actor actor, @RequestBody EducationLevel body) {
        profiles.selectEducationLevel(actor, new EducationLevelId(id(body.educationLevelId(), "educationLevelId")));
    }

    /** FR-006: replaces the whole choice; every subject must exist, otherwise nothing changes. */
    @PutMapping("/preferred-subjects")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void selectPreferredSubjects(Actor actor, @RequestBody PreferredSubjects body) {
        Set<SubjectId> subjects = required(body.subjectIds(), "subjectIds").stream()
                .map(subject -> new SubjectId(id(subject, "subjectIds")))
                .collect(Collectors.toSet());
        profiles.selectPreferredSubjects(actor, subjects);
    }

    /** FR-008, A-11: the account closes at once (202: administrators handle the erasure later). */
    @DeleteMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    void requestDeletion(Actor actor) {
        profiles.requestAccountDeletion(actor);
    }
}
