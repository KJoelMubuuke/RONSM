package com.learningplatform.accounts.application.port;

import com.learningplatform.accounts.domain.ContactIdentifier;

/** Port: sends a message by email or SMS (SRS 15, "Email or SMS service: verification and support messages"). */
@FunctionalInterface
public interface MessageSender {
    void send(ContactIdentifier to, String text);
}
