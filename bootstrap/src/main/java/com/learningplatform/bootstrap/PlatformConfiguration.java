package com.learningplatform.bootstrap;

import com.learningplatform.accounts.application.AuthenticationService;
import com.learningplatform.accounts.application.ProfileService;
import com.learningplatform.accounts.application.port.PasswordHasher;
import com.learningplatform.accounts.infrastructure.Pbkdf2PasswordHasher;
import com.learningplatform.content.application.ContentAccessService;
import com.learningplatform.content.application.ContentAuthoringService;
import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.content.application.PublicationService;
import com.learningplatform.curriculum.application.CurriculumService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.time.Clock;
import java.time.Duration;

/**
 * Hands the use-case services that {@link Platform} builds to Spring, so the REST controllers can receive them.
 * Data is kept in PostgreSQL (SRS 7.3): the tables are created or updated at start-up, then every module gets
 * its PostgreSQL adapters. The connection comes from {@code spring.datasource.*} (see application.properties).
 */
@Configuration(proxyBeanMethods = false)
class PlatformConfiguration {

    /** In whole microseconds, PostgreSQL's precision, so a time read back equals the time that was saved. */
    @Bean
    Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
    }

    /**
     * {@code platform.security.password-hash-iterations}: leave it unset in production (PBKDF2 with 600 000
     * iterations); the HTTP tests lower it so they run fast.
     */
    @Bean
    Platform platform(Clock clock, Environment environment, DataSource dataSource) {
        Integer iterations = environment.getProperty("platform.security.password-hash-iterations", Integer.class);
        PasswordHasher hasher = iterations == null ? new Pbkdf2PasswordHasher() : new Pbkdf2PasswordHasher(iterations);
        DatabaseMigrations.migrate(dataSource);
        return Platform.create(clock, hasher, Storage.postgres(dataSource));
    }

    @Bean
    AuthenticationService authenticationService(Platform platform) {
        return platform.authentication();
    }

    @Bean
    ProfileService profileService(Platform platform) {
        return platform.profiles();
    }

    @Bean
    CurriculumService curriculumService(Platform platform) {
        return platform.curriculum();
    }

    @Bean
    ContentAuthoringService contentAuthoringService(Platform platform) {
        return platform.authoring();
    }

    @Bean
    PublicationService publicationService(Platform platform) {
        return platform.publication();
    }

    @Bean
    ContentAccessService contentAccessService(Platform platform) {
        return platform.contentAccess();
    }

    @Bean
    ContentQueryService contentQueryService(Platform platform) {
        return platform.catalog();
    }
}
