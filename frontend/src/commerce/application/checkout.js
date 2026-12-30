// Use cases: a student buys a premium resource (SRS 12.1, 12.2). The price is the one shown (FR-064); access comes
// only after the server has asked the provider whether the money arrived (FR-045, FR-066). Until a real provider
// is chosen (SRS 20 item 57), the test provider stands in for it, and no money moves (A-38).
import { day, money } from '../../shared/format.js';

/** Where each kind of resource lives in the API (content's paths); a lesson pass is bought as the kind lesson-passes (A-52). */
const KINDS = {
  LESSON: 'lessons', ACADEMIC_MATERIAL: 'materials', QUESTION_PAPER: 'question-papers', PREMIUM_GUIDE: 'premium-guides',
  LESSON_PASS: 'lesson-passes',
};
const NOUNS = { LESSON: 'Lesson', ACADEMIC_MATERIAL: 'Material', QUESTION_PAPER: 'Question Paper', PREMIUM_GUIDE: 'Guide', LESSON_PASS: 'Lesson Pass' };
export const PASSES = 'lesson-passes';
const METHODS = { MOBILE_MONEY: 'Mobile Money', CARD: 'Card (Visa or Mastercard)', GOOGLE_PLAY: 'Google Play', APP_STORE: 'App Store' };
/** SRS 12.3 */
export const STATUSES = {
  INITIATED: 'Initiated', PENDING: 'Pending', COMPLETED: 'Completed', FAILED: 'Failed', CANCELLED: 'Cancelled', REFUNDED: 'Refunded',
};

/** FR-050, FR-067: a purchase as its receipt and the history show it. */
export function receiptOf(purchase) {
  return {
    id: purchase.id,
    kind: KINDS[purchase.type],
    resourceId: purchase.resourceId,
    noun: NOUNS[purchase.type] ?? 'Item',
    title: purchase.title ?? 'A removed item',
    amount: money(purchase.price),
    method: METHODS[purchase.method] ?? purchase.method,
    paidWith: purchase.method,
    reference: purchase.transactionReference ?? '',
    status: purchase.status,
    statusLabel: STATUSES[purchase.status] ?? purchase.status,
    started: day(purchase.initiatedAt),
    completed: day(purchase.completedAt),
  };
}

