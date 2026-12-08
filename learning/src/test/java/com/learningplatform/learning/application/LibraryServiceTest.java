package com.learningplatform.learning.application;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Saved resources (FR-016, FR-026, FR-063) and purchased resources (FR-046, FR-047). */
class LibraryServiceTest {

    private final LearningFixture fx = new LearningFixture();
    private final LibraryService library = fx.library;

    private List<ResourceRef> saved() {
        return library.saved(fx.student).stream().map(ResourceSummary::ref).toList();
    }

    private List<ResourceRef> purchased() {
        return library.purchased(fx.student).stream().map(ResourceSummary::ref).toList();
    }

    @Test
    void aStudentSavesLessonsAndMaterialsForLater() {
        library.save(fx.student, fx.ohmsLaw);
        fx.clock.advance(java.time.Duration.ofMinutes(1));
        library.save(fx.student, fx.formulaSheet);

        assertEquals(List.of(fx.formulaSheet, fx.ohmsLaw), saved()); // most recently saved first
    }

    @Test
    void savingTwiceKeepsOneEntry() {
        library.save(fx.student, fx.ohmsLaw);
        library.save(fx.student, fx.ohmsLaw);

        assertEquals(List.of(fx.ohmsLaw), saved());
    }

    @Test
    void aSavedResourceCanBeRemoved() {
        library.save(fx.student, fx.ohmsLaw);

        library.unsave(fx.student, fx.ohmsLaw);

        assertEquals(List.of(), saved());
    }

    @Test
    void onlyPublishedResourcesCanBeSaved() {
        ResourceRef draft = fx.catalog.add(ResourceType.LESSON, "Draft", PublicationStatus.DRAFT, AccessLevel.FREE);
        ResourceRef unknown = new ResourceRef(ResourceType.LESSON, UUID.randomUUID());

        assertThrows(NotFoundException.class, () -> library.save(fx.student, draft));
        assertThrows(NotFoundException.class, () -> library.save(fx.student, unknown));
    }

    @Test
    void aSavedResourceThatIsWithdrawnLeavesTheList() { // A-29
        library.save(fx.student, fx.ohmsLaw);

        fx.catalog.archive(fx.ohmsLaw);

        assertEquals(List.of(), saved());
    }

    @Test
    void savedListsArePersonal() {
        library.save(fx.otherStudent, fx.ohmsLaw);

        assertEquals(List.of(), saved());
    }

    @Test
    void savingIsForStudents() {
        assertThrows(AccessDeniedException.class, () -> library.save(fx.creator, fx.ohmsLaw));
    }

    @Test
    void purchasedGuidesAppearInTheLibrary() { // FR-046
        fx.owns(fx.student, fx.guide);

        assertEquals(List.of(fx.guide), purchased());
    }

    @Test
    void purchasedResourcesStayInTheLibraryAfterTheyAreWithdrawn() { // FR-047, A-18
        fx.owns(fx.student, fx.guide);

        fx.catalog.archive(fx.guide);

        assertEquals(List.of(fx.guide), purchased());
    }
}
