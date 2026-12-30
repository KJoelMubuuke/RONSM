// Adapter: the payment endpoints of the REST API (rest-api/README.md), the test provider (A-38), and the content and
// curriculum endpoints the payment screens read titles, prices and names from, behind the port the use cases call.

/** @param http shared/http.js */
export function createCommerceApi(http) {
  const encode = encodeURIComponent;
  return {
    /** FR-065: the ways to pay that are switched on, and whether they are the test provider's */
    options: () => http.get('/api/payments/options'),
    /** FR-044, FR-064: a purchase at the price shown */
    start: (kind, id, method) => http.post('/api/purchases', { kind, id, method }),
    /** FR-068: the student's own purchases, newest first */
    history: () => http.get('/api/purchases'),
    /** FR-050, FR-067: one purchase, its receipt */
    purchase: id => http.get(`/api/purchases/${encode(id)}`),
    /** FR-045, FR-066: records the provider's reference; the server asks the provider whether the money arrived */
    pay: (id, transactionReference) => http.post(`/api/purchases/${encode(id)}/payment`, { transactionReference }),
    /** SRS 12.2 step 14: asks the provider again about a pending payment */
    check: id => http.post(`/api/purchases/${encode(id)}/check`),
    /** SRS 12.3: the student gives up before paying */
    cancel: id => http.post(`/api/purchases/${encode(id)}/cancel`),
    /** A-43: starts the purchase's mobile money payment; answers the provider's page, or no page when the phone is asked */
    chargeMobileMoney: body => http.post('/api/mobile-money/charges', body),
    /** A-44: opens the card provider's page for the purchase and answers its address */
    startCardCheckout: body => http.post('/api/card/checkouts', body),
    /** A-38: the test provider begins a payment of this amount and gives its reference */
    startTestPayment: amount => http.post('/api/test-payments', { amount }),
    /** A-38: SUCCEEDED, FAILED or CANCELLED */
    settleTestPayment: (reference, outcome) => http.post(`/api/test-payments/${encode(reference)}`, { outcome }),
    /** FR-068, SRS 14.1: every transaction, with its student */
    transactions: () => http.get('/api/admin/transactions'),
    transaction: id => http.get(`/api/admin/transactions/${encode(id)}`),
    /** FR-072: records a refund made with the provider */
    refund: id => http.post(`/api/admin/transactions/${encode(id)}/refund`),
    /** A-52: the lesson passes on sale, and when the student's own pass ends */
    lessonPasses: () => http.get('/api/lesson-passes'),
    /** @param kind lessons, materials, question-papers or premium-guides */
    describe: (kind, id) => http.get(`/api/content/${kind}/${encode(id)}`),
    /** FR-049: every premium guide, in any status, for its price */
    priced: () => http.get('/api/content/manage?type=PREMIUM_GUIDE'),
    levels: () => http.get('/api/curriculum/levels'),
    subjects: () => http.get('/api/curriculum/subjects'),
  };
}
