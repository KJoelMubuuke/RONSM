package com.learningplatform.restapi.accounts;

import com.learningplatform.accounts.application.AuthenticationService;
import com.learningplatform.accounts.application.SignedIn;
import com.learningplatform.restapi.http.BearerToken;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.UserId;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import static com.learningplatform.restapi.http.Fields.required;

/** Registration, sign-in, sessions and password reset (SRS 6.1). */
@RestController
@Transactional // one request, one transaction: a request that fails part-way keeps none of its changes
@RequestMapping("/api/auth")
class AuthController {

    public record Credentials(String contact, String password) {
    }

    public record Registered(String userId) {
    }

    public record Session(String token, String userId, String role, String expiresAt) {
    }

    public record CurrentUser(String userId, String role) {
    }

    public record ResetRequest(String contact) {
    }

    public record PasswordChange(String currentPassword, String newPassword) {
    }

    public record NewPassword(String code, String newPassword) {
    }

    private final AuthenticationService authentication;

    AuthController(AuthenticationService authentication) {
        this.authentication = authentication;
    }

    /** FR-001: always creates a student account (A-12); administrators assign other roles. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    Registered register(@RequestBody Credentials body) {
        UserId id = authentication.register(required(body.contact(), "contact"), required(body.password(), "password"));
        return new Registered(id.value().toString());
    }

    /**
     * FR-002: the token goes in {@code Authorization: Bearer <token>} on every later request. A refused sign-in keeps its
     * one change, the wrong password it counted (SRS 7.3, A-47); 429 once there were too many.
     */
    @PostMapping("/sign-in")
    @Transactional(noRollbackFor = AccessDeniedException.class)
    Session signIn(@RequestBody Credentials body) {
        SignedIn signedIn = authentication.signIn(required(body.contact(), "contact"), required(body.password(), "password"));
        return new Session(signedIn.token(), signedIn.userId().value().toString(), signedIn.role().name(),
                signedIn.expiresAt().toString());
    }

    /** Who the token belongs to, so an app can check a saved token when it starts. */
    @GetMapping("/session")
    CurrentUser session(Actor actor) {
        return new CurrentUser(actor.userId().value().toString(), actor.role().name());
    }

    /** FR-007. Always 204: signing out an unknown or already ended session has no effect. */
    @PostMapping("/sign-out")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void signOut(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        BearerToken.from(authorization).ifPresent(authentication::signOut);
    }

    /** FR-003, A-10: always 202, whether or not the contact has an account, so accounts cannot be discovered. */
    @PostMapping("/password-reset")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void requestPasswordReset(@RequestBody ResetRequest body) {
        authentication.requestPasswordReset(required(body.contact(), "contact"));
    }

    /** FR-003: sets the new password and ends every session of the account. */
    @PostMapping("/password-reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resetPassword(@RequestBody NewPassword body) {
        authentication.resetPassword(required(body.code(), "code"), required(body.newPassword(), "newPassword"));
    }

    /** SRS 7.3, 16.3, A-40: 204, and every session of the account ends; a wrong current password is 400. */
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(Actor actor, @RequestBody PasswordChange body) {
        authentication.changePassword(actor, body.currentPassword(), required(body.newPassword(), "newPassword"));
    }
}
