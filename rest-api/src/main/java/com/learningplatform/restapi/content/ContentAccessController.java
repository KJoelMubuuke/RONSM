package com.learningplatform.restapi.content;

import com.learningplatform.content.application.ContentAccessService;
import com.learningplatform.content.application.ContentDelivery;
import com.learningplatform.content.application.FileStorageService;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Opening, downloading and previewing: the server-side premium check (FR-048, SRS 7.3, 9.3, 17.2). Opening and
 * downloading are POSTs because a student's opening is recorded in their learning history (FR-059). A premium
 * resource without a purchase is 403; unpublished work is 404, so students cannot learn that it exists.
 */
@RestController
@Transactional // one request, one transaction: a request that fails part-way keeps none of its changes
@RequestMapping("/api/content")
class ContentAccessController {

    private final ContentAccessService access;
    private final FileStorageService files;

    ContentAccessController(ContentAccessService access, FileStorageService files) {
        this.access = access;
        this.files = files;
    }

    /** FR-013, FR-024, FR-034: play a lesson or view a document. */
    @PostMapping("/{kind}/{id}/open")
    ContentJson.Delivery open(Actor actor, @PathVariable String kind, @PathVariable String id) {
        ContentDelivery delivery = access.open(actor, ResourcePaths.ref(kind, id));
        return json(delivery, files.viewingLink(delivery.location()).toString());
    }

    /** FR-025, FR-035, SRS 7.6, 13: lessons are streamed only (SRS 13.2), so downloading one is 403. */
    @PostMapping("/{kind}/{id}/download")
    ContentJson.Delivery download(Actor actor, @PathVariable String kind, @PathVariable String id) {
        ContentDelivery delivery = access.download(actor, ResourcePaths.ref(kind, id));
        return json(delivery, files.downloadLink(delivery.location()).toString());
    }

    /** FR-043, SRS 11.1: a published guide's free sample; 404 when it has none. */
    @GetMapping("/premium-guides/{id}/preview")
    ContentJson.Preview preview(Actor actor, @PathVariable String id) {
        ResourceRef guide = ResourcePaths.ref("premium-guides", id);
        return access.preview(guide)
                .map(location -> new ContentJson.Preview(location.key(), files.viewingLink(location).toString()))
                .orElseThrow(() -> new NotFoundException("No preview for " + guide));
    }

    /** FR-017, A-37: a lesson's WebVTT transcript, for whoever may open the lesson; 404 when it has none. */
    @GetMapping("/lessons/{id}/transcript")
    ContentJson.Preview transcript(Actor actor, @PathVariable String id) {
        ResourceRef lesson = ResourcePaths.ref("lessons", id);
        return access.transcript(actor, lesson)
                .map(location -> new ContentJson.Preview(location.key(), files.viewingLink(location).toString()))
                .orElseThrow(() -> new NotFoundException("No transcript for " + lesson));
    }

    private static ContentJson.Delivery json(ContentDelivery delivery, String url) {
        return new ContentJson.Delivery(delivery.resource().type().name(), delivery.resource().id().toString(),
                delivery.location().key(), delivery.downloadAllowed(), url);
    }
}
