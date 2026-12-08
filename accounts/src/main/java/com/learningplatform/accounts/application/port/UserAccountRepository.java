package com.learningplatform.accounts.application.port;

import com.learningplatform.accounts.domain.ContactIdentifier;
import com.learningplatform.accounts.domain.UserAccount;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Optional;

public interface UserAccountRepository {

    void save(UserAccount account);

    Optional<UserAccount> findById(UserId id);

    Optional<UserAccount> findByContact(ContactIdentifier contact);

    List<UserAccount> findAll();
}
