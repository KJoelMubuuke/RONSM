package com.learningplatform.restapi.curriculum;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.EducationLevelView;
import com.learningplatform.curriculum.api.SecondaryStage;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.SubjectView;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.curriculum.api.TopicView;
import com.learningplatform.curriculum.application.CurriculumService;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.NotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.learningplatform.restapi.http.Fields.id;
import static com.learningplatform.restapi.http.Fields.oneOf;
import static com.learningplatform.restapi.http.Fields.required;

/**
 * The curriculum (SRS 5): education levels, subjects and their topics. Anyone may read it (A-36); only
 * administrators change it (FR-027, SRS 6.10), which CurriculumService checks and audits.
 */
@RestController
@Transactional // one request, one transaction: a request that fails part-way keeps none of its changes
@RequestMapping("/api/curriculum")
class CurriculumController {

    public record Level(String id, String code, String name, String stage) {
        static Level from(EducationLevelView view) {
            return new Level(view.id().value().toString(), view.code(), view.name(), view.stage().name());
        }
    }

    public record LevelChanges(String code, String name, String stage) {
    }

    public record Subject(String id, String name) {
        static Subject from(SubjectView view) {
            return new Subject(view.id().value().toString(), view.name());
        }
    }

    public record Topic(String id, String subjectId, String name) {
        static Topic from(TopicView view) {
            return new Topic(view.id().value().toString(), view.subjectId().value().toString(), view.name());
        }
    }

    public record Name(String name) {
    }

    public record Created(String id) {
    }

    private final CurriculumService curriculum;

    CurriculumController(CurriculumService curriculum) {
        this.curriculum = curriculum;
    }

    // ---- Education levels (SRS 5.1) ----

    @GetMapping("/levels")
    List<Level> levels() {
        return curriculum.educationLevels().stream().map(Level::from).toList();
    }

    @PostMapping("/levels")
    @ResponseStatus(HttpStatus.CREATED)
    Created addLevel(Actor actor, @RequestBody LevelChanges body) {
        EducationLevelId id = curriculum.addEducationLevel(actor, required(body.code(), "code"),
                required(body.name(), "name"), oneOf(SecondaryStage.class, body.stage(), "stage"));
        return new Created(id.value().toString());
    }

    @PutMapping("/levels/{levelId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void editLevel(Actor actor, @PathVariable String levelId, @RequestBody LevelChanges body) {
        curriculum.editEducationLevel(actor, new EducationLevelId(id(levelId, "levelId")), required(body.code(), "code"),
                required(body.name(), "name"), oneOf(SecondaryStage.class, body.stage(), "stage"));
    }

    // ---- Subjects (SRS 5.2, 21.6) ----

    @GetMapping("/subjects")
    List<Subject> subjects() {
        return curriculum.subjects().stream().map(Subject::from).toList();
    }

    @PostMapping("/subjects")
    @ResponseStatus(HttpStatus.CREATED)
    Created createSubject(Actor actor, @RequestBody Name body) {
        SubjectId id = curriculum.createSubject(actor, required(body.name(), "name"));
        return new Created(id.value().toString());
    }

    @PutMapping("/subjects/{subjectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void renameSubject(Actor actor, @PathVariable String subjectId, @RequestBody Name body) {
        curriculum.renameSubject(actor, new SubjectId(id(subjectId, "subjectId")), required(body.name(), "name"));
    }

    // ---- Topics (SRS 5.3) ----

    @GetMapping("/subjects/{subjectId}/topics")
    List<Topic> topics(@PathVariable String subjectId) {
        SubjectId subject = existing(subjectId);
        return curriculum.topicsOf(subject).stream().map(Topic::from).toList();
    }

    @PostMapping("/subjects/{subjectId}/topics")
    @ResponseStatus(HttpStatus.CREATED)
    Created createTopic(Actor actor, @PathVariable String subjectId, @RequestBody Name body) {
        TopicId id = curriculum.createTopic(actor, new SubjectId(id(subjectId, "subjectId")),
                required(body.name(), "name"));
        return new Created(id.value().toString());
    }

    @PutMapping("/topics/{topicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void renameTopic(Actor actor, @PathVariable String topicId, @RequestBody Name body) {
        curriculum.renameTopic(actor, new TopicId(id(topicId, "topicId")), required(body.name(), "name"));
    }

    /** An unknown subject has no topics to list: it is not found, as elsewhere in the API. */
    private SubjectId existing(String subjectId) {
        SubjectId subject = new SubjectId(id(subjectId, "subjectId"));
        if (!curriculum.subjectExists(subject)) {
            throw new NotFoundException("No subject " + subject.value());
        }
        return subject;
    }
}