/** @param api commerce/infrastructure/commerce-api.js, or a fake in tests */
export function createCheckout({ api }) {
  let curriculum;
  const names = () => (curriculum ??= Promise.all([api.levels(), api.subjects()]).then(([levels, subjects]) => ({
    levels: new Map(levels.map(level => [level.id, level])),
    subjects: new Map(subjects.map(subject => [subject.id, subject])),
  })));

  /** A-52: a pass, what it opens and for how long, its price, and the other passes to choose from instead. */
  async function pass(id) {
    const { offers, activeUntil } = await api.lessonPasses();
    const chosen = offers.find(offer => offer.plan === id);
    if (!chosen) return null;
    return {
      kind: PASSES,
      id,
      title: chosen.title,
      place: `Every premium lesson, in every class, for ${chosen.days} ${chosen.days === 1 ? 'day' : 'days'}`,
      price: money(chosen.price),
      premium: true,
      runningUntil: activeUntil ? day(activeUntil) : null,
      plans: offers.map(offer => ({ id: offer.plan, label: `${offer.title} • ${money(offer.price)}`, current: offer.plan === id })),
    };
  }

  return {
    /** FR-042, FR-064: what is bought, where it sits in the curriculum and its price, before paying. */
    async item(kind, id) {
      if (kind === PASSES) return pass(id);
      const resource = await api.describe(kind, id);
      const { levels, subjects } = await names();
      return {
        kind,
        id: resource.id,
        title: resource.title,
        place: [subjects.get(resource.subjectId)?.name, levels.get(resource.educationLevelId)?.code,
          `Individual ${NOUNS[resource.type] ?? 'Item'}`].filter(Boolean).join(' • '),
        price: resource.price ? money(resource.price) : null,
        // A-52: a premium lesson has no price of its own; a lesson pass opens it
        premium: resource.accessLevel === 'PREMIUM' && (Boolean(resource.price) || resource.type === 'LESSON'),
      };
    },

    /**
     * FR-065: the ways to pay that are switched on; in test mode they say that no money moves (A-38). With a real
     * Mobile Money provider, whichever it is (A-43), the student gives a mobile money number and network.
     */
    async options() {
      const { methods, testMode, provider = testMode ? 'test' : 'none' } = await api.options();
      const live = !testMode && provider !== 'none';
      return {
        testMode,
        provider,
        live,
        mobileMoney: live && methods.includes('MOBILE_MONEY'),
        card: live && methods.includes('CARD'),
        methods: methods.map(value => ({ value, label: `${METHODS[value] ?? value}${testMode ? ' (test: no money moves)' : ''}` })),
      };
    },

    /**
     * FR-047, SRS 12.2 step 14: the student's earlier purchase of this resource, if it completed (they have it) or is
     * still pending (paying again could charge them twice). A pass bought before does not count (A-52).
     */
    async earlier(kind, id) {
      const mine = (await api.history()).filter(purchase => KINDS[purchase.type] === kind && purchase.resourceId === id);
      const withStatus = status => mine.find(purchase => purchase.status === status);
      // A-52: passes add up, so one bought before does not stop another
      const [owned, pending] = [kind === PASSES ? null : withStatus('COMPLETED'), withStatus('PENDING')];
      return { owned: owned ? receiptOf(owned) : null, pending: pending ? receiptOf(pending) : null };
    },

    /**
     * SRS 12.1 steps 4 to 7: records the price shown, then pays through the real Mobile Money provider, or the test
     * provider in test mode; the purchase keeps the provider's reference. The payment stays pending until the provider
     * says how it ended.
     */
    async buy({ kind, id }, method, { testMode, mobileMoney, card }, payer = {}) {
      if (card && method === 'CARD') { // A-44: the card is typed on the provider's page, never on ours
        const purchase = await api.start(kind, id, method);
        const opened = await api.startCardCheckout({ purchaseId: purchase.id });
        return { id: purchase.id, redirect: opened.redirect };
      }
      if (mobileMoney && method !== 'CARD') {
        const purchase = await api.start(kind, id, method);
        const charged = await api.chargeMobileMoney({ purchaseId: purchase.id, phoneNumber: payer.phoneNumber, network: payer.network });
        return { id: purchase.id, redirect: charged.redirect ?? null };
      }
      if (!testMode) throw new Error('Payments are not available yet. Please try again later.');
      const started = await api.start(kind, id, method);
      const { reference } = await api.startTestPayment(started.price);
      return receiptOf(await api.pay(started.id, reference));
    },

    /** A-43: MTN or Airtel, guessed from the start of a Ugandan number; null when the number does not say. */
    networkOf(number) {
      const digits = String(number ?? '').replace(/[\s()+-]/g, '').replace(/^256/, '0');
      if (/^07[678]/.test(digits)) return 'MTN';
      if (/^07[045]/.test(digits)) return 'AIRTEL';
      return null;
    },

    /** FR-068: the student's purchases, newest first. */
    async history() {
      return (await api.history()).map(receiptOf);
    },

    /** FR-050, FR-067: one of the student's purchases. */
    async receipt(id) {
      return receiptOf(await api.purchase(id));
    },

    /** SRS 12.2 step 14: the server asks the provider again about a pending payment. */
    async check(id) {
      return receiptOf(await api.check(id));
    },

    /** A-38: the test provider is told how the payment ended, then the server asks it, as it would ask a real one. */
    async simulate({ id, reference }, outcome) {
      await api.settleTestPayment(reference, outcome);
      return receiptOf(await api.check(id));
    },
  };
}
