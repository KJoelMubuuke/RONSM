package com.learningplatform.bootstrap;

import com.learningplatform.accounts.application.AuthenticationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * First run: creates the first administrator from configuration (assumption A-12), then seeds the curriculum
 * (A-01, A-05) through the normal use cases, so the usual rules and the audit trail apply.
 * <p>
 * Set the two values as environment variables, never in a committed file:
 * {@code PLATFORM_SETUP_ADMINISTRATOR_CONTACT} and {@code PLATFORM_SETUP_ADMINISTRATOR_PASSWORD}.
 */
@Component
class PlatformSetup implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PlatformSetup.class);

    private final Platform platform;
    private final String contact;
    private final String password;

    PlatformSetup(Platform platform,
                  @Value("${platform.setup.administrator.contact:}") String contact,
                  @Value("${platform.setup.administrator.password:}") String password) {
        this.platform = platform;
        this.contact = contact;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (contact.isBlank() || password.isBlank()) {
            log.warn("No first administrator configured. Set PLATFORM_SETUP_ADMINISTRATOR_CONTACT and "
                    + "PLATFORM_SETUP_ADMINISTRATOR_PASSWORD; without an administrator nobody can manage content.");
            return;
        }
        AuthenticationService authentication = platform.authentication();
        authentication.registerFirstAdministrator(contact, password);
        String token = authentication.signIn(contact, password).token();
        try {
            CurriculumSeed.ugandaSecondary(platform.curriculum(), authentication.authenticate(token));
        } finally {
            authentication.signOut(token);
        }
        log.info("First run: administrator created and curriculum seeded (S1-S6, four subjects).");
    }
}
