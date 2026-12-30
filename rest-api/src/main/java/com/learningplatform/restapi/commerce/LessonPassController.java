package com.learningplatform.restapi.commerce;

import com.learningplatform.commerce.application.LessonPassOffer;
import com.learningplatform.commerce.application.LessonPassPricing;
import com.learningplatform.commerce.application.PurchaseService;
import com.learningplatform.restapi.content.ContentJson;
import com.learningplatform.sharedkernel.Actor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

/**
 * A-52: the lesson passes on sale and when the student's own pass ends; administrators set the prices (SRS 14.1).
 * A pass is bought through {@code POST /api/purchases} with the kind {@code lesson-passes}.
 */
@RestController
@Transactional
class LessonPassController {

    record Offer(String plan, String title, long days, PurchaseJson.Price price) {

        static Offer from(LessonPassOffer offer) {
            return new Offer(offer.plan().name(), LessonPasses.title(offer.plan()), offer.length().toDays(),
                    PurchaseJson.Price.from(offer.price()));
        }
    }

    /** {@code activeUntil} is null while the student has no pass running. */
    record Passes(List<Offer> offers, String activeUntil) { }

    private final LessonPassPricing pricing;
    private final PurchaseService purchases;

    LessonPassController(LessonPassPricing pricing, PurchaseService purchases) {
        this.pricing = pricing;
        this.purchases = purchases;
    }

    @GetMapping("/api/lesson-passes")
    @Transactional(readOnly = true)
    Passes passes(Actor actor) {
        return new Passes(pricing.offers().stream().map(Offer::from).toList(),
                purchases.lessonPassEnds(actor).map(Instant::toString).orElse(null));
    }

    @PutMapping("/api/admin/lesson-passes/{plan}/price")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setPrice(Actor actor, @PathVariable String plan, @RequestBody ContentJson.Price body) {
        pricing.change(actor, LessonPasses.plan(plan), body.toMoney("price"));
    }
}
