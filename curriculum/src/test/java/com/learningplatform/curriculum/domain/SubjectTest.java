package com.learningplatform.curriculum.domain;

import com.learningplatform.curriculum.api.SubjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** SRS 5.2, 6.10: administrators create and manage subjects. */
class SubjectTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void aSubjectMustHaveAName(String blank) {
        assertThrows(IllegalArgumentException.class, () -> new Subject(SubjectId.generate(), blank));
    }

    @Test
    void surroundingSpacesAreNotPartOfTheName() {
        assertEquals("Physics", new Subject(SubjectId.generate(), "  Physics ").name());
    }

    @Test
    void renamingReplacesTheName() {
        Subject subject = new Subject(SubjectId.generate(), "Maths");

        subject.rename("Mathematics");

        assertEquals("Mathematics", subject.name());
    }

    @Test
    void aRejectedRenameKeepsTheOldName() {
        Subject subject = new Subject(SubjectId.generate(), "Biology");

        assertThrows(IllegalArgumentException.class, () -> subject.rename(" "));

        assertEquals("Biology", subject.name());
    }
}
