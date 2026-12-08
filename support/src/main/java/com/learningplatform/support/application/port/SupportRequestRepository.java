package com.learningplatform.support.application.port;

import com.learningplatform.sharedkernel.UserId;
import com.learningplatform.support.api.SupportRequestId;
import com.learningplatform.support.domain.SupportRequest;

import java.util.List;
import java.util.Optional;

public interface SupportRequestRepository {

    void save(SupportRequest request);

    Optional<SupportRequest> findById(SupportRequestId id);

    List<SupportRequest> findByRequester(UserId requester);

    List<SupportRequest> findAll();
}
