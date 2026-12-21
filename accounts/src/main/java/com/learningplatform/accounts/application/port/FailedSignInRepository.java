package com.learningplatform.accounts.application.port;

import com.learningplatform.accounts.domain.ContactIdentifier;

import java.time.Instant;
import java.util.List;

/** When each contact gave a wrong password, kept only as long as it counts (SRS 7.3, A-47). */
public interface FailedSignInRepository {

    void add(ContactIdentifier contact, Instant at);

    /** The contact's failures later than this moment, oldest first. */
    List<Instant> after(ContactIdentifier contact, Instant moment);

    void forget(ContactIdentifier contact);

    /** Removes everyone's failures up to and including this moment. */
    void forgetUntil(Instant moment);
}
