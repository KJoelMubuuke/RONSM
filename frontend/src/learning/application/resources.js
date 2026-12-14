// Use cases' common part: how the learning screens describe a resource (FR-012, FR-028) and how far a lesson got
// (FR-014, FR-061). The API gives curriculum ids; the names a student reads come from the curriculum, read once.
import { minutes, money } from '../../shared/format.js';

/** The address part of each kind, as the API and the details pages use it. */
export const KINDS = { LESSON: 'lessons', ACADEMIC_MATERIAL: 'materials', QUESTION_PAPER: 'question-papers', PREMIUM_GUIDE: 'premium-guides' };
export const NOUNS = { LESSON: 'Lesson', ACADEMIC_MATERIAL: 'Material', QUESTION_PAPER: 'Question Paper', PREMIUM_GUIDE: 'Guide' };
const MATERIAL_TYPES = { NOTES: 'Notes', SUMMARY: 'Summary', FORMULA_SHEET: 'Formula sheet', DIAGRAM: 'Diagram', REVISION_AID: 'Revision aid' };
const EXAMINATION_TYPES = { PAST_PAPER: 'Past paper', PRACTICE_PAPER: 'Practice paper' };

/** The one line a list shows under a title: a lesson's length, a paper's type and year, a material's kind. */
function detailOf({ type, duration, examination, year, materialType }) {
  if (type === 'LESSON') return duration;
  if (type === 'QUESTION_PAPER') return [examination, year].filter(Boolean).join(' • ');
  if (type === 'ACADEMIC_MATERIAL') return materialType;
  return '';
}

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
    const described = {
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
      examination: EXAMINATION_TYPES[resource.examinationType] ?? '',
      year: resource.year ?? null,
      materialType: MATERIAL_TYPES[resource.materialType] ?? '',
      transcript: Boolean(resource.transcriptAvailable),
    };
    return { ...described, detail: detailOf(described) };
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

/** FR-039: the title of the paper a guide solves, or null if there is none or the student cannot see it. */
export async function paperOf(api, item) {
  if (item.type !== 'PREMIUM_GUIDE' || !item.questionPaperId) return null;
  try {
    return (await api.describe('question-papers', item.questionPaperId)).title;
  } catch (error) {
    if (error.status === 404 || error.status === 403) return null;
    throw error;
  }
}
