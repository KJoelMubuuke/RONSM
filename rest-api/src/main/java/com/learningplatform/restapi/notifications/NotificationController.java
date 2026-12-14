package com.learningplatform.restapi.notifications;

import com.learningplatform.notifications.api.NotificationId;
import com.learningplatform.notifications.application.NotificationService;
import com.learningplatform.notifications.application.NotificationView;
import com.learningplatform.restapi.content.ResourcePaths;
import com.learningplatform.sharedkernel.Actor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.learningplatform.restapi.http.Fields.id;
import static com.learningplatform.restapi.http.Fields.required;

/**
 * The notification inbox (SRS 6.9): what reached the user, newest first, marking it read, the opt-in for new-content
 * alerts, and the administrators' announcements to everyone.
 */
@RestController
@Transactional // one request, one transaction: a request that fails part-way keeps none of its changes
class NotificationController {

    public record Notification(String id, String category, String title, String body, String about, String createdAt,
                               boolean read) {

        static Notification from(NotificationView view) {
            return new Notification(view.id().value().toString(), view.category().name(), view.title(), view.body(),
                    view.about().map(ResourcePaths::path).orElse(null), view.createdAt().toString(), view.read());
        }
    }

    public record Count(long count) {
    }

    public record Preferences(Boolean newContentAlerts) {
    }

    public record Announcement(String title, String body) {
    }

    private final NotificationService notifications;

    NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping("/api/notifications")
    List<Notification> inbox(Actor actor) {
        return notifications.inbox(actor).stream().map(Notification::from).toList();
    }

    @GetMapping("/api/notifications/unread-count")
    Count unread(Actor actor) {
        return new Count(notifications.unreadCount(actor));
    }

    /** Someone else's notification is 404, so ids cannot be probed. */
    @PostMapping("/api/notifications/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markRead(Actor actor, @PathVariable String id) {
        notifications.markRead(actor, new NotificationId(id(id, "id")));
    }

    @GetMapping("/api/notifications/preferences")
    Preferences preferences(Actor actor) {
        return new Preferences(notifications.preferences(actor).newContentAlerts());
    }

    /** SRS 6.9: alerts about new content are promotional, so the user opts in. */
    @PutMapping("/api/notifications/preferences")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setPreferences(Actor actor, @RequestBody Preferences body) {
        notifications.setNewContentAlerts(actor, required(body.newContentAlerts(), "newContentAlerts"));
    }

    /** SRS 6.9, 14.1: to every user; audited. */
    @PostMapping("/api/admin/announcements")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void announce(Actor actor, @RequestBody Announcement body) {
        notifications.announce(actor, required(body.title(), "title"), required(body.body(), "body"));
    }
}
