// Use cases: the student's library (SRS 6.7): favourite lessons (FR-016), what they bought (FR-046, FR-047) and what
// they saved for later (FR-026, FR-063).
import { createDescriber, progressOf } from './resources.js';

export function createLibrary({ api }) {
  const describe = createDescriber({ api });

  /** FR-039: the title of the paper a guide solves, or null if there is none or the student cannot see it. */
  async function paperOf(item) {
    if (item.type !== 'PREMIUM_GUIDE' || !item.questionPaperId) return null;
    try {
      return (await api.describe('question-papers', item.questionPaperId)).title;
    } catch (error) {
      if (error.status === 404 || error.status === 403) return null;
      throw error;
    }
  }

  return {
    /** FR-016: the saved lessons, the most recently saved first, with how far each got (FR-014, FR-061). */
    async favouriteLessons() {
      const [saved, history] = await Promise.all([api.saved(), api.history()]);
      const lessons = saved.filter(resource => resource.type === 'LESSON');
      return Promise.all(lessons.map(async resource => {
        const line = history.find(item => item.resource.type === 'LESSON' && item.resource.id === resource.id);
        return { ...(await describe(resource)), progress: progressOf(resource.durationSeconds, line) };
      }));
    },

    /** FR-063: takes a resource out of the saved list. */
    forget: ({ kind, id }) => api.unsave(kind, id),

    /** FR-046, FR-063: what was bought, the saved resources that are not lessons, and how many lessons are saved. */
    async shelves() {
      const [purchased, saved] = await Promise.all([api.purchased(), api.saved()]);
      const others = saved.filter(resource => resource.type !== 'LESSON');
      return {
        purchased: await Promise.all(purchased.map(async resource => {
          const item = await describe(resource);
          return { ...item, paper: await paperOf(item) };
        })),
        savedLessons: saved.length - others.length,
        saved: await Promise.all(others.map(describe)),
      };
    },
  };
}
