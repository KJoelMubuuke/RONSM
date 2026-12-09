package com.learningplatform.content.domain.paper;

import com.learningplatform.content.api.QuestionPaperId;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.ExaminationType;
import org.junit.jupiter.api.Test;

import java.time.Year;

import static com.learningplatform.content.domain.TestData.CREATOR;
import static com.learningplatform.content.domain.TestData.NOW;
import static com.learningplatform.content.domain.TestData.UGX_1000;
import static com.learningplatform.content.domain.TestData.detailsWithoutTopic;
import static com.learningplatform.content.domain.TestData.pdf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestionPaperTest {

    private static QuestionPaper paper(ExaminationType type, Year year) {
        return new QuestionPaper(QuestionPaperId.generate(), detailsWithoutTopic("Physics Paper 1"), type, year, pdf(), CREATOR, NOW);
    }

    /** SRS 2.2 ("Question Papers: Free"), 6.4, 22 #52 ("Keep question papers free"). */
    @Test
    void questionPapersAreAlwaysFree() {
        QuestionPaper paper = paper(ExaminationType.PAST_PAPER, Year.of(2023));

        assertThrows(IllegalArgumentException.class, () -> paper.makePremium(UGX_1000, NOW));
        assertEquals(AccessLevel.FREE, paper.accessLevel());
    }

    /** FR-035, SRS 13.1: free papers can be downloaded for offline use. */
    @Test
    void questionPapersCanBeDownloaded() {
        assertTrue(paper(ExaminationType.PAST_PAPER, Year.of(2023)).isDownloadable());
    }

    /** FR-033: "filter papers by year where applicable"; a practice paper has no exam year. */
    @Test
    void theYearIsOptional() {
        assertTrue(paper(ExaminationType.PRACTICE_PAPER, null).year().isEmpty());
        assertEquals(Year.of(2023), paper(ExaminationType.PAST_PAPER, Year.of(2023)).year().orElseThrow());
    }
}
