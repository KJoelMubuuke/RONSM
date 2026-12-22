package com.learningplatform.entitlements.application.port;

import com.learningplatform.entitlements.domain.Entitlement;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Optional;

public interface EntitlementRepository {

    void save(Entitlement entitlement);

    Optional<Entitlement> findBySource(String sourceReference);

    List<Entitlement> findByUser(UserId user);

    List<Entitlement> findByResource(ResourceRef resource);

    /** A-50: removes the user's access to paid resources when their account is erased. */
    void forget(UserId user);
}
