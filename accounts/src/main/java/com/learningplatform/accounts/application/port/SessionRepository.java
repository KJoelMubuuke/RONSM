package com.learningplatform.accounts.application.port;

import com.learningplatform.accounts.domain.Session;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Optional;

public interface SessionRepository {

    void save(Session session);

    Optional<Session> findByToken(String token);

    List<Session> findByUser(UserId user);
}
