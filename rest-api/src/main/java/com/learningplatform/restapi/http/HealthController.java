package com.learningplatform.restapi.http;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tells the host and an uptime monitor that the API is running (SRS 7.2 availability, 7.3 "maintain
 * monitoring"). Open to anyone, and it never uses the database: a monitor calls it every few minutes, and a
 * free database that sleeps when idle should be left asleep.
 */
@RestController
@Transactional(propagation = Propagation.NEVER) // no database transaction, so no database connection
class HealthController {

    public record Health(String status) {
    }

    @GetMapping("/api/health")
    Health health() {
        return new Health("UP");
    }
}
