package com.learningplatform.support.application;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.ContentCatalog;
import com.learningplatform.content.api.ContentQuery;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;
import com.learningplatform.support.api.SupportRequestId;
import com.learningplatform.support.domain.SupportCategory;
import com.learningplatform.support.domain.SupportStatus;
import com.learningplatform.support.infrastructure.InMemorySupportRequestRepository;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** FR-052, FR-071, SRS 4.3 and 14.1 "Feedback and support". */
class SupportServiceTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T08:00:00Z"));
    private final List<AuditEntry> audit = new ArrayList<>();
    private final ResourceRef guide = new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID());
    private final ContentCatalog catalog = new ContentCatalog() {
        @Override
        public Optional<ResourceSummary> find(ResourceRef ref) {
            if (!ref.equals(guide)) {
                return Optional.empty();
            }
            return Optional.of(new ResourceSummary(guide, "Maths 2023 solutions", "", PublicationStatus.PUBLISHED,
                    EducationLevelId.generate(), SubjectId.generate(), Optional.empty(), AccessLevel.PREMIUM,
                    Optional.of(Money.of(5000, "UGX")), "Original", Optional.of(clock.instant()), clock.instant(),
                    false, true, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                    Optional.empty(), false, Optional.empty(), false));
        }

        @Override
        public List<ResourceSummary> search(ContentQuery query) {
            return List.of();
        }
    };
    private final SupportService support = new SupportService(new InMemorySupportRequestRepository(), catalog,
            audit::add, clock);

    private final Actor student = new Actor(UserId.generate(), Role.STUDENT);
    private final Actor otherStudent = new Actor(UserId.generate(), Role.STUDENT);
    private final Actor admin = new Actor(UserId.generate(), Role.ADMINISTRATOR);

    private SupportRequestId submit(Actor actor, SupportCategory category, String message, ResourceRef about) {
        clock.advance(Duration.ofMinutes(1));
        return support.submit(actor, new NewSupportRequest(category, message, about));
    }

    @Test
    void aStudentReportsAnErrorInAGuide() { // FR-052
        SupportRequestId id = submit(student, SupportCategory.GUIDE_ERROR, "Answer 4b is wrong", guide);

        SupportRequestView request = support.request(student, id);
        assertEquals(SupportCategory.GUIDE_ERROR, request.category());
        assertEquals(Optional.of(guide), request.relatedResource());
        assertEquals(SupportStatus.OPEN, request.status());
    }

    @Test
    void aStudentReportsAPaymentProblem() { // FR-071
        SupportRequestId id = submit(student, SupportCategory.PAYMENT_PROBLEM, "Paid with MM-42 but no guide", guide);

        assertEquals(SupportCategory.PAYMENT_PROBLEM, support.request(student, id).category());
    }

    @Test
    void aReportedResourceMustExist() {
        ResourceRef unknown = new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID());

        assertThrows(NotFoundException.class, () -> submit(student, SupportCategory.GUIDE_ERROR, "Wrong", unknown));
    }

    @Test
    void studentsSeeTheirOwnRequestsNewestFirst() {
        SupportRequestId first = submit(student, SupportCategory.FEEDBACK, "Great app", null);
        SupportRequestId second = submit(student, SupportCategory.GENERAL, "How do I change my level?", null);
        submit(otherStudent, SupportCategory.FEEDBACK, "Love it", null);

        assertEquals(List.of(second, first), support.myRequests(student).stream().map(SupportRequestView::id).toList());
    }

    @Test
    void aRequestIsVisibleToItsAuthorAndToAdministratorsOnly() {
        SupportRequestId id = submit(student, SupportCategory.FEEDBACK, "Great app", null);

        assertEquals(id, support.request(admin, id).id());
        assertThrows(AccessDeniedException.class, () -> support.request(otherStudent, id));
        assertThrows(NotFoundException.class, () -> support.request(admin, SupportRequestId.generate()));
    }

    @Test
    void administratorsWorkThroughOpenRequestsOldestFirst() { // SRS 4.3
        SupportRequestId first = submit(student, SupportCategory.FEEDBACK, "Great app", null);
        SupportRequestId second = submit(otherStudent, SupportCategory.GUIDE_ERROR, "Typo", guide);
        SupportRequestId third = submit(student, SupportCategory.GENERAL, "Help", null);
        support.resolve(admin, second, "Corrected the typo");

        assertEquals(List.of(first, third), support.openRequests(admin).stream().map(SupportRequestView::id).toList());
    }

    @Test
    void resolvingARequestIsAudited() { // SRS 7.3
        SupportRequestId id = submit(student, SupportCategory.FEEDBACK, "Great app", null);

        support.resolve(admin, id, "Thanked the student");

        assertEquals(SupportStatus.RESOLVED, support.request(student, id).status());
        assertEquals(Optional.of("Thanked the student"), support.request(student, id).resolution());
        assertEquals(List.of(new AuditEntry(admin.userId(), "RESOLVE_SUPPORT_REQUEST", id.value().toString(),
                clock.instant())), audit);
    }

    @Test
    void onlyAdministratorsManageRequests() {
        SupportRequestId id = submit(student, SupportCategory.FEEDBACK, "Great app", null);

        assertThrows(AccessDeniedException.class, () -> support.openRequests(student));
        assertThrows(AccessDeniedException.class, () -> support.resolve(student, id, "Done"));
    }
}
