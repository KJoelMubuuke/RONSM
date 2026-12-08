package com.learningplatform.accounts.infrastructure;

import com.learningplatform.accounts.application.port.MessageSender;
import com.learningplatform.accounts.domain.ContactIdentifier;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Stand-in for the email/SMS service (SRS 15): keeps messages in a list you can inspect while debugging. */
public final class InMemoryMessageSender implements MessageSender {

    public record SentMessage(String to, String text) {
    }

    private final List<SentMessage> sent = new CopyOnWriteArrayList<>();

    @Override
    public void send(ContactIdentifier to, String text) {
        sent.add(new SentMessage(to.value(), text));
    }

    public List<SentMessage> sent() {
        return List.copyOf(sent);
    }
}
