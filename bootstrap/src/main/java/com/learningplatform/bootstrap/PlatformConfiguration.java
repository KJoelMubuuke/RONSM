package com.learningplatform.bootstrap;

import com.learningplatform.accounts.application.AuthenticationService;
import com.learningplatform.accounts.application.ProfileService;
import com.learningplatform.accounts.application.port.PasswordHasher;
import com.learningplatform.accounts.infrastructure.Pbkdf2PasswordHasher;
import com.learningplatform.commerce.application.PurchaseService;
import com.learningplatform.commerce.application.LessonPassPricing;
import com.learningplatform.commerce.application.TransactionAdminService;
import com.learningplatform.commerce.infrastructure.FakePaymentGateway;
import com.learningplatform.content.application.ContentAccessService;
import com.learningplatform.content.application.ContentAuthoringService;
import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.content.application.FileStorageService;
import com.learningplatform.content.application.port.FileStorage;
import com.learningplatform.content.infrastructure.S3FileStorage;
import com.learningplatform.content.infrastructure.UnconfiguredFileStorage;
import com.learningplatform.content.application.PublicationService;
import com.learningplatform.curriculum.application.CurriculumService;
import com.learningplatform.learning.application.DashboardService;
import com.learningplatform.notifications.application.NotificationService;
import com.learningplatform.support.application.SupportService;
import com.learningplatform.learning.application.LibraryService;
import com.learningplatform.learning.application.ProgressService;
import com.learningplatform.restapi.commerce.PaymentOptions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.stream.Stream;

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
     * iterations); the HTTP tests lower it so they run fast. Reset codes are emailed as {@link EmailDelivery} says.
     */
    @Bean
    Platform platform(Clock clock, Environment environment, DataSource dataSource) {
        Integer iterations = environment.getProperty("platform.security.password-hash-iterations", Integer.class);
        PasswordHasher hasher = iterations == null ? new Pbkdf2PasswordHasher() : new Pbkdf2PasswordHasher(iterations);
        DatabaseMigrations.migrate(dataSource);
        return Platform.create(clock, hasher, Storage.postgres(dataSource), EmailDelivery.sender(environment),
                EmailDelivery.security(environment));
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

    @Bean
    PurchaseService purchaseService(Platform platform) {
        return platform.purchases();
    }

    /** A-52 */
    @Bean
    LessonPassPricing lessonPassPricing(Platform platform) {
        return platform.lessonPassPricing();
    }

    @Bean
    TransactionAdminService transactionAdminService(Platform platform) {
        return platform.transactions();
    }

    /** FR-014, FR-059 to FR-061: what a student opened, where they stopped and what they completed. */
    @Bean
    ProgressService progressService(Platform platform) {
        return platform.progress();
    }

    /** FR-016, FR-026, FR-046, FR-047, FR-063: what a student saved for later and what they bought. */
    @Bean
    LibraryService libraryService(Platform platform) {
        return platform.library();
    }

    /** FR-062. */
    @Bean
    DashboardService dashboardService(Platform platform) {
        return platform.dashboard();
    }

    /** FR-052, FR-071, FR-072. */
    @Bean
    SupportService supportService(Platform platform) {
        return platform.support();
    }

    /** SRS 6.9. */
    @Bean
    NotificationService notificationService(Platform platform) {
        return platform.notifications();
    }

    /** The test provider's payments (A-38); see {@link TestPaymentProvider}. */
    @Bean
    FakePaymentGateway testPayments(Platform platform) {
        return platform.paymentGateway();
    }

    /**
     * FR-065, A-38, A-43, A-44: PLATFORM_PAYMENTS_MODE=test offers Mobile Money and cards through the test provider, and
     * the name of a provider of the {@link PaymentProviderCatalogue} offers what that provider takes, for real money;
     * unset, nothing can be paid until a provider is chosen (SRS 20 item 57). Any other value stops the start-up.
     */
    @Bean
    PaymentOptions paymentOptions(Environment environment) {
        return PaymentOptions.forMode(environment.getProperty("platform.payments.mode", ""), PaymentProviderCatalogue.methodsByMode());
    }

    /**
     * A-43, A-44: when PLATFORM_PAYMENTS_MODE names a provider of the {@link PaymentProviderCatalogue}, payments go
     * through it, and it sends students back to PLATFORM_WEB_URL. A missing setting stops the start-up, so a site never offers a
     * payment it cannot take.
     */
    @Bean
    PaymentProviders paymentProviders(Platform platform, PaymentOptions options, Environment environment, Clock clock) {
        PaymentProviderCatalogue.forMode(options.provider()).ifPresent(entry -> {
            PaymentProviderCatalogue.required(environment, entry.mode(), "platform.web.url", "PLATFORM_WEB_URL");
            platform.paymentProviders().use(entry.connector().connect(environment, clock));
        });
        return platform.paymentProviders();
    }

    /**
     * SRS 9.3, A-37: files in Cloudflare R2, or another S3-compatible store, when PLATFORM_STORAGE_ENDPOINT,
     * PLATFORM_STORAGE_BUCKET, PLATFORM_STORAGE_ACCESS_KEY and PLATFORM_STORAGE_SECRET_KEY are set
     * (PLATFORM_STORAGE_REGION is "auto", R2's, unless set). Until then the rest works, and uploading or opening a
     * file answers 503.
     */
    @Bean
    FileStorageService fileStorageService(Clock clock, Environment environment) {
        String endpoint = environment.getProperty("platform.storage.endpoint", "");
        String bucket = environment.getProperty("platform.storage.bucket", "");
        String accessKey = environment.getProperty("platform.storage.access.key", "");
        String secretKey = environment.getProperty("platform.storage.secret.key", "");
        String region = environment.getProperty("platform.storage.region", "auto");
        FileStorage storage = Stream.of(endpoint, bucket, accessKey, secretKey).anyMatch(String::isBlank)
                ? new UnconfiguredFileStorage()
                : new S3FileStorage(URI.create(endpoint), bucket, region, accessKey, secretKey, clock);
        return new FileStorageService(storage, clock);
    }
}
