package com.learningplatform.bootstrap.storage;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import com.learningplatform.support.api.SupportRequestId;
import com.learningplatform.support.domain.SupportCategory;
import com.learningplatform.support.domain.SupportRequest;
import com.learningplatform.support.infrastructure.JdbcSupportRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Support requests in PostgreSQL (SRS 4.3, FR-052, FR-071). */
class PostgresSupportStorageTest {

    private static final Instant NOW = Instant.parse("2026-03-01T08:00:00Z");

    private final JdbcSupportRequestRepository requests = new JdbcSupportRequestRepository(TestDatabase.jdbc());
    private final UserId student = UserId.generate();

    @BeforeEach
    void startEmpty() {
        TestDatabase.reset();
    }

    private SupportRequest guideError(UserId requester) {
        return new SupportRequest(SupportRequestId.generate(), requester, SupportCategory.GUIDE_ERROR, "Answer 4 is wrong",
                new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID()), NOW);
    }

    @Test
    void aRequestComesBackWithEveryField() {
        SupportRequest request = guideError(student);

        requests.save(request);

        assertThat(requests.findById(request.id())).get().usingRecursiveComparison().isEqualTo(request);
    }

    @Test
    void aRequestWithoutAResourceComesBack() {
        SupportRequest request = new SupportRequest(SupportRequestId.generate(), student, SupportCategory.FEEDBACK,
                "More chemistry lessons please", null, NOW);

        requests.save(request);

        assertThat(requests.findById(request.id())).get().usingRecursiveComparison().isEqualTo(request);
    }

    @Test
    void theResolutionIsKept() {
        SupportRequest request = guideError(student);
        requests.save(request);

        request.resolve(UserId.generate(), "Corrected question 4", NOW.plusSeconds(3600));
        requests.save(request);

        assertThat(requests.findById(request.id())).get().usingRecursiveComparison().isEqualTo(request);
        assertThat(requests.findAll()).hasSize(1);
    }

    @Test
    void requestsAreFoundByRequester() {
        SupportRequest first = guideError(student);
        SupportRequest second = guideError(student);
        requests.save(first);
        requests.save(second);
        requests.save(guideError(UserId.generate()));

        assertThat(requests.findByRequester(student)).usingRecursiveFieldByFieldElementComparator()
                .containsExactlyInAnyOrder(first, second);
        assertThat(requests.findAll()).hasSize(3);
    }

    @Test
    void anUnknownIdFindsNothing() {
        assertThat(requests.findById(SupportRequestId.generate())).isEmpty();
    }
}
