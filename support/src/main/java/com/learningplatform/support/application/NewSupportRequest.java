package com.learningplatform.support.application;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.support.api.SupportCategory;

/** {@code relatedResource} may be null unless the category is GUIDE_ERROR. */
public record NewSupportRequest(SupportCategory category, String message, ResourceRef relatedResource) {
}
