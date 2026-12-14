// Use cases' common part: how the learning screens describe a resource (FR-012, FR-028) and how far a lesson got
// (FR-014, FR-061). The API gives curriculum ids; the names a student reads come from the curriculum, read once.
import { minutes, money } from '../../shared/format.js';

/** The address part of each kind, as the API and the details pages use it. */
export const KINDS = { LESSON: 'lessons', ACADEMIC_MATERIAL: 'materials', QUESTION_PAPER: 'question-papers', PREMIUM_GUIDE: 'premium-guides' };
export const NOUNS = { LESSON: 'Lesson', ACADEMIC_MATERIAL: 'Material', QUESTION_PAPER: 'Question Paper', PREMIUM_GUIDE: 'Guide' };

/** @returns describe(resource): what a card or a list line shows of any resource */
export function createDescriber({ api }) {
  let levels;
  let subjects;
  const topics = new Map();
  const topicsOf = subjectId => {
    if (!topics.has(subjectId)) topics.set(subjectId, api.topicsOf(subjectId));
    return topics.get(subjectId);
  };

  return async function describe(resource) {
    levels ??= api.levels();
    subjects ??= api.subjects();
    const [allLevels, allSubjects, subjectTopics] = await Promise.all(
      [levels, subjects, resource.topicId ? topicsOf(resource.subjectId) : []]);
    const name = (list, id, field = 'name') => list.find(item => item.id === id)?.[field] ?? '';
    const subject = name(allSubjects, resource.subjectId);
    const level = name(allLevels, resource.educationLevelId, 'code');
    return {
      type: resource.type,
      kind: KINDS[resource.type],
      id: resource.id,
      noun: NOUNS[resource.type] ?? 'Resource',
      title: resource.title,
      description: resource.description ?? '',
      subject,
      level,
      topic: name(subjectTopics, resource.topicId),
      place: [subject, level].filter(Boolean).join(' • '),
      duration: minutes(resource.durationSeconds),
      durationSeconds: resource.durationSeconds ?? null,
      access: resource.accessLevel,
      price: resource.accessLevel === 'PREMIUM' && resource.price ? money(resource.price) : null,
      downloadable: Boolean(resource.downloadable),
      status: resource.status,
      questionPaperId: resource.questionPaperId ?? null,
    };
  };
}

/**
 * How far a lesson got, from its history line (none if it was never opened): not started, a share of its length,
 * or completed. A lesson opened with no position saved yet is started at 0%.
 */
export function progressOf(durationSeconds, line) {
  if (!line) return { percent: 0, label: 'Not started', completed: false, resumeAt: 0 };
  const resumeAt = line.resumeAtSeconds ?? 0;
  if (line.completed) return { percent: 100, label: 'Completed', completed: true, resumeAt };
  const percent = durationSeconds && resumeAt ? Math.min(100, Math.round((resumeAt / durationSeconds) * 100)) : 0;
  return { percent, label: percent ? `${percent}%` : 'Started', completed: false, resumeAt };
}
