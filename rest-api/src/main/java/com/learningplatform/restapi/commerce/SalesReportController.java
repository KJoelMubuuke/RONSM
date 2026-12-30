package com.learningplatform.restapi.commerce;

import com.learningplatform.commerce.api.LessonPassPlan;
import com.learningplatform.commerce.api.PurchaseItem;
import com.learningplatform.commerce.application.SalesLine;
import com.learningplatform.commerce.application.SalesReport;
import com.learningplatform.commerce.application.TransactionAdminService;
import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.restapi.content.ResourcePaths;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ResourceRef;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Sales reports for administrators (SRS 4.3, 14.1): completed, non-refunded purchases from the first day to the last,
 * both included, best-selling first. Days are UTC days (A-41). Totals are per currency, never added across currencies.
 */
@RestController
@Transactional(readOnly = true)
class SalesReportController {

    record Line(String resource, String title, int purchases, PurchaseJson.Price revenue) { }

    record Report(String from, String to, List<Line> lines, List<PurchaseJson.Price> totals) { }

    private final TransactionAdminService transactions;
    private final ContentQueryService catalog;

    SalesReportController(TransactionAdminService transactions, ContentQueryService catalog) {
        this.transactions = transactions;
        this.catalog = catalog;
    }

    @GetMapping("/api/admin/sales-report")
    Report report(Actor actor, @RequestParam("from") String from, @RequestParam("to") String to) {
        LocalDate first = day(from, "from");
        LocalDate last = day(to, "to");
        SalesReport report = transactions.salesReport(actor, first.atStartOfDay(ZoneOffset.UTC).toInstant(),
                last.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant());
        List<Line> lines = report.lines().stream()
                .map(this::line)
                .toList();
        return new Report(first.toString(), last.toString(), lines,
                report.totals().values().stream().map(PurchaseJson.Price::from).toList());
    }

    /** A pass sold is reported as {@code lesson-passes/WEEKLY} (A-52). */
    private Line line(SalesLine line) {
        PurchaseJson.Price revenue = PurchaseJson.Price.from(line.revenue());
        return switch (line.item()) {
            case PurchaseItem.ResourceItem(ResourceRef resource) -> new Line(ResourcePaths.path(resource),
                    catalog.find(resource).map(ResourceSummary::title).orElse(null), line.purchases(), revenue);
            case PurchaseItem.LessonPassItem(LessonPassPlan plan) -> new Line(LessonPasses.KIND + "/" + plan.name(),
                    LessonPasses.title(plan), line.purchases(), revenue);
        };
    }

    private static LocalDate day(String text, String name) {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException malformed) {
            throw new IllegalArgumentException("Parameter '" + name + "' must be a day like 2025-01-31, not " + text);
        }
    }
}
