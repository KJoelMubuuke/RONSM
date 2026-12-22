package com.learningplatform.support.application;

import com.learningplatform.sharedkernel.UserId;
import com.learningplatform.content.api.ContentCatalog;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.AuditTrail;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.support.api.SupportRequestId;
import com.learningplatform.support.application.port.SupportRequestRepository;
import com.learningplatform.support.domain.SupportRequest;
import com.learningplatform.support.domain.SupportStatus;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Feedback and support (FR-052, FR-071, SRS 4.3, 14.1). */
public final class SupportService {

    private final SupportRequestRepository requests;
    private final ContentCatalog catalog;
    private final AuditTrail audit;
    private final Clock clock;

    public SupportService(SupportRequestRepository requests, ContentCatalog catalog, AuditTrail audit, Clock clock) {
        this.requests = Objects.requireNonNull(requests);
        this.catalog = Objects.requireNonNull(catalog);
        this.audit = Objects.requireNonNull(audit);
        this.clock = Objects.requireNonNull(clock);
    }

    /** Any signed-in user may ask for help or give feedback. */
    public SupportRequestId submit(Actor actor, NewSupportRequest command) {
        if (command.relatedResource() != null && catalog.find(command.relatedResource()).isEmpty()) {
            throw new NotFoundException("No resource " + command.relatedResource());
        }
        SupportRequest request = new SupportRequest(SupportRequestId.generate(), actor.userId(), command.category(),
                command.message(), command.relatedResource(), clock.instant());
        requests.save(request);
        return request.id();
    }

    public SupportRequestView request(Actor actor, SupportRequestId id) {
        SupportRequest request = require(id);
        if (!actor.isAdministrator() && !request.requester().equals(actor.userId())) {
            throw new AccessDeniedException("Only its author or an administrator may read support request " + id.value());
        }
        return SupportRequestView.of(request);
    }

    public List<SupportRequestView> myRequests(Actor actor) {
        return requests.findByRequester(actor.userId()).stream()
                .sorted(Comparator.comparing(SupportRequest::submittedAt).reversed())
                .map(SupportRequestView::of)
                .toList();
    }

    /** The administrator's queue, oldest first. */
    public List<SupportRequestView> openRequests(Actor actor) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        return requests.findAll().stream()
                .filter(request -> request.status() == SupportStatus.OPEN)
                .sorted(Comparator.comparing(SupportRequest::submittedAt))
                .map(SupportRequestView::of)
                .toList();
    }

    public void resolve(Actor actor, SupportRequestId id, String note) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        SupportRequest request = require(id);
        request.resolve(actor.userId(), note, clock.instant());
        requests.save(request);
        audit.record(new AuditEntry(actor.userId(), "RESOLVE_SUPPORT_REQUEST", id.value().toString(), clock.instant()));
    }

    private SupportRequest require(SupportRequestId id) {
        return requests.findById(id).orElseThrow(() -> new NotFoundException("No support request " + id.value()));
    }

    /** A-50: the account was erased, so the user's support requests go too. */
    public void forget(UserId user) {
        requests.forget(user);
    }
}
