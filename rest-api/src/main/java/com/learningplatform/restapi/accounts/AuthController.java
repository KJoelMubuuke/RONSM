package com.learningplatform.restapi.accounts;

import com.learningplatform.accounts.application.AuthenticationService;
import com.learningplatform.sharedkernel.UserId;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import static com.learningplatform.restapi.http.Fields.required;

/** Registration, sign-in, sessions and password reset (SRS 6.1). */
@RestController
@RequestMapping("/api/auth")
class AuthController {

    public record Credentials(String contact, String password) {
    }

    public record Registered(String userId) {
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
}
