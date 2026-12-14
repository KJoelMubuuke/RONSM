// Use case: the Student Dashboard (SRS 8.1): the student's class and the subjects to explore (FR-005), the lessons
// to continue (FR-060, FR-014), how much they opened and completed (FR-059, FR-061), the newest free papers, guides
// and lessons at their class (FR-030, FR-041, FR-057) and the materials recommended for them (FR-058).
import { createDescriber, paperOf, progressOf } from './resources.js';

/** How many of each the dashboard shows: one row of cards per section, as the design lays them out. */
export const SHOWN = { watching: 3, papers: 2, guides: 2, lessons: 3, materials: 3 };

export function createHome({ api }) {
  const describe = createDescriber({ api });
  const describeAll = list => Promise.all(list.map(describe));

  /** The newest of one kind at the student's class, or at every class when they chose none. */
  const newest = (type, level) => api.search(level ? { type, educationLevelId: level.id } : { type });

  return {
    async overview() {
      const [profile, levels, subjects, dashboard, history] = await Promise.all(
        [api.profile(), api.levels(), api.subjects(), api.dashboard(), api.history()]);
      const level = levels.find(item => item.id === profile.educationLevelId) ?? null;

      const [papers, guides, lessons, materials] = await Promise.all([
        newest('QUESTION_PAPER', level).then(found => found.filter(item => item.accessLevel === 'FREE')),
        newest('PREMIUM_GUIDE', level),
        newest('LESSON', level),
        api.recommended({ type: 'ACADEMIC_MATERIAL', limit: SHOWN.materials }),
      ]);

      const unfinished = dashboard.recent.filter(line => line.resource.type === 'LESSON' && !line.completed);
      const watching = await Promise.all(unfinished.slice(0, SHOWN.watching).map(async line => ({
        ...(await describe(line.resource)),
        progress: progressOf(line.resource.durationSeconds, line),
      })));
      const lessonsOpened = history.filter(line => line.resource.type === 'LESSON');

      return {
        level,
        subjects,
        watching,
        continueWith: watching[0] ?? null,
        counts: { opened: lessonsOpened.length, completed: lessonsOpened.filter(line => line.completed).length },
        papers: await describeAll(papers.slice(0, SHOWN.papers)),
        guides: await Promise.all(guides.slice(0, SHOWN.guides).map(async item => ({
          ...(await describe(item)),
          paper: await paperOf(api, item),
        }))),
        lessons: await describeAll(lessons.slice(0, SHOWN.lessons)),
        materials: await describeAll(materials.slice(0, SHOWN.materials)),
      };
    },
  };
}
