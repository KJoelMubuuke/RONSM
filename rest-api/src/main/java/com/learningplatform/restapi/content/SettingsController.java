package com.learningplatform.restapi.content;

import com.learningplatform.content.application.PublicationService;
import com.learningplatform.sharedkernel.Actor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The platform settings administrators may change (SRS 14.1, A-42). Question papers are always free by the SRS, so
 * that one is reported and never changed here.
 */
@RestController
@Transactional
class SettingsController {

    record Settings(boolean premiumGuideReviewRequired, boolean questionPapersFree) { }

    record Change(Boolean premiumGuideReviewRequired) { }

    private final PublicationService publication;

    SettingsController(PublicationService publication) {
        this.publication = publication;
    }

    @GetMapping("/api/admin/settings")
    Settings settings(Actor actor) {
        return new Settings(publication.premiumGuideReviewRequired(actor), true);
    }

    @PutMapping("/api/admin/settings")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void change(Actor actor, @RequestBody Change body) {
        if (body.premiumGuideReviewRequired() == null) {
            throw new IllegalArgumentException("Field 'premiumGuideReviewRequired' is required");
        }
        publication.requirePremiumGuideReview(actor, body.premiumGuideReviewRequired());
    }
}
