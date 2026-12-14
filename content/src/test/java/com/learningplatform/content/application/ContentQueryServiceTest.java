package com.learningplatform.content.application;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.ContentQuery;
import com.learningplatform.content.api.MaterialType;
import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Year;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContentQueryServiceTest {

    private final ContentFixture fx = new ContentFixture();
    private final ContentQueryService queries = fx.queries;

    private static List<String> titles(List<ResourceSummary> results) {
        return results.stream().map(ResourceSummary::title).toList();
    }

    @Nested
    class Lessons {

        /** FR-010: browse lessons by subject and education level. */
        @Test
        void lessonsAreBrowsedBySubjectAndLevel() {
            fx.publishedFreeLesson("Ohm's law");
            fx.publishedMaterial("Circuit symbols", MaterialType.DIAGRAM, AccessLevel.FREE);

            List<ResourceSummary> results = queries.search(
                    ContentQuery.everything().ofType(ResourceType.LESSON).inSubject(fx.physics).atLevel(fx.s4));

            assertEquals(List.of("Ohm's law"), titles(results));
            assertTrue(queries.search(ContentQuery.everything().ofType(ResourceType.LESSON).atLevel(fx.s6)).isEmpty());
        }

        /** FR-011. */
        @Test
        void lessonsAreFilteredByTopic() {
            fx.publishedFreeLesson("Ohm's law");

            assertEquals(1, queries.search(ContentQuery.everything().onTopic(fx.electricity)).size());
            assertTrue(queries.search(ContentQuery.everything().onTopic(fx.probability)).isEmpty());
        }

        /** FR-012: title, subject, level, topic, duration and access status are displayed. */
        @Test
        void aLessonSummaryShowsWhatTheAppDisplays() {
            ResourceRef lesson = fx.publishedPremiumLesson("Circuits masterclass", Money.of(2000, "UGX"));

            ResourceSummary summary = queries.find(lesson).orElseThrow();

            assertEquals("Circuits masterclass", summary.title());
            assertEquals(fx.physics, summary.subject());
            assertEquals(fx.s4, summary.educationLevel());
            assertEquals(fx.electricity, summary.topic().orElseThrow());
            assertEquals(Duration.ofMinutes(15), summary.duration().orElseThrow());
            assertEquals(AccessLevel.PREMIUM, summary.accessLevel());
        }

        /** FR-038: only published resources reach students. */
        @Test
        void onlyPublishedResourcesAppear() {
            fx.draftLesson("Draft", AccessLevel.FREE);
            fx.publishedFreeLesson("Published");

            assertEquals(List.of("Published"), titles(queries.search(ContentQuery.everything())));
        }
    }

    @Nested
    class QuestionPapersAndGuides {

        /** FR-031, FR-032, FR-033. */
        @Test
        void papersAreFilteredBySubjectLevelAndYear() {
            fx.publishedPaper("Maths 2022", fx.s4, fx.mathematics, Year.of(2022));
            fx.publishedPaper("Maths 2023", fx.s4, fx.mathematics, Year.of(2023));
            fx.publishedPaper("Physics 2023", fx.s4, fx.physics, Year.of(2023));

            List<ResourceSummary> results = queries.search(ContentQuery.everything()
                    .ofType(ResourceType.QUESTION_PAPER).inSubject(fx.mathematics).atLevel(fx.s4).inYear(Year.of(2023)));

            assertEquals(List.of("Maths 2023"), titles(results));
        }

        /** FR-036: display subject, level, year and source. */
        @Test
        void aPaperSummaryShowsYearAndSource() {
            QuestionPaperId paper = fx.publishedPaper("Maths 2023", fx.s4, fx.mathematics, Year.of(2023));

            ResourceSummary summary = queries.find(paper.toRef()).orElseThrow();

            assertEquals(Year.of(2023), summary.year().orElseThrow());
            assertEquals("UNEB", summary.source());
            assertEquals(AccessLevel.FREE, summary.accessLevel());
        }

        /** SRS 13.3: a document's summary carries its file size, so it is seen before downloading; a lesson has none. */
        @Test
        void aDocumentSummaryCarriesItsFileSize() {
            QuestionPaperId paper = fx.publishedPaper("Maths 2023", fx.s4, fx.mathematics, Year.of(2023));
            ResourceRef lesson = fx.publishedFreeLesson("Ohm's law");

            assertEquals(120_000L, queries.find(paper.toRef()).orElseThrow().sizeBytes().orElseThrow());
            assertTrue(queries.find(lesson).orElseThrow().sizeBytes().isEmpty());
        }

        /** FR-017: a lesson's summary says whether it has a transcript, so the player offers it only then. */
        @Test
        void aLessonSummarySaysWhetherItHasATranscript() {
            ResourceRef with = fx.publishedLessonWithTranscript("Ohm's law", AccessLevel.FREE);
            ResourceRef without = fx.publishedFreeLesson("Circuits");

            assertTrue(queries.find(with).orElseThrow().transcriptAvailable());
            assertFalse(queries.find(without).orElseThrow().transcriptAvailable());
        }

        /** FR-039: the paper page links to its premium guide(s); SRS 10.2: there may be several. */
        @Test
        void aPaperLinksToItsGuides() {
            QuestionPaperId paper = fx.publishedPaper("Maths 2023", fx.s6, fx.mathematics, Year.of(2023));
            fx.publishedGuide("Maths 2023 - full solutions", paper, Money.of(1000, "UGX"));
            fx.publishedGuide("Maths 2023 - exam tips", paper, Money.of(500, "UGX"));
            fx.publishedGuide("Unrelated guide", null, Money.of(500, "UGX"));

            assertEquals(Set.of("Maths 2023 - full solutions", "Maths 2023 - exam tips"),
                    Set.copyOf(titles(queries.guidesFor(paper))));
        }

        /** FR-041, FR-042, FR-064: the guide library shows the price before purchase. */
        @Test
        void guidesShowTheirPriceBeforePurchase() {
            fx.publishedGuide("Solutions", null, Money.of(1000, "UGX"));

            ResourceSummary guide = queries.search(ContentQuery.everything().ofType(ResourceType.PREMIUM_GUIDE)).getFirst();

            assertEquals(Money.of(1000, "UGX"), guide.price().orElseThrow());
            assertTrue(guide.previewAvailable());
        }
    }

    @Nested
    class SearchAndDiscovery {

        /** FR-040, FR-053, FR-054: one search returns lessons, notes, papers and guides. */
        @Test
        void keywordSearchCoversEveryResourceType() {
            fx.publishedFreeLesson("Electric circuits");
            fx.publishedMaterial("Circuits summary", MaterialType.SUMMARY, AccessLevel.FREE);
            fx.publishedPaper("Circuits test 2023", fx.s4, fx.physics, Year.of(2023));
            fx.publishedFreeLesson("Magnetism");

            assertEquals(Set.of("Electric circuits", "Circuits summary", "Circuits test 2023"),
                    Set.copyOf(titles(queries.search(ContentQuery.everything().matching("CIRCUIT")))));
        }

        /** FR-055, FR-056: results filtered by subject, level and topic. */
        @Test
        void searchResultsCanBeFilteredBySubjectAndLevel() {
            fx.publishedFreeLesson("Probability of circuits failing");
            fx.publishedPaper("Probability 2023", fx.s6, fx.mathematics, Year.of(2023));

            List<ResourceSummary> results = queries.search(
                    ContentQuery.everything().matching("probability").inSubject(fx.mathematics).atLevel(fx.s6));

            assertEquals(List.of("Probability 2023"), titles(results));
        }

        /** FR-057. */
        @Test
        void recentlyAddedResourcesComeNewestFirst() {
            fx.publishedFreeLesson("First");
            fx.publishedFreeLesson("Second");
            fx.publishedFreeLesson("Third");

            assertEquals(List.of("Third", "Second"), titles(queries.recentlyAdded(2)));
        }

        /** FR-057. */
        @Test
        void featuredResourcesAreListed() {
            ResourceRef featured = fx.publishedFreeLesson("Featured");
            fx.publishedFreeLesson("Ordinary");

            fx.publication.setFeatured(fx.admin, featured, true);

            assertEquals(List.of("Featured"), titles(queries.featured()));
        }

        /** FR-058 (Could have): recommendations follow the student's level and subjects. */
        @Test
        void recommendationsMatchTheStudentsLevelAndSubjects() {
            fx.publishedFreeLesson("Physics S4");
            fx.publishedPaper("Maths S6", fx.s6, fx.mathematics, Year.of(2023));

            assertEquals(List.of("Physics S4"), titles(queries.recommendedFor(fx.s4, Set.of(fx.physics), 10)));
        }

        /** FR-058, SRS 8.1: the home screen recommends academic materials, so one kind can be asked for. */
        @Test
        void recommendationsCanBeNarrowedToOneKind() {
            fx.publishedFreeLesson("Physics lesson");
            fx.publishedMaterial("Physics summary", MaterialType.SUMMARY, AccessLevel.FREE);

            assertEquals(List.of("Physics summary"),
                    titles(queries.recommendedFor(fx.s4, Set.of(fx.physics), ResourceType.ACADEMIC_MATERIAL, 10)));
        }

        /** FR-058: the newest come first, up to the number asked for. */
        @Test
        void narrowedRecommendationsAreTheNewestFirst() {
            fx.publishedMaterial("Older summary", MaterialType.SUMMARY, AccessLevel.FREE);
            fx.publishedMaterial("Newer diagram", MaterialType.DIAGRAM, AccessLevel.FREE);
            fx.publishedFreeLesson("Newest lesson");

            assertEquals(List.of("Newer diagram"),
                    titles(queries.recommendedFor(fx.s4, Set.of(fx.physics), ResourceType.ACADEMIC_MATERIAL, 1)));
        }

        /** FR-028, SRS 7.4: free and premium are easy to tell apart. */
        @Test
        void freeAndPremiumAreDistinguished() {
            fx.publishedFreeLesson("Free one");
            fx.publishedPremiumLesson("Paid one", Money.of(1000, "UGX"));

            List<ResourceSummary> premium = queries.search(ContentQuery.everything()).stream()
                    .filter(summary -> summary.accessLevel() == AccessLevel.PREMIUM).toList();
            assertEquals(List.of("Paid one"), titles(premium));
            assertFalse(premium.getFirst().price().isEmpty());
        }
    }
}
