// Use cases: reviewing and publishing content (SRS 6.10, 14.1, 16.1, 16.2, FR-019, FR-038, FR-049). Administrators
// see what waits for review and what is approved but not yet published. They approve, confirm the distribution
// rights and publish, or send a submission back to its creator as a draft. The API checks every step and its order.
import { day } from './catalogue.js';

const KINDS = { LESSON: 'lessons', ACADEMIC_MATERIAL: 'materials', QUESTION_PAPER: 'question-papers', PREMIUM_GUIDE: 'premium-guides' };
const TYPES = { LESSON: 'Recorded lesson', ACADEMIC_MATERIAL: 'Academic material', QUESTION_PAPER: 'Question paper', PREMIUM_GUIDE: 'Premium guide' };
const STATUSES = { DRAFT: 'Draft', SUBMITTED_FOR_REVIEW: 'Submitted for review', APPROVED: 'Approved', PUBLISHED: 'Published', ARCHIVED: 'Archived' };
/** SRS 16.1 */
const ORIGINS = {
  ORIGINAL: 'Original to the platform', TEACHER_CREATED: 'Teacher-created', OFFICIAL_EXAMINATION: 'Official examination',
  THIRD_PARTY: 'Third-party', LICENSED: 'Licensed',
};

/**
 * @param api       content/infrastructure/content-api.js, or a fake in tests
 * @param catalogue content/application/catalogue.js, which names the class, subject and topic
 */
export function createReview({ api, catalogue }) {
  async function describe(resource) {
    return {
      ...(await catalogue.describe(resource)),
      type: resource.type,
      kind: KINDS[resource.type],
      typeLabel: TYPES[resource.type],
      status: resource.status,
      statusLabel: STATUSES[resource.status] ?? resource.status,
      updated: day(resource.updatedAt),
      source: resource.source ?? '',
      // FR-049: a premium resource is published only with a price
      needsPrice: resource.accessLevel === 'PREMIUM' && !resource.price,
    };
  }

  /** FR-039: the title of the paper a guide solves; null when it solves none, or the paper is gone. */
  async function paperTitle(paperId) {
    if (!paperId) return null;
    try {
      return (await api.managedOne('question-papers', paperId)).resource.title;
    } catch {
      return null;
    }
  }

  return {
    /** SRS 14.1: what waits for review, and what is approved but not yet published. */
    async queue() {
      const [waiting, approved] = await Promise.all([api.reviewQueue(), api.managed({ status: 'APPROVED' })]);
      return {
        waiting: await Promise.all(waiting.map(describe)),
        approved: await Promise.all(approved.map(managed => describe(managed.resource))),
      };
    },

    /** SRS 6.10, 16.1: one item in any status, with its origin and whether its distribution rights are confirmed. */
    async item(kind, id) {
      const managed = await api.managedOne(kind, id);
      const described = await describe(managed.resource);
      return {
        ...described,
        origin: ORIGINS[managed.origin] ?? managed.origin,
        rightsConfirmed: managed.rightsConfirmed,
        paper: await paperTitle(managed.resource.questionPaperId),
      };
    },

    /**
     * FR-019: approve a submission; SRS 16.1, FR-038: confirm its rights; FR-049: give a premium item its price; then
     * publish. An approved item skips the approval. A step that fails after the approval says how far it went.
     */
    async approveAndPublish(item, { price }) {
      const { kind, id, title } = item;
      if (item.needsPrice && !price) throw new Error('Set the price first: a premium resource is published only with a price.');
      if (item.status === 'SUBMITTED_FOR_REVIEW') await api.approve(kind, id);
      try {
        if (!item.rightsConfirmed) await api.confirmRights(kind, id);
        if (item.needsPrice) await api.setPrice(kind, id, { amount: Number(price), currency: 'UGX' });
        await api.publish(kind, id);
      } catch (error) {
        throw new Error(`“${title}” was approved, but not published: ${error.message}`);
      }
    },

    /** FR-019: back to its creator as a draft. */
    requestChanges: (kind, id) => api.requestChanges(kind, id),
  };
}
