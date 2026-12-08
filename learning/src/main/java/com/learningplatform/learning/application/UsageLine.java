package com.learningplatform.learning.application;

import com.learningplatform.sharedkernel.ResourceRef;

/** How often a resource was opened in a period, and by how many different students. */
public record UsageLine(ResourceRef resource, String title, int opens, int students) {
}
