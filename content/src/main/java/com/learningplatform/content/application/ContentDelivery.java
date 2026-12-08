package com.learningplatform.content.application;

import com.learningplatform.content.domain.StorageReference;
import com.learningplatform.sharedkernel.ResourceRef;

/**
 * Permission to open a resource: where its video or file is. A future infrastructure adapter turns the
 * storage reference into a short-lived signed URL (SRS 9.3, 13.3 "protected local storage").
 */
public record ContentDelivery(ResourceRef resource, StorageReference location, boolean downloadAllowed) {
}
