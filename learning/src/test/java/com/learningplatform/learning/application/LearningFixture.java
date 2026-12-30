package com.learningplatform.learning.application;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.api.ResourceAccessed;
import com.learningplatform.entitlements.application.EntitlementService;
import com.learningplatform.entitlements.infrastructure.InMemoryEntitlementRepository;
import com.learningplatform.entitlements.infrastructure.InMemoryLessonPassRepository;
import com.learningplatform.learning.infrastructure.InMemoryAccessLog;
import com.learningplatform.learning.infrastructure.InMemoryBookmarkRepository;
import com.learningplatform.learning.infrastructure.InMemoryLessonProgressRepository;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;

import java.time.Duration;
import java.time.Instant;

/** Wires the Learning services with in-memory adapters, the real Entitlements module and a stub catalogue. */
final class LearningFixture {

    final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T08:00:00Z"));
    final StubCatalog catalog = new StubCatalog();
    final EntitlementService entitlements = new EntitlementService(new InMemoryEntitlementRepository(), new InMemoryLessonPassRepository(), clock);
    final InMemoryAccessLog accessLog = new InMemoryAccessLog();

    final ProgressService progress = new ProgressService(accessLog, new InMemoryLessonProgressRepository(), catalog, clock);
    final LibraryService library = new LibraryService(new InMemoryBookmarkRepository(), catalog, entitlements, clock);
    final DashboardService dashboard = new DashboardService(progress, library);
    final UsageReportService usage = new UsageReportService(accessLog, catalog);

    final Actor student = new Actor(UserId.generate(), Role.STUDENT);
    final Actor otherStudent = new Actor(UserId.generate(), Role.STUDENT);
    final Actor creator = new Actor(UserId.generate(), Role.CONTENT_CREATOR);
    final Actor admin = new Actor(UserId.generate(), Role.ADMINISTRATOR);

    final ResourceRef ohmsLaw = catalog.lesson("Ohm's law", Duration.ofMinutes(20));
    final ResourceRef circuits = catalog.lesson("Series circuits", Duration.ofMinutes(15));
    final ResourceRef formulaSheet = catalog.add(ResourceType.ACADEMIC_MATERIAL, "Physics formula sheet",
            PublicationStatus.PUBLISHED, AccessLevel.FREE);
    final ResourceRef paper = catalog.add(ResourceType.QUESTION_PAPER, "UNEB Physics 2023",
            PublicationStatus.PUBLISHED, AccessLevel.FREE);
    final ResourceRef guide = catalog.add(ResourceType.PREMIUM_GUIDE, "UNEB Physics 2023 solutions",
            PublicationStatus.PUBLISHED, AccessLevel.PREMIUM);

    /** What happens when Content lets a student open a resource: it publishes ResourceAccessed. */
    void opens(Actor actor, ResourceRef resource) {
        clock.advance(Duration.ofMinutes(1));
        progress.recordAccess(new ResourceAccessed(actor.userId(), resource, clock.instant()));
    }

    void owns(Actor actor, ResourceRef resource) {
        entitlements.grantForPurchase(actor.userId(), resource, "purchase:" + resource.id() + ":" + actor.userId().value());
    }
}
