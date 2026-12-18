package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Buying a premium resource over HTTP, paid through the test provider (SRS 12, FR-044 to FR-050, FR-064 to FR-072,
 * A-38). The tests run with {@code platform.payments.mode=test}; the student pays the guide's price of UGX 5,000.
 */
class PaymentApiTest extends ContentApiTest {

    private static final String MOBILE_MONEY = "MOBILE_MONEY";
    private static final String PURCHASED = "/api/learning/purchased";

    String guide;

    @BeforeEach
    void aGuideForSale() {
        guide = publishedGuide(null, null);
    }

    Http.Reply buy(String token) {
        return http.post("/api/purchases", Map.of("kind", "premium-guides", "id", guide, "method", MOBILE_MONEY), token);
    }

    String bought(String token) {
        Http.Reply purchase = buy(token);
        assertEquals(201, purchase.status(), String.valueOf(purchase.body()));
        return purchase.text("id");
    }

    /** The test provider begins a payment, as the provider's checkout would, and gives its reference. */
    String testPayment(long amount, String token) {
        Http.Reply payment = http.post("/api/test-payments", Map.of("amount", money(amount)), token);
        assertEquals(201, payment.status(), String.valueOf(payment.body()));
        return payment.text("reference");
    }

    Http.Reply pay(String purchase, String reference, String token) {
        return http.post("/api/purchases/" + purchase + "/payment", Map.of("transactionReference", reference), token);
    }

    void settle(String reference, String outcome) {
        assertEquals(204, http.post("/api/test-payments/" + reference, Map.of("outcome", outcome), studentToken).status());
    }

    Http.Reply check(String purchase, String token) {
        return http.post("/api/purchases/" + purchase + "/check", null, token);
    }

    int open(String token) {
        return http.post("/api/content/premium-guides/" + guide + "/open", null, token).status();
    }

    /** A purchase paid in full and verified. */
    String completed(String token) {
        String purchase = bought(token);
        String reference = testPayment(5000, token);
        assertEquals(200, pay(purchase, reference, token).status());
        settle(reference, "SUCCEEDED");
        assertEquals("COMPLETED", check(purchase, token).text("status"));
        return purchase;
    }

    @Test
    void mobileMoneyIsOfferedThroughTheTestProvider() { // FR-065, A-38
        Http.Reply options = http.get("/api/payments/options", studentToken);

        assertEquals(200, options.status());
        assertEquals(List.of(MOBILE_MONEY, "CARD"), options.json().get("methods")); // A-44
        assertEquals(true, options.json().get("testMode"));
    }

    @Test
    void aPurchaseStartsAtThePriceShown() { // FR-044, FR-064
        String title = http.get("/api/content/premium-guides/" + guide, studentToken).text("title");

        Http.Reply purchase = buy(studentToken);

        assertEquals(201, purchase.status(), String.valueOf(purchase.body()));
        assertEquals("INITIATED", purchase.text("status"));
        assertEquals("PREMIUM_GUIDE", purchase.text("type"));
        assertEquals(guide, purchase.text("resourceId"));
        assertEquals(title, purchase.text("title"));
        Map<?, ?> price = (Map<?, ?>) purchase.json().get("price");
        assertEquals(5000, ((Number) price.get("amount")).intValue());
        assertEquals("UGX", price.get("currency"));
        assertEquals(MOBILE_MONEY, purchase.text("method"));
        assertNull(purchase.json().get("transactionReference"));
        assertNotNull(purchase.text("initiatedAt"));
    }

    @Test
    void aVerifiedPaymentGivesTheGuide() { // SRS 12.1, FR-045, FR-046, FR-066, FR-067
        String purchase = bought(studentToken);
        String reference = testPayment(5000, studentToken);

        Http.Reply pending = pay(purchase, reference, studentToken);
        assertEquals(200, pending.status(), String.valueOf(pending.body()));
        assertEquals("PENDING", pending.text("status"));
        assertEquals(reference, pending.text("transactionReference"));
        assertEquals(403, open(studentToken));

        settle(reference, "SUCCEEDED");
        Http.Reply completed = check(purchase, studentToken);

        assertEquals(200, completed.status());
        assertEquals("COMPLETED", completed.text("status"));
        assertNotNull(completed.text("completedAt"));
        assertEquals(200, open(studentToken));
    }

    @Test
    void aDeclinedPaymentGivesNothing() { // SRS 12.2, FR-069
        String purchase = bought(studentToken);
        String reference = testPayment(5000, studentToken);
        pay(purchase, reference, studentToken);

        settle(reference, "FAILED");

        assertEquals("FAILED", check(purchase, studentToken).text("status"));
        assertEquals(403, open(studentToken));
    }

    @Test
    void aPaymentOfAnotherAmountFails() { // A-22
        String purchase = bought(studentToken);
        String reference = testPayment(1000, studentToken);
        pay(purchase, reference, studentToken);

        settle(reference, "SUCCEEDED");

        assertEquals("FAILED", check(purchase, studentToken).text("status"));
    }

    @Test
    void aStudentCancelsBeforePaying() { // SRS 12.3, FR-069
        String purchase = bought(studentToken);

        assertEquals(204, http.post("/api/purchases/" + purchase + "/cancel", null, studentToken).status());

        assertEquals("CANCELLED", http.get("/api/purchases/" + purchase, studentToken).text("status"));
    }

