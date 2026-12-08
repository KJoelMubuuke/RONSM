package com.learningplatform.curriculum.domain;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SecondaryStage;

import java.util.Objects;

/**
 * A class level such as S4 "Senior Four" (SRS 5.1). Configurable rather than an enum,
 * because the SRS asks for levels to follow curriculum changes (SRS 5.1, 7.7).
 */
public final class EducationLevel {

    private final EducationLevelId id;
    private String code;
    private String name;
    private SecondaryStage stage;

    public EducationLevel(EducationLevelId id, String code, String name, SecondaryStage stage) {
        this.id = Objects.requireNonNull(id, "Education level id must not be null");
        this.code = Names.require(code, "Education level code");
        this.name = Names.require(name, "Education level name");
        this.stage = Objects.requireNonNull(stage, "Education level stage must not be null");
    }

    /** Validates everything before changing anything, so a rejected edit leaves the level as it was. */
    public void edit(String newCode, String newName, SecondaryStage newStage) {
        String checkedCode = Names.require(newCode, "Education level code");
        String checkedName = Names.require(newName, "Education level name");
        SecondaryStage checkedStage = Objects.requireNonNull(newStage, "Education level stage must not be null");
        this.code = checkedCode;
        this.name = checkedName;
        this.stage = checkedStage;
    }

    public EducationLevelId id() {
        return id;
    }

    public String code() {
        return code;
    }

    public String name() {
        return name;
    }

    public SecondaryStage stage() {
        return stage;
    }
}
