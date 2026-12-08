package com.learningplatform.support.domain;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import com.learningplatform.support.api.SupportRequestId;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SupportRequestTest {

    private static final Instant NOW = Instant.parse("2026-03-01T08:00:00Z");
    private static final Instant LATER = NOW.plus(Duration.ofHours(3));
    private static final UserId STUDENT = UserId.generate();
    private static final UserId ADMIN = UserId.generate();
    private static final ResourceRef GUIDE = new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID());

    private static SupportRequest feedback(String message) {
        return new SupportRequest(SupportRequestId.generate(), STUDENT, SupportCategory.FEEDBACK, message, null, NOW);
    }

    @Test
    void aNewRequestIsOpen() {
        SupportRequest request = feedback("  More chemistry lessons please  ");

        assertEquals(SupportStatus.OPEN, request.status());
        assertEquals("More chemistry lessons please", request.message());
        assertEquals(Optional.empty(), request.relatedResource());
        assertEquals(NOW, request.submittedAt());
    }

    @Test
    void aRequestMustSaySomething() {
        assertThrows(IllegalArgumentException.class, () -> feedback("   "));
        assertThrows(NullPointerException.class, () -> feedback(null));
    }

    @Test
    void aGuideErrorMustNameThePremiumGuide() { // FR-052
        SupportRequest report = new SupportRequest(SupportRequestId.generate(), STUDENT, SupportCategory.GUIDE_ERROR,
                "Question 3 answer is wrong", GUIDE, NOW);

        assertEquals(Optional.of(GUIDE), report.relatedResource());
        assertThrows(IllegalArgumentException.class, () -> new SupportRequest(SupportRequestId.generate(), STUDENT,
                SupportCategory.GUIDE_ERROR, "Wrong answer", null, NOW));
        assertThrows(IllegalArgumentException.class, () -> new SupportRequest(SupportRequestId.generate(), STUDENT,
                SupportCategory.GUIDE_ERROR, "Wrong answer",
                new ResourceRef(ResourceType.QUESTION_PAPER, UUID.randomUUID()), NOW));
    }

    @Test
    void resolvingRecordsWhoResolvedItHowAndWhen() {
        SupportRequest request = feedback("The app is slow");

        request.resolve(ADMIN, "Fixed in version 1.1", LATER);

        assertEquals(SupportStatus.RESOLVED, request.status());
        assertEquals(Optional.of(new Resolution(ADMIN, "Fixed in version 1.1", LATER)), request.resolution());
    }

    @Test
    void aResolutionMustExplainWhatWasDone() {
        assertThrows(IllegalArgumentException.class, () -> feedback("Slow").resolve(ADMIN, " ", LATER));
    }

    @Test
    void aResolvedRequestCannotBeResolvedAgain() {
        SupportRequest request = feedback("Slow");
        request.resolve(ADMIN, "Fixed", LATER);

        assertThrows(IllegalStateException.class, () -> request.resolve(ADMIN, "Fixed again", LATER));
    }
}
