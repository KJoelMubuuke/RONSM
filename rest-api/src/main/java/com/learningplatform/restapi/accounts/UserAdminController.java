package com.learningplatform.restapi.accounts;

import com.learningplatform.accounts.application.ProfileService;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.learningplatform.restapi.http.Fields.id;
import static com.learningplatform.restapi.http.Fields.oneOf;

/**
 * User administration (SRS 4.3). Administrators only: ProfileService checks the role, and a signed-in user
 * without it gets 403.
 */
@RestController
@Transactional // one request, one transaction: a request that fails part-way keeps none of its changes
@RequestMapping("/api/admin")
class UserAdminController {

    public record RoleChoice(String role) {
    }

    private final ProfileService profiles;

    UserAdminController(ProfileService profiles) {
        this.profiles = profiles;
    }

    /** FR-008, A-11: accounts closed by their owners, waiting for an administrator to erase them. */
    @GetMapping("/deletion-requests")
    List<ProfileJson> deletionRequests(Actor actor) {
        return profiles.pendingDeletionRequests(actor).stream().map(ProfileJson::from).toList();
    }

    /** FR-009, SRS 14.1: every user, sorted by contact. */
    @GetMapping("/users")
    List<ProfileJson> users(Actor actor) {
        return profiles.users(actor).stream().map(ProfileJson::from).toList();
    }

    /** FR-009, SRS 14.1: one user's details; 404 when there is no such user. */
    @GetMapping("/users/{userId}")
    ProfileJson user(Actor actor, @PathVariable String userId) {
        return ProfileJson.from(profiles.profileOf(actor, new UserId(id(userId, "userId"))));
    }

    /** FR-009: takes effect at the user's next request, even with a token they already have. */
    @PutMapping("/users/{userId}/role")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void assignRole(Actor actor, @PathVariable String userId, @RequestBody RoleChoice body) {
        profiles.assignRole(actor, new UserId(id(userId, "userId")), oneOf(Role.class, body.role(), "role"));
    }
}
