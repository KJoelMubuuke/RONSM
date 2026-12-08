package com.learningplatform.learning.application;

import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.Role;

import java.util.Objects;

/** Puts the student's dashboard together from the other Learning services (FR-062). */
public final class DashboardService {

    /** A-30. */
    public static final int RECENT_ITEMS = 5;

    private final ProgressService progress;
    private final LibraryService library;

    public DashboardService(ProgressService progress, LibraryService library) {
        this.progress = Objects.requireNonNull(progress);
        this.library = Objects.requireNonNull(library);
    }

    public Dashboard dashboard(Actor actor) {
        actor.requireAnyOf(Role.STUDENT);
        return new Dashboard(progress.recentlyAccessed(actor, RECENT_ITEMS), library.saved(actor), library.purchased(actor));
    }
}
