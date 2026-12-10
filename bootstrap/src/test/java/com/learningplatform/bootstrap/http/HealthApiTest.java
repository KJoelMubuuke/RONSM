package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The health check that the host and an uptime monitor call to see that the API is running (SRS 7.2
 * availability, 7.3 "maintain monitoring"). It needs no account, and it does not use the database, so frequent
 * checks do not keep a sleeping database awake.
 */
class HealthApiTest extends ApiTest {

    @Test
    void anyoneCanSeeThatTheApiIsRunning() {
        Http.Reply reply = http.get("/api/health", null);

        assertEquals(200, reply.status());
        assertEquals("UP", reply.text("status"));
    }
}
