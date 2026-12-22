package com.learningplatform.bootstrap;

import com.learningplatform.restapi.RestApiConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Starts the whole system: {@code java -jar bootstrap/target/bootstrap-0.1.0-SNAPSHOT.jar}.
 * <p>
 * Spring Boot runs the web server and holds the objects that {@link PlatformConfiguration} hands it. The modules
 * themselves do not know Spring.
 */
@SpringBootApplication
@Import(RestApiConfiguration.class)
@EnableScheduling // RetentionSchedule
public class LearningPlatformApplication {

    public static void main(String[] args) {
        useDatabaseAddressAsGiven();
        SpringApplication.run(LearningPlatformApplication.class, args);
    }

    /** SPRING_DATASOURCE_URL may be pasted as the database host shows it ({@link DatabaseUrl}). */
    private static void useDatabaseAddressAsGiven() {
        String given = System.getenv("SPRING_DATASOURCE_URL");
        if (given == null || given.isBlank()) {
            return;
        }
        DatabaseUrl database = DatabaseUrl.from(given,
                System.getenv("SPRING_DATASOURCE_USERNAME"), System.getenv("SPRING_DATASOURCE_PASSWORD"));
        System.setProperty("spring.datasource.url", database.url()); // system properties come before the environment
        if (database.username() != null) {
            System.setProperty("spring.datasource.username", database.username());
        }
        if (database.password() != null) {
            System.setProperty("spring.datasource.password", database.password());
        }
        System.out.println("Database: " + database.describe());
    }
}
