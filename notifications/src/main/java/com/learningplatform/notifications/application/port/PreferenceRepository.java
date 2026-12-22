package com.learningplatform.notifications.application.port;

import com.learningplatform.notifications.domain.NotificationPreferences;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Optional;

/** One entry per registered user; it doubles as the list of people an announcement goes to (A-34). */
public interface PreferenceRepository {

    void save(NotificationPreferences preferences);

    Optional<NotificationPreferences> find(UserId user);

    List<NotificationPreferences> findAll();

    /** A-50: removes the user's notification choices when their account is erased. */
    void forget(UserId user);
}
