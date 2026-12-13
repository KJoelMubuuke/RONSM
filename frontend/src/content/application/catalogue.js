// Use cases: browsing the published lessons, academic materials, question papers and premium guides (SRS 6.2 to
// 6.5, 8). The API gives ids for the class, subject and topic; the catalogue turns them into the names a student
// reads, fetching the curriculum once.

const MATERIAL_TYPES = { NOTES: 'Notes', SUMMARY: 'Summary', FORMULA_SHEET: 'Formula sheet', DIAGRAM: 'Diagram', REVISION_AID: 'Revision aid' };
const EXAMINATION_TYPES = { PAST_PAPER: 'Past paper', PRACTICE_PAPER: 'Practice paper' };

/** @param api content/infrastructure/content-api.js, or a fake in tests */
export function createCatalogue({ api }) {
  const once = load => { let result; return () => (result ??= load()); };
  const levels = once(() => api.levels());
  const subjects = once(() => api.subjects());
  const topics = new Map();
  const topicsOf = subjectId => {
    if (!subjectId) return Promise.resolve([]);
    if (!topics.has(subjectId)) topics.set(subjectId, api.topicsOf(subjectId));
    return topics.get(subjectId);
  };

  /** FR-012, FR-028, FR-036, FR-042: what a card and a details page show, with what only some kinds have. */
  async function describe(resource) {
    const [allLevels, allSubjects, subjectTopics] = await Promise.all([levels(), subjects(), topicsOf(resource.subjectId)]);
    const name = (list, id, field = 'name') => list.find(item => item.id === id)?.[field] ?? '';
    const card = {
      id: resource.id,
      title: resource.title,
      description: resource.description,
      subject: name(allSubjects, resource.subjectId),
      level: name(allLevels, resource.educationLevelId, 'code'),
      topic: name(subjectTopics, resource.topicId),
      access: resource.accessLevel,
      price: resource.accessLevel === 'PREMIUM' && resource.price ? money(resource.price) : null,
      educationLevelId: resource.educationLevelId,
      subjectId: resource.subjectId,
      topicId: resource.topicId,
    };
    switch (resource.type) {
      case 'LESSON':
        return { ...card, duration: minutes(resource.durationSeconds) };
      case 'ACADEMIC_MATERIAL':
        return { ...card, materialType: MATERIAL_TYPES[resource.materialType] ?? '', updated: day(resource.updatedAt), downloadable: Boolean(resource.downloadable) };
      case 'QUESTION_PAPER':
        return {
          ...card, examinationType: EXAMINATION_TYPES[resource.examinationType] ?? '', year: resource.year ?? null,
          source: resource.source ?? '', downloadable: Boolean(resource.downloadable),
        };
      case 'PREMIUM_GUIDE':
        return { ...card, questionPaperId: resource.questionPaperId ?? null, previewAvailable: Boolean(resource.previewAvailable) };
      default:
        return card;
    }
  }

  /** The API filters by curriculum, year, examination type and keyword; free or premium, and a material's kind, are chosen here. */
  async function find(type, { access, materialType, ...filters }) {
    const found = await api.search({ type, ...filters });
    const wanted = found.filter(resource => (!access || resource.accessLevel === access)
      && (!materialType || resource.materialType === materialType));
    return Promise.all(wanted.map(describe));
  }

  const titled = guide => ({ id: guide.id, title: guide.title });

  return {
    /** What a card or a details page shows of any resource, in any status (SRS 6.10). */
    describe,

    /** FR-010, FR-005: the classes and subjects to filter by, starting at the class the student chose. */
    async choices() {
      const [allLevels, allSubjects, profile] = await Promise.all([levels(), subjects(), api.profile()]);
      return { levels: allLevels, subjects: allSubjects, levelId: profile?.educationLevelId ?? '' };
    },

    /** FR-011 */
    topicsOf,

    /**
     * FR-010, FR-011: the class, subject and topic a page is about, found by their ids (null when not in the
     * curriculum), with the subject's topics. A link that names no class means the class the student chose (FR-005).
     */
    async place({ educationLevelId, subjectId, topicId }) {
      const [allLevels, allSubjects, subjectTopics, profile] = await Promise.all(
        [levels(), subjects(), topicsOf(subjectId), educationLevelId ? null : api.profile()]);
      const levelId = educationLevelId || profile?.educationLevelId;
      const of = (list, id) => list.find(item => item.id === id) ?? null;
      return {
        level: of(allLevels, levelId),
        subject: of(allSubjects, subjectId),
        topic: of(subjectTopics, topicId),
        topics: subjectTopics,
      };
    },

    /** FR-010, FR-011, FR-020, SRS 8.2: by class, subject, topic, keyword and access. */
    lessons: ({ educationLevelId, subjectId, topicId, keyword, access }) =>
      find('LESSON', { educationLevelId, subjectId, topicId, keyword, access }),

    /** FR-012 */
    lesson: async id => describe(await api.describe('lessons', id)),

    /** FR-021, FR-028: by class, subject, topic, keyword, kind and access. */
    materials: ({ educationLevelId, subjectId, topicId, keyword, materialType, access }) =>
      find('ACADEMIC_MATERIAL', { educationLevelId, subjectId, topicId, keyword, materialType, access }),

    /** FR-022, FR-029 */
    material: async id => describe(await api.describe('materials', id)),

    /**
     * FR-030 to FR-033, FR-040, SRS 8.3: by class, subject, topic, year, examination type and keyword. Each paper
     * names the published guides that solve it (FR-039), found with one more search, not one per paper.
     */
    async papers({ educationLevelId, subjectId, topicId, year, examinationType, keyword }) {
      const [papers, guides] = await Promise.all([
        find('QUESTION_PAPER', { educationLevelId, subjectId, topicId, year, examinationType, keyword }),
        api.search({ type: 'PREMIUM_GUIDE' })]);
      return papers.map(paper => ({ ...paper, guides: guides.filter(guide => guide.questionPaperId === paper.id).map(titled) }));
    },

    /** FR-033: the years of the published papers, newest first. */
    async paperYears() {
      const papers = await api.search({ type: 'QUESTION_PAPER' });
      return [...new Set(papers.map(paper => paper.year).filter(Boolean))].sort((a, b) => b - a);
    },

    /** FR-036, FR-039: one paper, with the published guides that solve it. */
    async paper(id) {
      const [paper, guides] = await Promise.all([api.describe('question-papers', id), api.guidesFor(id)]);
      return { ...(await describe(paper)), guides: guides.map(titled) };
    },

    /** FR-041, FR-042: by class, subject and keyword. */
    guides: ({ educationLevelId, subjectId, keyword }) => find('PREMIUM_GUIDE', { educationLevelId, subjectId, keyword }),

    /** FR-042 */
    guide: async id => describe(await api.describe('premium-guides', id)),
  };
}

/** Whole minutes, at least 1, so a short lesson never shows "0 min". */
function minutes(seconds) {
  return seconds ? `${Math.max(1, Math.round(seconds / 60))} min` : '';
}

function money({ amount, currency }) {
  return `${currency} ${Number(amount).toLocaleString('en-US', { maximumFractionDigits: 2 })}`;
}

/** FR-029: '12 Nov 2026', the day in UTC, as the API's times are. */
/** '12 Dec 2026' */
export function day(instant) {
  return instant ? new Date(instant).toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric', timeZone: 'UTC' }) : '';
}
