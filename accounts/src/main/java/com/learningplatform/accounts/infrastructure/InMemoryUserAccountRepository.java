package com.learningplatform.accounts.infrastructure;

import java.time.Instant;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.accounts.application.port.UserAccountRepository;
import com.learningplatform.accounts.domain.ContactIdentifier;
import com.learningplatform.accounts.domain.UserAccount;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryUserAccountRepository implements UserAccountRepository {

    private final Map<UserId, UserAccount> store = new ConcurrentHashMap<>();

    @Override
    public void save(UserAccount account) {
        store.put(account.id(), account);
    }

    @Override
    public Optional<UserAccount> findById(UserId id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public Optional<UserAccount> findByContact(ContactIdentifier contact) {
        return store.values().stream().filter(account -> account.contact().equals(contact)).findFirst();
    }

    @Override
    public List<UserAccount> findAll() {
        return List.copyOf(store.values());
    }

    @Override
    public List<UserAccount> findDeletionsRequestedBefore(Instant moment) {
        return store.values().stream()
                .filter(account -> account.deletionRequestedAt().filter(moment::isAfter).isPresent())
                .toList();
    }

    @Override
    public List<UserAccount> findStudentsLastActiveBefore(Instant moment) {
        return store.values().stream()
                .filter(account -> account.role() == Role.STUDENT && account.lastActiveAt().isBefore(moment))
                .toList();
    }

    @Override
    public void delete(UserId id) {
        store.remove(id);
    }
}
