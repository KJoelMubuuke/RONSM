package com.learningplatform.content.domain.lesson;

import com.learningplatform.content.api.LessonId;
import com.learningplatform.content.api.LessonMedia;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.ResourceDetails;
import com.learningplatform.content.api.StorageReference;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.content.domain.ResourceState;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;

/**
 * A recorded lesson (SRS 6.2). Free or premium (FR-020). Always classified under a topic (FR-011, FR-012).
 * Its publication workflow is inherited from {@link Resource}.
 */
public final class Lesson extends Resource {

    private final LessonId id;
    private final LessonMedia media;

    public Lesson(LessonId id, ResourceDetails details, AccessLevel accessLevel, LessonMedia media,
                  UserId createdBy, Instant createdAt) {
        super(requireTopic(details), accessLevel, createdBy, createdAt);
        this.id = Objects.requireNonNull(id, "Lesson id must not be null");
        this.media = Objects.requireNonNull(media, "Lesson media must not be null");
    }

    /** Rebuilds a lesson read back from storage, at the point of the workflow it had reached (SRS 7.3). */
    public static Lesson restore(LessonId id, ResourceDetails details, AccessLevel accessLevel, LessonMedia media,
                                 UserId createdBy, Instant createdAt, ResourceState state) {
        Lesson lesson = new Lesson(id, details, accessLevel, media, createdBy, createdAt);
        lesson.restoreState(state);
        return lesson;
    }

    @Override
    public void updateDetails(ResourceDetails newDetails, Instant now) {
        super.updateDetails(requireTopic(newDetails), now);
    }

    public LessonId id() {
        return id;
    }

    public LessonMedia media() {
        return media;
    }

    @Override
    public ResourceRef ref() {
        return id.toRef();
    }

    @Override
    public StorageReference contentLocation() {
        return media.video();
    }

    @Override
    public boolean isDownloadable() {
        return false; // SRS 13.2: premium video downloads "may be introduced" later
    }

    private static ResourceDetails requireTopic(ResourceDetails details) {
        Objects.requireNonNull(details, "Details must not be null");
        if (details.classification().topic().isEmpty()) {
            throw new IllegalArgumentException("A lesson must be classified under a topic");
        }
        return details;
    }

    /** A-52: a lesson pass opens every premium lesson, so a lesson has no price of its own. */
    @Override
    protected boolean pricedOneByOne() {
        return false;
    }
}
