package com.learningplatform.bootstrap;

import com.learningplatform.accounts.infrastructure.InMemoryMessageSender;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** SRS 15, A-49: reset codes go by email once PLATFORM_EMAIL_API_KEY and PLATFORM_EMAIL_SENDER are set. */
class EmailDeliveryTest {

    @Test
    void withoutAKeyMessagesStayOnTheServer() { // tests and a computer with no email service
        assertInstanceOf(InMemoryMessageSender.class, EmailDelivery.sender(new MockEnvironment()));
    }

    @Test
    void aKeyWithoutTheVerifiedSenderStopsTheStart() {
        MockEnvironment environment = new MockEnvironment().withProperty("platform.email.api-key", "xkeysib-test");

        assertThrows(IllegalStateException.class, () -> EmailDelivery.sender(environment));
    }

    @Test
    void withAKeyAndASenderEmailGoesThroughBrevo() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("platform.email.api-key", "xkeysib-test")
                .withProperty("platform.email.sender", "no-reply@ronsm.example");

        assertInstanceOf(BrevoEmailSender.class, EmailDelivery.sender(environment));
    }

    @Test
    void theResetPageIsOnTheWebAppsAddress() {
        MockEnvironment environment = new MockEnvironment().withProperty("platform.web.url", "https://ronsm.example/");

        assertEquals(Optional.of("https://ronsm.example/accounts/pages/reset-password/ResetPassword.html"),
                EmailDelivery.security(environment).resetPage());
        assertEquals(Optional.empty(), EmailDelivery.security(new MockEnvironment()).resetPage());
    }
}
