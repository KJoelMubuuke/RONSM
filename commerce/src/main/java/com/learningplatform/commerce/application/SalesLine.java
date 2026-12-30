package com.learningplatform.commerce.application;

import com.learningplatform.commerce.api.PurchaseItem;
import com.learningplatform.sharedkernel.Money;

/** Sales of one resource, or of one kind of lesson pass, in one currency during a report period. */
public record SalesLine(PurchaseItem item, int purchases, Money revenue) {
}
