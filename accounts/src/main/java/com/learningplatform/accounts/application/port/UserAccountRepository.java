package com.learningplatform.accounts.application.port;

import com.learningplatform.accounts.domain.ContactIdentifier;
import com.learningplatform.accounts.domain.UserAccount;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface UserAccountRepository {

    void save(UserAccount account);

    Optional<UserAccount> findById(UserId id);

    Optional<UserAccount> findByContact(ContactIdentifier contact);

    List<UserAccount> findAll();

    /** A-11: accounts whose deletion was requested before this moment. */
    List<UserAccount> findDeletionsRequestedBefore(Instant moment);

    /** A-50: student accounts last used before this moment. Staff are never erased for being away. */
    List<UserAccount> findStudentsLastActiveBefore(Instant moment);

    /** Erases the account, with its preferred subjects, sessions and reset codes. */
    void delete(UserId id);
}
