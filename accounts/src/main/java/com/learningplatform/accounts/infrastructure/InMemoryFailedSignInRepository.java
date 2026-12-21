package com.learningplatform.accounts.infrastructure;

import com.learningplatform.accounts.application.port.FailedSignInRepository;
import com.learningplatform.accounts.domain.ContactIdentifier;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class InMemoryFailedSignInRepository implements FailedSignInRepository {

    private record Failure(String contact, Instant at) {
    }

    private final List<Failure> store = new CopyOnWriteArrayList<>();

    @Override
    public void add(ContactIdentifier contact, Instant at) {
        store.add(new Failure(contact.value(), at));
    }

    @Override
    public List<Instant> after(ContactIdentifier contact, Instant moment) {
        return store.stream().filter(failure -> failure.contact().equals(contact.value()))
                .map(Failure::at).filter(at -> at.isAfter(moment)).sorted().toList();
    }

    @Override
    public void forget(ContactIdentifier contact) {
        store.removeIf(failure -> failure.contact().equals(contact.value()));
    }

    @Override
    public void forgetUntil(Instant moment) {
        store.removeIf(failure -> !failure.at().isAfter(moment));
    }
}
