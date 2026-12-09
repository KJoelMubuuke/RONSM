package com.learningplatform.bootstrap;

import com.learningplatform.restapi.RestApiConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/**
 * Starts the whole system: {@code java -jar bootstrap/target/bootstrap-0.1.0-SNAPSHOT.jar}.
 * <p>
 * Spring Boot runs the web server and holds the objects that {@link PlatformConfiguration} hands it. The modules
 * themselves do not know Spring.
 */
@SpringBootApplication
@Import(RestApiConfiguration.class)
public class LearningPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(LearningPlatformApplication.class, args);
    }
}
