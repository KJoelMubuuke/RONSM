package com.learningplatform.notifications.application.port;

import com.learningplatform.notifications.domain.Notification;
import com.learningplatform.notifications.api.NotificationId;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository {

    void save(Notification notification);

    Optional<Notification> findById(NotificationId id);

    List<Notification> findByRecipient(UserId recipient);

    /** A-50: removes the user's notifications when their account is erased. */
    void forget(UserId user);
}
