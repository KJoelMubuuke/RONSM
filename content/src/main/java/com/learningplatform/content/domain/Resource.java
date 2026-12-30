package com.learningplatform.content.domain;

import com.learningplatform.content.api.ResourceDetails;
import com.learningplatform.content.api.StorageReference;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

import static com.learningplatform.content.api.PublicationStatus.APPROVED;
import static com.learningplatform.content.api.PublicationStatus.ARCHIVED;
import static com.learningplatform.content.api.PublicationStatus.DRAFT;
import static com.learningplatform.content.api.PublicationStatus.PUBLISHED;
import static com.learningplatform.content.api.PublicationStatus.SUBMITTED_FOR_REVIEW;

/**
 * What every learning resource has in common: details, access level and price, and the publication
 * workflow of SRS 6.10. Lesson, AcademicMaterial, QuestionPaper and PremiumGuide extend it.
 * <p>
 * The status changes only through the business actions below (no setter). An action attempted from the
 * wrong status throws {@link IllegalStateException} and changes nothing: every check runs before any change.
 */
public abstract class Resource {

    private final UserId createdBy;
    private final Instant createdAt;
    private ResourceDetails details;
    private AccessLevel accessLevel;
    private Money price;
    private PublicationStatus status = DRAFT;
    private boolean distributionRightsConfirmed;
    private boolean featured;
    private Instant updatedAt;
    private Instant publishedAt;

