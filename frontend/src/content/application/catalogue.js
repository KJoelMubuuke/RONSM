// Use cases: browsing the published lessons (SRS 6.2, 8.2). The API gives ids for the class, subject and topic;
// the catalogue turns them into the names a student reads, fetching the curriculum once.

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

  /** FR-012, FR-020: what a lesson card and the lesson page show. */
  async function describe(resource) {
    const [allLevels, allSubjects, subjectTopics] = await Promise.all([levels(), subjects(), topicsOf(resource.subjectId)]);
    const name = (list, id, field = 'name') => list.find(item => item.id === id)?.[field] ?? '';
    return {
      id: resource.id,
      title: resource.title,
      description: resource.description,
      subject: name(allSubjects, resource.subjectId),
      level: name(allLevels, resource.educationLevelId, 'code'),
      topic: name(subjectTopics, resource.topicId),
      duration: minutes(resource.durationSeconds),
      access: resource.accessLevel,
      price: resource.accessLevel === 'PREMIUM' && resource.price ? money(resource.price) : null,
      educationLevelId: resource.educationLevelId,
      subjectId: resource.subjectId,
      topicId: resource.topicId,
    };
  }

  return {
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
      const find = (list, id) => list.find(item => item.id === id) ?? null;
      return {
        level: find(allLevels, levelId),
        subject: find(allSubjects, subjectId),
        topic: find(subjectTopics, topicId),
        topics: subjectTopics,
      };
    },

    /**
     * FR-010, FR-011, FR-020, SRS 8.2. The API filters by class, subject, topic and keyword; free or premium is
     * chosen here, from what it answers.
     */
    async lessons({ educationLevelId, subjectId, topicId, keyword, access }) {
      const found = await api.search({ type: 'LESSON', educationLevelId, subjectId, topicId, keyword });
      const wanted = access ? found.filter(resource => resource.accessLevel === access) : found;
      return Promise.all(wanted.map(describe));
    },

    /** FR-012 */
    async lesson(id) {
      return describe(await api.describe('lessons', id));
    },
  };
}

/** Whole minutes, at least 1, so a short lesson never shows "0 min". */
function minutes(seconds) {
  return seconds ? `${Math.max(1, Math.round(seconds / 60))} min` : '';
}

function money({ amount, currency }) {
  return `${currency} ${Number(amount).toLocaleString('en-US', { maximumFractionDigits: 2 })}`;
}
