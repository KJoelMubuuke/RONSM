package com.learningplatform.bootstrap;

import com.learningplatform.accounts.application.SecuritySettings;
import com.learningplatform.accounts.application.port.MessageSender;
import com.learningplatform.accounts.infrastructure.InMemoryMessageSender;
import org.springframework.core.env.Environment;

/**
 * How reset codes reach users (SRS 15, A-49). With PLATFORM_EMAIL_API_KEY (a Brevo API key) and PLATFORM_EMAIL_SENDER
 * (an address verified in Brevo) they are emailed, from PLATFORM_EMAIL_SENDER_NAME, "RONSM" unless set. Without a key
 * they stay on the server, as in the tests. A key without a sender stops the start, so no reset is silently lost.
 */
final class EmailDelivery {

    static final String RESET_PAGE = "/accounts/pages/reset-password/ResetPassword.html";

    private EmailDelivery() {
    }

    static MessageSender sender(Environment environment) {
        String key = environment.getProperty("platform.email.api-key", "").strip();
        if (key.isEmpty()) {
            return new InMemoryMessageSender();
        }
        String sender = environment.getProperty("platform.email.sender", "").strip();
        if (sender.isEmpty()) {
            throw new IllegalStateException("PLATFORM_EMAIL_API_KEY needs PLATFORM_EMAIL_SENDER, an address verified in Brevo");
        }
        return BrevoEmailSender.connect(key, sender, environment.getProperty("platform.email.sender-name", "RONSM").strip());
    }

    /** The reset page is on the web app's address, PLATFORM_WEB_URL, when it is set. */
    static SecuritySettings security(Environment environment) {
        String web = environment.getProperty("platform.web.url", "").strip();
        while (web.endsWith("/")) {
            web = web.substring(0, web.length() - 1);
        }
        return web.isEmpty() ? SecuritySettings.defaults() : SecuritySettings.defaults().withResetPage(web + RESET_PAGE);
    }
}
