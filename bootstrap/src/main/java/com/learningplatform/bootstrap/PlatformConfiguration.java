package com.learningplatform.bootstrap;

import com.learningplatform.accounts.application.AuthenticationService;
import com.learningplatform.accounts.application.ProfileService;
import com.learningplatform.accounts.application.port.PasswordHasher;
import com.learningplatform.accounts.infrastructure.Pbkdf2PasswordHasher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.time.Clock;

/**
 * Hands the use-case services that {@link Platform} builds to Spring, so the REST controllers can receive them.
 * Storage is still in memory, so data is lost on restart. Moving to a database changes only the adapters that
 * {@link Platform} picks.
 */
@Configuration(proxyBeanMethods = false)
class PlatformConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * {@code platform.security.password-hash-iterations}: leave it unset in production (PBKDF2 with 600 000
     * iterations); the HTTP tests lower it so they run fast.
     */
    @Bean
    Platform platform(Clock clock, Environment environment) {
        Integer iterations = environment.getProperty("platform.security.password-hash-iterations", Integer.class);
        PasswordHasher hasher = iterations == null ? new Pbkdf2PasswordHasher() : new Pbkdf2PasswordHasher(iterations);
        return Platform.inMemory(clock, hasher);
    }

    @Bean
    AuthenticationService authenticationService(Platform platform) {
        return platform.authentication();
    }

    @Bean
    ProfileService profileService(Platform platform) {
        return platform.profiles();
    }
}
