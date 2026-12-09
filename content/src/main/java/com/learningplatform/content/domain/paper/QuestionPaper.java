package com.learningplatform.content.domain.paper;

import com.learningplatform.content.api.QuestionPaperId;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.DocumentFile;
import com.learningplatform.content.api.ExaminationType;
import com.learningplatform.content.api.ResourceDetails;
import com.learningplatform.content.api.StorageReference;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.content.domain.ResourceState;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.time.Year;
import java.util.Objects;
import java.util.Optional;

/**
 * A past or practice examination paper (SRS 6.4). Always free (SRS 2.2, 22 #52): access to a paper must
 * never depend on buying its guide (SRS 6.4 example).
 */
public final class QuestionPaper extends Resource {

    private final QuestionPaperId id;
    private final ExaminationType examinationType;
    private final Year year;
    private final DocumentFile file;

    /** @param year the examination year, or null where it does not apply (FR-033) */
    public QuestionPaper(QuestionPaperId id, ResourceDetails details, ExaminationType examinationType, Year year,
                         DocumentFile file, UserId createdBy, Instant createdAt) {
        super(details, AccessLevel.FREE, createdBy, createdAt);
        this.id = Objects.requireNonNull(id, "Question paper id must not be null");
        this.examinationType = Objects.requireNonNull(examinationType, "Examination type must not be null");
        this.year = year;
        this.file = Objects.requireNonNull(file, "Question paper file must not be null");
    }

    /**
     * Rebuilds a paper read back from storage, at the point of the workflow it had reached (SRS 7.3).
     *
     * @param year the examination year, or null where it does not apply (FR-033)
     */
    public static QuestionPaper restore(QuestionPaperId id, ResourceDetails details, ExaminationType examinationType,
                                        Year year, DocumentFile file, UserId createdBy, Instant createdAt,
                                        ResourceState state) {
        QuestionPaper paper = new QuestionPaper(id, details, examinationType, year, file, createdBy, createdAt);
        paper.restoreState(state);
        return paper;
    }

    @Override
    protected boolean allowsAccessLevel(AccessLevel level) {
        return level == AccessLevel.FREE;
    }

    public QuestionPaperId id() {
        return id;
    }

    public ExaminationType examinationType() {
        return examinationType;
    }

    public Optional<Year> year() {
        return Optional.ofNullable(year);
    }

    public DocumentFile file() {
        return file;
    }

    @Override
    public ResourceRef ref() {
        return id.toRef();
    }

    @Override
    public StorageReference contentLocation() {
        return file.location();
    }

    @Override
    public boolean isDownloadable() {
        return true; // FR-035
    }
}