    @Test
    void theHistoryHoldsTheStudentsOwnPurchasesNewestFirst() { // FR-050, FR-068
        String first = bought(studentToken);
        String second = bought(studentToken); // starting again cancels the unpaid first attempt (A-25)

        Http.Reply history = http.get("/api/purchases", studentToken);

        assertEquals(List.of(second, first), ids(history));
        assertEquals("CANCELLED", history.list().get(1).get("status"));
        assertEquals(List.of(), ids(http.get("/api/purchases", signIn(registered()))));
    }

    @Test
    void onlyTheBuyerOrAnAdministratorSeesAPurchase() { // FR-050, SRS 7.3
        String purchase = bought(studentToken);

        assertEquals(403, http.get("/api/purchases/" + purchase, signIn(registered())).status());
        assertEquals(200, http.get("/api/purchases/" + purchase, adminToken).status());
    }

    @Test
    void onlyStudentsBuyAndFreeResourcesAreNotSold() { // A-24
        String lesson = published(lesson(unique("Free lesson"), "FREE"), "lessons");

        assertEquals(403, buy(creatorToken).status());
        assertEquals(409, http.post("/api/purchases", Map.of("kind", "lessons", "id", lesson, "method", MOBILE_MONEY),
                studentToken).status());
    }

    @Test
    void aWayToPayThatIsNotOfferedIsRefused() { // FR-065, SRS 20 item 57
        assertEquals(400, http.post("/api/purchases", Map.of("kind", "premium-guides", "id", guide, "method", "GOOGLE_PLAY"),
                studentToken).status());
        assertEquals(400, http.post("/api/purchases", Map.of("kind", "premium-guides", "id", guide, "method", "CHEQUE"),
                studentToken).status());
        assertEquals(400, http.post("/api/purchases", Map.of("kind", "premium-guides", "id", guide), studentToken).status());
    }

    @Test
    void theTestProviderSettlesOnlyItsOwnPaymentsAndOnlyOnce() { // A-38
        String reference = testPayment(5000, studentToken);

        assertEquals(400, http.post("/api/test-payments/" + reference, Map.of("outcome", "PENDING"), studentToken).status());
        settle(reference, "CANCELLED");
        assertEquals(409, http.post("/api/test-payments/" + reference, Map.of("outcome", "SUCCEEDED"), studentToken).status());
        assertEquals(404, http.post("/api/test-payments/TEST-UNKNOWN", Map.of("outcome", "SUCCEEDED"), studentToken).status());
    }

    @Test
    void administratorsSeeEveryTransactionWithItsStudent() { // FR-068, SRS 14.1
        String contact = registered();
        String purchase = bought(signIn(contact));

        Http.Reply list = http.get("/api/admin/transactions", adminToken);
        assertEquals(200, list.status(), String.valueOf(list.body()));
        Map<String, Object> listed = list.list().stream().filter(row -> purchase.equals(row.get("id"))).findFirst().orElseThrow();
        assertEquals(contact, buyer(listed).get("contact"));
        assertEquals("INITIATED", listed.get("status"));

        Http.Reply one = http.get("/api/admin/transactions/" + purchase, adminToken);
        assertEquals(200, one.status());
        assertEquals(contact, buyer(one.json()).get("contact"));
        assertEquals(403, http.get("/api/admin/transactions", studentToken).status());
        assertEquals(403, http.get("/api/admin/transactions/" + purchase, studentToken).status());
    }

    @Test
    void anAdministratorRecordsARefundAndTheAccessEnds() { // FR-072, A-20, A-26
        String purchase = completed(studentToken);
        assertEquals(403, http.post("/api/admin/transactions/" + purchase + "/refund", null, studentToken).status());

        assertEquals(204, http.post("/api/admin/transactions/" + purchase + "/refund", null, adminToken).status());

        assertEquals("REFUNDED", http.get("/api/purchases/" + purchase, studentToken).text("status"));
        assertEquals(403, open(studentToken));
        assertEquals(409, http.post("/api/admin/transactions/" + purchase + "/refund", null, adminToken).status());
    }

    @Test
    void anAdministratorChecksAPendingPaymentAgain() { // FR-072, SRS 12.2 step 14
        String purchase = bought(studentToken);
        String reference = testPayment(5000, studentToken);
        pay(purchase, reference, studentToken);
        settle(reference, "SUCCEEDED");

        Http.Reply checked = check(purchase, adminToken);

        assertEquals("COMPLETED", checked.text("status"));
        assertEquals(200, open(studentToken));
    }

    @Test
    void aBoughtGuideIsInTheStudentsLibraryUntilItIsRefunded() { // FR-046, FR-072, A-20
        assertEquals(List.of(), ids(http.get(PURCHASED, studentToken)));

        String purchase = completed(studentToken);
        Http.Reply library = http.get(PURCHASED, studentToken);
        assertEquals(List.of(guide), ids(library));
        assertEquals("PREMIUM_GUIDE", library.list().getFirst().get("type"));

        assertEquals(204, http.post("/api/admin/transactions/" + purchase + "/refund", null, adminToken).status());
        assertEquals(List.of(), ids(http.get(PURCHASED, studentToken)));
    }

    @Test
    void aBoughtGuideStaysInTheLibraryAfterItIsArchived() { // FR-047, A-18
        completed(studentToken);

        assertEquals(204, http.post("/api/content/premium-guides/" + guide + "/archive", null, adminToken).status());

        assertEquals(List.of(guide), ids(http.get(PURCHASED, studentToken)));
    }

    @Test
    void theLibraryOfPurchasesIsAStudentsOwn() { // FR-046
        assertEquals(401, http.get(PURCHASED, null).status());
        assertEquals(403, http.get(PURCHASED, adminToken).status());
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> buyer(Map<String, Object> transaction) {
        return (Map<String, Object>) transaction.get("buyer");
    }
}
