package com.learningplatform.content.domain.guide;

import com.learningplatform.content.api.PremiumGuideId;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.DocumentFile;
import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.content.api.ResourceDetails;
import com.learningplatform.content.api.StorageReference;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.content.domain.ResourceState;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Worked solutions and explanations (SRS 6.5). Always paid (SRS 2.2). Usually solves one question paper,
 * which is a separate, free resource (SRS 2.2, 10.2: one paper may have several guides). A topic revision
 * guide (SRS 11.2) has no paper. A free preview is optional (FR-043, SRS 11.1).
 */
public final class PremiumGuide extends Resource {

    private final PremiumGuideId id;
    private final QuestionPaperId questionPaper;
    private final DocumentFile file;
    private final DocumentFile preview;

    /** A-53: what a new guide costs until an administrator gives it another price (FR-049). */
    public static final Money STANDARD_PRICE = Money.of(2000, "UGX");

    /**
     * A new guide, at the standard price (A-53).
     *
     * @param questionPaper the paper this guide solves, or null for a topic guide
     * @param preview       a free sample, or null
     */
    public PremiumGuide(PremiumGuideId id, ResourceDetails details, QuestionPaperId questionPaper, DocumentFile file,
                        DocumentFile preview, UserId createdBy, Instant createdAt) {
        super(details, AccessLevel.PREMIUM, createdBy, createdAt);
        this.id = Objects.requireNonNull(id, "Guide id must not be null");
        this.questionPaper = questionPaper;
        this.file = Objects.requireNonNull(file, "Guide file must not be null");
        this.preview = preview;
        setPrice(STANDARD_PRICE, createdAt);
    }

    /**
     * Rebuilds a guide read back from storage, at the point of the workflow it had reached (SRS 7.3).
     *
     * @param questionPaper the paper this guide solves, or null for a topic guide
     * @param preview       a free sample, or null
     */
    public static PremiumGuide restore(PremiumGuideId id, ResourceDetails details, QuestionPaperId questionPaper,
                                       DocumentFile file, DocumentFile preview, UserId createdBy, Instant createdAt,
                                       ResourceState state) {
        PremiumGuide guide = new PremiumGuide(id, details, questionPaper, file, preview, createdBy, createdAt);
        guide.restoreState(state);
        return guide;
    }

    @Override
    protected boolean allowsAccessLevel(AccessLevel level) {
        return level == AccessLevel.PREMIUM;
    }

    public PremiumGuideId id() {
        return id;
    }

    public Optional<QuestionPaperId> questionPaper() {
        return Optional.ofNullable(questionPaper);
    }

    /** FR-043: the free sample, if there is one. */
    public Optional<DocumentFile> preview() {
        return Optional.ofNullable(preview);
    }

    public Optional<StorageReference> previewLocation() {
        return Optional.ofNullable(preview).map(DocumentFile::location);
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
        return true; // SRS 13.2: purchased guides offline where terms permit
    }
}
