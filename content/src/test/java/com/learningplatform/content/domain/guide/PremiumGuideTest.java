package com.learningplatform.content.domain.guide;

import com.learningplatform.content.api.PremiumGuideId;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.DocumentFile;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.sharedkernel.Money;
import org.junit.jupiter.api.Test;

import static com.learningplatform.content.domain.TestData.CREATOR;
import static com.learningplatform.content.domain.TestData.NOW;
import static com.learningplatform.content.domain.TestData.UGX_1000;
import static com.learningplatform.content.domain.TestData.detailsWithoutTopic;
import static com.learningplatform.content.domain.TestData.pdf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PremiumGuideTest {

    private static PremiumGuide guide(QuestionPaperId paper, DocumentFile preview) {
        return new PremiumGuide(PremiumGuideId.generate(), detailsWithoutTopic("Physics Paper 1 - worked solutions"),
                paper, pdf(), preview, CREATOR, NOW);
    }

    /** SRS 2.2: "Premium Guides: Paid". */
    @Test
    void premiumGuidesAreAlwaysPaid() {
        PremiumGuide guide = guide(null, null);

        assertThrows(IllegalArgumentException.class, () -> guide.makeFree(NOW));
        assertEquals(AccessLevel.PREMIUM, guide.accessLevel());
    }

    /** A-53: a new guide costs UGX 2,000 until an administrator gives it another price (FR-049). */
    @Test
    void aNewGuideCostsTwoThousandShillings() {
        PremiumGuide guide = guide(null, null);

        assertEquals(Money.of(2000, "UGX"), guide.price().orElseThrow());
        guide.setPrice(UGX_1000, NOW);
        assertEquals(UGX_1000, guide.price().orElseThrow());
    }

    /** FR-049: an administrator sets the price; then the guide can be published. */
    @Test
    void aGuideCanBePublishedOnceItHasAPrice() {
        PremiumGuide guide = guide(null, null);
        guide.setPrice(UGX_1000, NOW);
        guide.confirmDistributionRights(NOW);
        guide.submitForReview();
        guide.approve();

        guide.publish(NOW);

        assertEquals(PublicationStatus.PUBLISHED, guide.status());
        assertEquals(UGX_1000, guide.price().orElseThrow());
    }

    /** FR-039, SRS 8.4: a guide can be linked to the question paper it solves. */
    @Test
    void aGuideMayBelongToAQuestionPaper() {
        QuestionPaperId paper = QuestionPaperId.generate();

        assertEquals(paper, guide(paper, null).questionPaper().orElseThrow());
        assertTrue(guide(null, null).questionPaper().isEmpty());
    }

    /** FR-043 / SRS 11.1: a free preview of selected portions is optional. */
    @Test
    void thePreviewIsOptional() {
        DocumentFile preview = pdf();

        assertEquals(preview.location(), guide(null, preview).previewLocation().orElseThrow());
        assertTrue(guide(null, null).previewLocation().isEmpty());
    }

    @Test
    void guidesCanBeDownloadedOnceAccessIsGranted() {
        assertTrue(guide(null, null).isDownloadable());
    }
}
