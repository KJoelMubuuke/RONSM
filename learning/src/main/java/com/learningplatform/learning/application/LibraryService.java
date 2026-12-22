package com.learningplatform.learning.application;

import com.learningplatform.sharedkernel.UserId;
import com.learningplatform.content.api.ContentCatalog;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.entitlements.api.EntitlementQueries;
import com.learningplatform.learning.application.port.BookmarkRepository;
import com.learningplatform.learning.domain.Bookmark;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.Role;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** The student's library: what they saved for later and what they bought. */
public final class LibraryService {

    private final BookmarkRepository bookmarks;
    private final ContentCatalog catalog;
    private final EntitlementQueries entitlements;
    private final Clock clock;

    public LibraryService(BookmarkRepository bookmarks, ContentCatalog catalog, EntitlementQueries entitlements, Clock clock) {
        this.bookmarks = Objects.requireNonNull(bookmarks);
        this.catalog = Objects.requireNonNull(catalog);
        this.entitlements = Objects.requireNonNull(entitlements);
        this.clock = Objects.requireNonNull(clock);
    }

    /** FR-016, FR-026, FR-063. Saving again changes nothing. */
    public void save(Actor actor, ResourceRef resource) {
        actor.requireAnyOf(Role.STUDENT);
        catalog.find(resource)
                .filter(ResourceSummary::isPublished)
                .orElseThrow(() -> new NotFoundException("No resource " + resource));
        if (bookmarks.find(actor.userId(), resource).isEmpty()) {
            bookmarks.save(new Bookmark(actor.userId(), resource, clock.instant()));
        }
    }

    public void unsave(Actor actor, ResourceRef resource) {
        actor.requireAnyOf(Role.STUDENT);
        bookmarks.delete(actor.userId(), resource);
    }

    /** Most recently saved first; withdrawn resources are left out (A-29). */
    public List<ResourceSummary> saved(Actor actor) {
        actor.requireAnyOf(Role.STUDENT);
        return bookmarks.findByStudent(actor.userId()).stream()
                .sorted(Comparator.comparing(Bookmark::savedAt).reversed())
                .map(bookmark -> catalog.find(bookmark.resource()))
                .flatMap(Optional::stream)
                .filter(ResourceSummary::isPublished)
                .toList();
    }

    /** FR-046, FR-047: everything the student has access to through a purchase, even if later archived (A-18). */
    public List<ResourceSummary> purchased(Actor actor) {
        actor.requireAnyOf(Role.STUDENT);
        return entitlements.resourcesOf(actor.userId()).stream()
                .map(catalog::find)
                .flatMap(Optional::stream)
                .toList();
    }

    /** A-50: the account was erased, so the student's saved items go too. */
    public void forget(UserId user) {
        bookmarks.forget(user);
    }
}