    protected Resource(ResourceDetails details, AccessLevel accessLevel, UserId createdBy, Instant createdAt) {
        this.details = Objects.requireNonNull(details, "Details must not be null");
        this.accessLevel = Objects.requireNonNull(accessLevel, "Access level must not be null");
        this.createdBy = Objects.requireNonNull(createdBy, "Creator must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "Creation time must not be null");
        this.updatedAt = createdAt;
    }

    /**
     * Puts back the workflow state of a resource read from storage (SRS 7.3). Called only by the
     * {@code restore} factories, right after construction. Refuses a state the workflow could not reach.
     */
    protected final void restoreState(ResourceState state) {
        Objects.requireNonNull(state, "Stored state must not be null");
        state.price().ifPresent(storedPrice -> {
            if (accessLevel != AccessLevel.PREMIUM || !pricedOneByOne()) {
                throw new IllegalArgumentException("Cannot restore %s: only premium resources sold on their own have a price"
                        .formatted(this));
            }
            requirePositive(storedPrice);
        });
        boolean published = state.status() == PUBLISHED || state.status() == ARCHIVED;
        if (published != state.publishedAt().isPresent()) {
            throw new IllegalArgumentException(
                    "Cannot restore %s: a publication date is kept exactly when it was published".formatted(this));
        }
        if (published && !state.distributionRightsConfirmed()) {
            throw new IllegalArgumentException("Cannot restore %s: published without confirmed rights".formatted(this));
        }
        if (published && accessLevel == AccessLevel.PREMIUM && pricedOneByOne() && state.price().isEmpty()) {
            throw new IllegalArgumentException("Cannot restore %s: published premium without a price".formatted(this));
        }
        price = state.price().orElse(null);
        status = state.status();
        distributionRightsConfirmed = state.distributionRightsConfirmed();
        featured = state.featured();
        updatedAt = state.updatedAt();
        publishedAt = state.publishedAt().orElse(null);
    }

    /** How other modules refer to this resource. */
    public abstract ResourceRef ref();

    /** The video or file delivered when the resource is opened. */
    public abstract StorageReference contentLocation();

    /** SRS 7.6, 13: notes, papers and guides may be downloaded; lessons are streamed. */
    public abstract boolean isDownloadable();

    /** Overridden by types that are always free (question papers) or always paid (premium guides). */
    protected boolean allowsAccessLevel(AccessLevel level) {
        return true;
    }

    // ---- Publication workflow (the rules first written for Lesson) ----

    public final void submitForReview() {
        transition(DRAFT, SUBMITTED_FOR_REVIEW, "submit for review");
    }

    public final void approve() {
        transition(SUBMITTED_FOR_REVIEW, APPROVED, "approve");
    }

    public final void requestChanges() {
        transition(SUBMITTED_FOR_REVIEW, DRAFT, "request changes for");
    }

    /** FR-019: only approved content is published. SRS 16.1 / FR-038: rights verified. FR-042: a price if premium. */
    public final void publish(Instant now) {
        requireStatus(APPROVED, "publish");
        if (!distributionRightsConfirmed) {
            throw new IllegalStateException("Cannot publish %s: distribution rights have not been confirmed".formatted(this));
        }
        if (accessLevel == AccessLevel.PREMIUM && pricedOneByOne() && price == null) {
            throw new IllegalStateException("Cannot publish %s: a premium resource needs a price".formatted(this));
        }
        status = PUBLISHED;
        publishedAt = Objects.requireNonNull(now);
        updatedAt = now;
    }

    public final void archive(Instant now) {
        transition(PUBLISHED, ARCHIVED, "archive");
        updatedAt = Objects.requireNonNull(now);
    }

    // ---- Editing (who may edit is decided in the application layer) ----

    public void updateDetails(ResourceDetails newDetails, Instant now) {
        requireNotArchived("edit");
        this.details = Objects.requireNonNull(newDetails, "Details must not be null");
        this.updatedAt = Objects.requireNonNull(now);
    }

    /** SRS 16.1: an administrator confirms the platform may distribute this resource. */
    public final void confirmDistributionRights(Instant now) {
        requireNotArchived("confirm rights for");
        distributionRightsConfirmed = true;
        updatedAt = Objects.requireNonNull(now);
    }

    /** FR-049: set or update the price of a premium resource. */
    public final void setPrice(Money newPrice, Instant now) {
        requireNotArchived("price");
        if (accessLevel != AccessLevel.PREMIUM) {
            throw new IllegalStateException("Cannot price %s: only premium resources have a price".formatted(this));
        }
        requirePricedOneByOne();
        price = requirePositive(newPrice);
        updatedAt = Objects.requireNonNull(now);
    }

    /** @param newPrice the price, or null for a resource that is not sold on its own (A-52) */
    public final void makePremium(Money newPrice, Instant now) {
        requireNotArchived("change access of");
        requireAllowed(AccessLevel.PREMIUM);
        Money checked;
        if (pricedOneByOne()) {
            if (newPrice == null) {
                throw new IllegalArgumentException("A premium %s needs a price".formatted(this));
            }
            checked = requirePositive(newPrice);
        } else {
            if (newPrice != null) {
                requirePricedOneByOne();
            }
            checked = null;
        }
        accessLevel = AccessLevel.PREMIUM;
        price = checked;
        updatedAt = Objects.requireNonNull(now);
    }

    public final void makeFree(Instant now) {
        requireNotArchived("change access of");
        requireAllowed(AccessLevel.FREE);
        accessLevel = AccessLevel.FREE;
        price = null;
        updatedAt = Objects.requireNonNull(now);
    }

    /** FR-057: featured resources are highlighted on the home screen. */
    public final void setFeatured(boolean featured) {
        this.featured = featured;
    }

    // ---- Queries ----

    public UserId createdBy() {
        return createdBy;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public ResourceDetails details() {
        return details;
    }

    public AccessLevel accessLevel() {
        return accessLevel;
    }

    public Optional<Money> price() {
        return Optional.ofNullable(price);
    }

    public PublicationStatus status() {
        return status;
    }

    public boolean distributionRightsConfirmed() {
        return distributionRightsConfirmed;
    }

    public boolean featured() {
        return featured;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public Optional<Instant> publishedAt() {
        return Optional.ofNullable(publishedAt);
    }

    @Override
    public String toString() {
        return "%s '%s' [%s]".formatted(ref(), details.title(), status);
    }

    // ---- Rule helpers: check first, change last ----

    private void transition(PublicationStatus required, PublicationStatus next, String action) {
        requireStatus(required, action);
        status = next;
    }

    private void requireStatus(PublicationStatus required, String action) {
        if (status != required) {
            throw new IllegalStateException(
                    "Cannot %s %s: status is %s, but must be %s".formatted(action, this, status, required));
        }
    }

    private void requireNotArchived(String action) {
        if (status == ARCHIVED) {
            throw new IllegalStateException("Cannot %s %s: archived resources are read-only".formatted(action, this));
        }
    }

    /**
     * Whether a premium resource of this kind is sold on its own, at its own price (FR-042, FR-049). A-52: premium
     * lessons are not; a lesson pass opens them.
     */
    protected boolean pricedOneByOne() {
        return true;
    }

    private void requirePricedOneByOne() {
        if (!pricedOneByOne()) {
            throw new IllegalStateException("Cannot price %s: premium lessons are opened with a lesson pass, not sold one by one (A-52)"
                    .formatted(this));
        }
    }

    private void requireAllowed(AccessLevel level) {
        if (!allowsAccessLevel(level)) {
            throw new IllegalArgumentException("%s cannot be %s".formatted(ref().type(), level));
        }
    }

    private static Money requirePositive(Money price) {
        Objects.requireNonNull(price, "Price must not be null");
        if (!price.isPositive()) {
            throw new IllegalArgumentException("A price must be above zero, got " + price);
        }
        return price;
    }
}
