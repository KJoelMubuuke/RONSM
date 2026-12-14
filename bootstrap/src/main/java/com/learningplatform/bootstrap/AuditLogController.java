package com.learningplatform.bootstrap;

import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.Role;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * The audit log for administrators (SRS 14.1, 16), newest first. It lives here because the log is the platform's,
 * kept by bootstrap for every module; entries name the acting user by id.
 */
@RestController
@Transactional(readOnly = true)
class AuditLogController {

    record Entry(String actor, String action, String target, String occurredAt) { }

    private final AuditLog audit;

    AuditLogController(Platform platform) {
        this.audit = platform.audit();
    }

    @GetMapping("/api/admin/audit-log")
    List<Entry> entries(Actor actor) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        return audit.entries().reversed().stream()
                .map(entry -> new Entry(entry.actor().value().toString(), entry.action(), entry.target(), entry.occurredAt().toString()))
                .toList();
    }
}
