// Use case: watching a recorded lesson (SRS 6.2, 8.2): play it (FR-013) from where the student stopped (FR-014), keep
// that place, mark it completed (FR-061) and keep it among the favourites (FR-016).
import { createDescriber } from './resources.js';

export function createPlayer({ api }) {
  const describe = createDescriber({ api });

  /** SRS 8.2: the materials and papers on the lesson's topic (FR-011); none for a lesson with no topic. */
  async function relatedTo(resource) {
    if (!resource.topicId) return [];
    const found = await Promise.all(['ACADEMIC_MATERIAL', 'QUESTION_PAPER']
      .map(type => api.search({ type, topicId: resource.topicId })));
    return Promise.all(found.flat().map(describe));
  }

  /** FR-048: a premium lesson the student has not bought does not open (403); its page shows the price instead. */
  async function openOrLocked(id) {
    try {
      return await api.open('lessons', id);
    } catch (error) {
      if (error.status === 403) return null;
      throw error;
    }
  }

  return {
    /**
     * The lesson, its video and where to start. Opening it comes first: that records the viewing (FR-059), which
     * the server needs before it keeps a position (A-28).
     */
    async load(id) {
      const resource = await api.describe('lessons', id);
      const [lesson, related, delivery] = await Promise.all([describe(resource), relatedTo(resource), openOrLocked(id)]);
      if (!delivery) return { lesson, related, locked: true, url: null, resumeAt: 0, completed: false, saved: false };
      const [progress, saved] = await Promise.all([api.progress(id), api.saved()]);
      return {
        lesson,
        related,
        locked: false,
        url: delivery.url,
        resumeAt: progress.completed ? 0 : progress.positionSeconds,
        completed: progress.completed,
        saved: saved.some(item => item.type === 'LESSON' && item.id === id),
      };
    },

    /** FR-014: whole seconds, never past the lesson's end, which the server refuses. */
    savePosition: (lesson, seconds) =>
      api.savePosition(lesson.id, Math.min(Math.floor(seconds), lesson.durationSeconds ?? Number.MAX_SAFE_INTEGER)),

    /** FR-061 */
    complete: lesson => api.complete(lesson.id),

    /** FR-016 */
    favourite: lesson => api.save('lessons', lesson.id),
    unfavourite: lesson => api.unsave('lessons', lesson.id),
  };
}
