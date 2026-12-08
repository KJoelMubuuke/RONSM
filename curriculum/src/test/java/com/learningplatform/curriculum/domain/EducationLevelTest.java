package com.learningplatform.curriculum.domain;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SecondaryStage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** SRS 5.1: levels S1-S6, configurable; 6.10: "add and edit education levels"; 17.4 #43: lower and upper secondary. */
class EducationLevelTest {

    @Test
    void aLevelNeedsACodeANameAndAStage() {
        EducationLevelId id = EducationLevelId.generate();

        assertThrows(IllegalArgumentException.class, () -> new EducationLevel(id, " ", "Senior Four", SecondaryStage.LOWER_SECONDARY));
        assertThrows(IllegalArgumentException.class, () -> new EducationLevel(id, "S4", "", SecondaryStage.LOWER_SECONDARY));
        assertThrows(NullPointerException.class, () -> new EducationLevel(id, "S4", "Senior Four", null));
    }

    @Test
    void editingChangesCodeNameAndStage() {
        EducationLevel level = new EducationLevel(EducationLevelId.generate(), "S4", "Senior 4", SecondaryStage.LOWER_SECONDARY);

        level.edit("S5", "Senior Five", SecondaryStage.UPPER_SECONDARY);

        assertEquals("S5", level.code());
        assertEquals("Senior Five", level.name());
        assertEquals(SecondaryStage.UPPER_SECONDARY, level.stage());
    }

    @Test
    void aRejectedEditChangesNothing() {
        EducationLevel level = new EducationLevel(EducationLevelId.generate(), "S1", "Senior One", SecondaryStage.LOWER_SECONDARY);

        assertThrows(IllegalArgumentException.class, () -> level.edit("S2", " ", SecondaryStage.LOWER_SECONDARY));

        assertEquals("S1", level.code());
        assertEquals("Senior One", level.name());
    }
}
