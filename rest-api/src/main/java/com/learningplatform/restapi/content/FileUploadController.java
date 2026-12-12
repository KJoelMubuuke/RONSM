package com.learningplatform.restapi.content;

import com.learningplatform.content.api.PreparedUpload;
import com.learningplatform.content.api.UploadKind;
import com.learningplatform.content.application.FileStorageService;
import com.learningplatform.sharedkernel.Actor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.learningplatform.restapi.http.Fields.oneOf;
import static com.learningplatform.restapi.http.Fields.required;

/**
 * SRS 14.2 step 30: a creator or administrator asks where to send a new file, sends it there with a PUT (straight
 * to file storage, not through this server), then creates the resource with the storage key (SRS 9.3, A-37).
 */
@RestController
@Transactional // one request, one transaction, as every controller (ArchitectureTest)
@RequestMapping("/api/content")
class FileUploadController {

    /** {@code kind}: VIDEO, DOCUMENT or TRANSCRIPT; {@code contentType}: the file's, such as application/pdf. */
    public record UploadRequest(String kind, String contentType) {
    }

    /** {@code format} is the document's (PDF, PNG or JPEG), null for a video or a transcript. */
    public record Upload(String storageKey, String uploadUrl, String expiresAt, String format) {

        static Upload from(PreparedUpload prepared) {
            return new Upload(prepared.location().key(), prepared.uploadUrl().toString(), prepared.expiresAt().toString(),
                    prepared.format().map(Enum::name).orElse(null));
        }
    }

    private final FileStorageService files;

    FileUploadController(FileStorageService files) {
        this.files = files;
    }

    @PostMapping("/uploads")
    Upload prepare(Actor actor, @RequestBody UploadRequest body) {
        return Upload.from(files.prepareUpload(actor, oneOf(UploadKind.class, body.kind(), "kind"),
                required(body.contentType(), "contentType")));
    }
}
