// Use case: the student's learning progress (SRS 6.7): what they opened (FR-059, FR-060), how far each lesson got
// (FR-014) and which lessons they completed (FR-061).
import { day } from '../../shared/format.js';
import { createDescriber, progressOf } from './resources.js';

export function createProgress({ api }) {
  const describe = createDescriber({ api });

  return {
    /** The counts at the top of the page, the lessons with their progress, and the other resources opened. */
    async overview() {
      const [history, saved] = await Promise.all([api.history(), api.saved()]);
      const lines = await Promise.all(history.map(async line => ({
        ...(await describe(line.resource)),
        opened: day(line.lastAccessedAt),
        progress: progressOf(line.resource.durationSeconds, line),
      })));
      const lessons = lines.filter(item => item.type === 'LESSON');
      return {
        opened: lessons.length,
        completed: lessons.filter(item => item.progress.completed).length,
        saved: saved.length,
        lessons,
        others: lines.filter(item => item.type !== 'LESSON').map(({ progress, ...item }) => item),
      };
    },
  };
}
