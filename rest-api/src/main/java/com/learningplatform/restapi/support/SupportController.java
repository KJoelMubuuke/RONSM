package com.learningplatform.restapi.support;

import com.learningplatform.restapi.content.ResourcePaths;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.support.api.SupportRequestId;
import com.learningplatform.support.application.NewSupportRequest;
import com.learningplatform.support.application.SupportRequestView;
import com.learningplatform.support.application.SupportService;
import com.learningplatform.support.api.SupportCategory;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

import static com.learningplatform.restapi.http.Fields.id;
import static com.learningplatform.restapi.http.Fields.oneOf;
import static com.learningplatform.restapi.http.Fields.required;

/**
 * Help, support requests and feedback (FR-052, FR-071, FR-072, SRS 14.1). Any signed-in user asks; only the author
 * and administrators read a request; administrators work through the open queue and resolve requests.
 */
@RestController
@Transactional // one request, one transaction: a request that fails part-way keeps none of its changes
@RequestMapping("/api/support/requests")
class SupportController {

    /** {@code resourceKind} and {@code resourceId} name the resource the request is about, if any (FR-072). */
    public record NewRequest(String category, String message, String resourceKind, String resourceId) {
    }

    public record Created(String id) {
    }

    public record Resolution(String note) {
    }

    public record Request(String id, String requesterId, String category, String message, String resource,
                          String status, String submittedAt, String resolution, String resolvedAt) {

        static Request from(SupportRequestView view) {
            return new Request(view.id().value().toString(), view.requester().value().toString(), view.category().name(),
                    view.message(), view.relatedResource().map(ResourcePaths::path).orElse(null), view.status().name(),
                    view.submittedAt().toString(), view.resolution().orElse(null),
                    view.resolvedAt().map(Instant::toString).orElse(null));
        }
    }

    private final SupportService support;

    SupportController(SupportService support) {
        this.support = support;
    }

    /** FR-052, FR-071: 201 with the new request's id. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Created submit(Actor actor, @RequestBody NewRequest body) {
        ResourceRef about = body.resourceKind() == null ? null
                : ResourcePaths.ref(body.resourceKind(), required(body.resourceId(), "resourceId"));
        SupportRequestId id = support.submit(actor, new NewSupportRequest(
                oneOf(SupportCategory.class, body.category(), "category"), required(body.message(), "message"), about));
        return new Created(id.value().toString());
    }

    /** FR-071: the user's own requests, the newest first. */
    @GetMapping("/mine")
    List<Request> mine(Actor actor) {
        return support.myRequests(actor).stream().map(Request::from).toList();
    }

    /** SRS 14.1: the administrators' queue of open requests, the oldest first. */
    @GetMapping
    List<Request> open(Actor actor) {
        return support.openRequests(actor).stream().map(Request::from).toList();
    }

    @GetMapping("/{id}")
    Request one(Actor actor, @PathVariable String id) {
        return Request.from(support.request(actor, new SupportRequestId(id(id, "id"))));
    }

    /** FR-072, SRS 14.1: the note says what was done; the student reads it with the request. */
    @PostMapping("/{id}/resolve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resolve(Actor actor, @PathVariable String id, @RequestBody Resolution body) {
        support.resolve(actor, new SupportRequestId(id(id, "id")), required(body.note(), "note"));
    }
}
