package com.learningplatform.commerce.application;

import com.learningplatform.sharedkernel.Money;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** SRS 4.3, 14.1 "sales reports": completed, non-refunded purchases in [from, to), best-selling first (A-27). */
public record SalesReport(Instant from, Instant to, List<SalesLine> lines) {

    public SalesReport {
        lines = List.copyOf(lines);
    }

    /** Revenue per currency; amounts in different currencies are never added together. */
    public Map<Currency, Money> totals() {
        return lines.stream().collect(Collectors.toMap(line -> line.revenue().currency(), SalesLine::revenue, Money::plus));
    }
}
