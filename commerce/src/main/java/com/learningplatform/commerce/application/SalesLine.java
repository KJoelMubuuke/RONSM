package com.learningplatform.commerce.application;

import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;

/** Sales of one resource in one currency during a report period. */
public record SalesLine(ResourceRef resource, int purchases, Money revenue) {
}
