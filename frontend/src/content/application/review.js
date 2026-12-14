// Use cases: reviewing and publishing content (SRS 4.3, 6.10, 14.1, 16.1, 16.2, FR-019, FR-038, FR-047, FR-049,
// FR-057). Administrators see what waits for review and what is approved but not yet published. They approve, confirm
// the distribution rights and publish, or send a submission back to its creator as a draft. Published content can be
// featured on the home screen, or archived. The API checks every step and its order.
import { day } from '../../shared/format.js';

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
      published: day(resource.publishedAt),
      featured: Boolean(resource.featured),
      source: resource.source ?? '',
      // FR-049: a premium resource is published only with a price
      needsPrice: resource.accessLevel === 'PREMIUM' && !resource.price,
    };
  }

  /** FR-051: what an edit form starts from, as the API holds it; the attribution is the resource's source (SRS 16.1). */
  const fieldsOf = ({ resource, origin }) => ({
    title: resource.title,
    description: resource.description ?? '',
    educationLevelId: resource.educationLevelId,
    subjectId: resource.subjectId,
    topicId: resource.topicId ?? '',
    origin,
    attribution: resource.source ?? '',
    price: resource.price ? String(resource.price.amount) : '',
  });

  /** FR-039: the title of the paper a guide solves; null when it solves none, or the paper is gone. */
  async function paperTitle(paperId) {
    if (!paperId) return null;
    try {
      return (await api.managedOne('question-papers', paperId)).resource.title;
    } catch {
      return null;
    }
  }

  const listed = async filters => Promise.all((await api.managed(filters)).map(managed => describe(managed.resource)));

  /** FR-039: the title of each paper the guides solve. An administrator reads every paper; a creator, the published ones. */
  async function paperTitles(guides, own) {
    const ids = [...new Set(guides.map(guide => guide.questionPaperId).filter(Boolean))];
    if (!ids.length) return new Map();
    if (!own) return new Map((await api.managed({ type: 'QUESTION_PAPER' })).map(({ resource }) => [resource.id, resource.title]));
    return new Map(await Promise.all(ids.map(async id => {
      try {
        return [id, (await api.describe('question-papers', id)).title];
      } catch {
        return [id, null];
      }
    })));
  }

  return {
    /** SRS 14.1: what waits for review, and what is approved but not yet published. */
    async queue() {
      const [waiting, approved] = await Promise.all([api.reviewQueue(), listed({ status: 'APPROVED' })]);
      return { waiting: await Promise.all(waiting.map(describe)), approved };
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
        fields: fieldsOf(managed),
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

    /** SRS 6.10: what students can find now, most recently changed first. */
    published: () => listed({ status: 'PUBLISHED' }),

    /** SRS 4.3: what was withdrawn. An archived item is read-only, so it last changed when it was archived. */
    async archived() {
      return (await listed({ status: 'ARCHIVED' })).map(item => ({ ...item, archived: item.updated }));
    },

    /** FR-057: highlighted on the home screen, or no longer. */
    setFeatured: ({ kind, id }, featured) => api.setFeatured(kind, id, featured),

    /** SRS 4.3, FR-047: out of the catalogue for good; those who bought it keep it (A-18). */
    archive: ({ kind, id }) => api.archive(kind, id),

    /**
     * SRS 6.10, 14.1: every item of one kind, in any status, most recently changed first. SRS 4.2: a content creator
     * (own) sees only their own work. FR-039: a guide names the paper it solves.
     */
    async manage(type, { own = false } = {}) {
      const items = own
        ? await Promise.all((await api.mine()).filter(resource => resource.type === type).map(describe))
        : await listed({ type });
      if (type !== 'PREMIUM_GUIDE') return items;
      const papers = await paperTitles(items, own);
      return items.map(item => ({ ...item, paper: papers.get(item.questionPaperId) ?? null }));
    },
  };
}
