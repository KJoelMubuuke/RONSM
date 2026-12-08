package com.learningplatform.bootstrap;

import com.learningplatform.accounts.infrastructure.Pbkdf2PasswordHasher;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.content.domain.Classification;
import com.learningplatform.content.domain.ContentOrigin;
import com.learningplatform.content.domain.ContentSource;
import com.learningplatform.content.domain.DocumentFile;
import com.learningplatform.content.domain.DocumentFormat;
import com.learningplatform.content.domain.ResourceDetails;
import com.learningplatform.content.domain.StorageReference;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * The whole platform, wired exactly as in production by {@link Platform#inMemory}, with three signed-in users
 * and the seeded curriculum. Journey tests drive it only through the public use cases.
 */
final class TestPlatform {

    static final String PASSWORD = "password-123";

    final MutableClock clock = new MutableClock(Instant.parse("2026-03-02T07:00:00Z"));
    final Platform platform = Platform.inMemory(clock, new Pbkdf2PasswordHasher(1_000)); // fewer iterations: fast tests
    final Actor admin;
    final SeededCurriculum curriculum;
    final Actor creator;
    final Actor student;

    TestPlatform() {
        platform.authentication().registerFirstAdministrator("admin@school.ug", PASSWORD);
        admin = signIn("admin@school.ug");
        curriculum = CurriculumSeed.ugandaSecondary(platform.curriculum(), admin);
        creator = newUser("teacher@school.ug", Role.CONTENT_CREATOR);
        student = newUser("+256700000001", Role.STUDENT);
    }

    Actor signIn(String contact) {
        return platform.authentication().authenticate(token(contact));
    }

    String token(String contact) {
        return platform.authentication().signIn(contact, PASSWORD).token();
    }

    /** Registers (always as a student, FR-001), then lets the administrator give the role (FR-008). */
    Actor newUser(String contact, Role role) {
        UserId id = platform.authentication().register(contact, PASSWORD);
        if (role != Role.STUDENT) {
            platform.profiles().assignRole(admin, id, role);
        }
        return signIn(contact);
    }

    ResourceDetails details(String title, String level, String subject) {
        return new ResourceDetails(title, "About " + title,
                Classification.of(curriculum.level(level), curriculum.subject(subject)),
                new ContentSource(ContentOrigin.OFFICIAL_EXAMINATION, "UNEB"));
    }

    static DocumentFile pdf(String key) {
        return new DocumentFile(new StorageReference(key), DocumentFormat.PDF, 250_000);
    }

    /** SRS 14.2 steps 32-35 for a resource already submitted for review. */
    void approveAndPublish(ResourceRef ref) {
        clock.advance(Duration.ofMinutes(1));
        platform.publication().approve(admin, ref);
        platform.publication().confirmDistributionRights(admin, ref);
        platform.publication().publish(admin, ref);
    }

    static List<ResourceRef> refs(List<ResourceSummary> summaries) {
        return summaries.stream().map(ResourceSummary::ref).toList();
    }
}
