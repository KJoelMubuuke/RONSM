package com.learningplatform.restapi.learning;

import com.learningplatform.learning.application.LibraryService;
import com.learningplatform.restapi.content.ContentJson;
import com.learningplatform.restapi.content.ResourcePaths;
import com.learningplatform.sharedkernel.Actor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * The student's library (SRS 6.7): resources saved for later (FR-016, FR-026, FR-063) and the ones bought (FR-046).
 * Resources are addressed as
 * in the catalogue, {@code {kind}/{id}}, and listed in the catalogue's shape.
 */
@RestController
@Transactional
@RequestMapping("/api/learning")
class LibraryController {

    private final LibraryService library;

    LibraryController(LibraryService library) {
        this.library = library;
    }

    /** The most recently saved first; resources withdrawn since are left out (A-29). */
    @GetMapping("/saved")
    List<ContentJson.Resource> saved(Actor actor) {
        return library.saved(actor).stream().map(ContentJson.Resource::from).toList();
    }

    /**
     * FR-046, FR-047: everything the student has access to through a verified payment, even if archived since (A-18).
     * A refunded purchase is not listed (A-20).
     */
    @GetMapping("/purchased")
    List<ContentJson.Resource> purchased(Actor actor) {
        return library.purchased(actor).stream().map(ContentJson.Resource::from).toList();
    }

    /** Only a published resource can be saved; saving it again changes nothing. */
    @PutMapping("/saved/{kind}/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(Actor actor, @PathVariable String kind, @PathVariable String id) {
        library.save(actor, ResourcePaths.ref(kind, id));
    }

    /** Removing something that was not saved changes nothing. */
    @DeleteMapping("/saved/{kind}/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unsave(Actor actor, @PathVariable String kind, @PathVariable String id) {
        library.unsave(actor, ResourcePaths.ref(kind, id));
    }
}
