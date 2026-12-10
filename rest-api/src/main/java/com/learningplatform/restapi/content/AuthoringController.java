package com.learningplatform.restapi.content;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.ExaminationType;
import com.learningplatform.content.api.LessonMedia;
import com.learningplatform.content.api.MaterialType;
import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.content.api.ResourceDetails;
import com.learningplatform.content.api.StorageReference;
import com.learningplatform.content.application.ContentAccessService;
import com.learningplatform.content.application.ContentAuthoringService;
import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.content.application.NewAcademicMaterial;
import com.learningplatform.content.application.NewLesson;
import com.learningplatform.content.application.NewPremiumGuide;
import com.learningplatform.content.application.NewQuestionPaper;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ResourceRef;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.Duration;
import java.time.Year;
import java.util.List;
import java.util.Optional;

import static com.learningplatform.restapi.http.Fields.id;
import static com.learningplatform.restapi.http.Fields.oneOf;
import static com.learningplatform.restapi.http.Fields.required;

/**
 * Uploading and editing content (FR-018, FR-027, FR-037, FR-051, SRS 14.2). Creators and administrators only;
 * every upload starts as a draft. Files and videos are already in storage: the request names them by key.
 */
@RestController
@Transactional // one request, one transaction: a request that fails part-way keeps none of its changes
@RequestMapping("/api/content")
class AuthoringController {

    public record NewLessonJson(ContentJson.Details details, String accessLevel, String videoKey, Long durationSeconds,
                                String transcriptKey) {
    }

    public record NewMaterialJson(ContentJson.Details details, String accessLevel, String materialType,
                                  ContentJson.File file) {
    }

    /** {@code year} may be null where it does not apply (a practice paper, for example). */
    public record NewPaperJson(ContentJson.Details details, String examinationType, Integer year, ContentJson.File file) {
    }

    /** {@code questionPaperId} and {@code preview} may be null (FR-039, FR-043). The price is set separately (FR-049). */
    public record NewGuideJson(ContentJson.Details details, String questionPaperId, ContentJson.File file,
                               ContentJson.File preview) {
    }

    private final ContentAuthoringService authoring;
    private final ContentAccessService access;
    private final ContentQueryService catalog;

    AuthoringController(ContentAuthoringService authoring, ContentAccessService access, ContentQueryService catalog) {
        this.authoring = authoring;
        this.access = access;
        this.catalog = catalog;
    }

    /** FR-018, FR-012 (duration), FR-017 (an optional transcript). */
    @PostMapping("/lessons")
    ResponseEntity<ContentJson.Resource> uploadLesson(Actor actor, @RequestBody NewLessonJson body) {
        LessonMedia media = new LessonMedia(
                new StorageReference(required(body.videoKey(), "videoKey")),
                Duration.ofSeconds(required(body.durationSeconds(), "durationSeconds")),
                Optional.ofNullable(body.transcriptKey()).map(StorageReference::new));
        NewLesson lesson = new NewLesson(details(body.details()), accessLevel(body.accessLevel()), media);
        return created(actor, authoring.createLesson(actor, lesson).toRef());
    }

    /** FR-021 to FR-023, FR-027. */
    @PostMapping("/materials")
    ResponseEntity<ContentJson.Resource> uploadMaterial(Actor actor, @RequestBody NewMaterialJson body) {
        NewAcademicMaterial material = new NewAcademicMaterial(details(body.details()), accessLevel(body.accessLevel()),
                oneOf(MaterialType.class, body.materialType(), "materialType"),
                required(body.file(), "file").toFile("file"));
        return created(actor, authoring.uploadAcademicMaterial(actor, material).toRef());
    }

    /** FR-030, FR-036, FR-037. */
    @PostMapping("/question-papers")
    ResponseEntity<ContentJson.Resource> uploadQuestionPaper(Actor actor, @RequestBody NewPaperJson body) {
        NewQuestionPaper paper = new NewQuestionPaper(details(body.details()),
                oneOf(ExaminationType.class, body.examinationType(), "examinationType"),
                body.year() == null ? null : Year.of(body.year()),
                required(body.file(), "file").toFile("file"));
        return created(actor, authoring.uploadQuestionPaper(actor, paper).toRef());
    }

    /** SRS 6.5, FR-039: a guide may solve a question paper, which must exist. */
    @PostMapping("/premium-guides")
    ResponseEntity<ContentJson.Resource> uploadPremiumGuide(Actor actor, @RequestBody NewGuideJson body) {
        NewPremiumGuide guide = new NewPremiumGuide(details(body.details()),
                body.questionPaperId() == null ? null : new QuestionPaperId(id(body.questionPaperId(), "questionPaperId")),
                required(body.file(), "file").toFile("file"),
                body.preview() == null ? null : body.preview().toFile("preview"));
        return created(actor, authoring.createPremiumGuide(actor, guide).toRef());
    }

    /** FR-051, SRS 4.2-4.3: creators edit their own drafts; administrators correct anything not archived. */
    @PutMapping("/{kind}/{id}/details")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void updateDetails(Actor actor, @PathVariable String kind, @PathVariable String id,
                       @RequestBody ContentJson.Details body) {
        authoring.updateDetails(actor, ResourcePaths.ref(kind, id), body.toDetails(""));
    }

    /** A creator's own work in every status, most recently changed first. */
    @GetMapping("/mine")
    List<ContentJson.Resource> mine(Actor actor) {
        return catalog.authoredBy(actor).stream().map(ContentJson.Resource::from).toList();
    }

    private ResponseEntity<ContentJson.Resource> created(Actor actor, ResourceRef ref) {
        return ResponseEntity.created(URI.create(ResourcePaths.path(ref)))
                .body(ContentJson.Resource.from(access.describe(actor, ref)));
    }

    private static ResourceDetails details(ContentJson.Details details) {
        return required(details, "details").toDetails("details");
    }

    private static AccessLevel accessLevel(String value) {
        return oneOf(AccessLevel.class, value, "accessLevel");
    }
}
