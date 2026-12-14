// What the learning, content and curriculum endpoints answer, as the learning tests use it.

export const levels = [{ id: 'l-4', code: 'S4', name: 'Senior Four' }];
export const subjects = [{ id: 's-1', name: 'Mathematics' }, { id: 's-2', name: 'Chemistry' }];
export const topics = { 's-1': [{ id: 't-1', subjectId: 's-1', name: 'Quadratic Equations' }], 's-2': [] };

/** The curriculum answers every learning use case reads names from. */
export const curriculum = { levels, subjects, topicsOf: subjectId => topics[subjectId] ?? [] };

export const lesson = (changes = {}) => ({
  type: 'LESSON', id: 'les-1', title: 'Solving quadratic equations', description: 'Roots from graphs',
  status: 'PUBLISHED', educationLevelId: 'l-4', subjectId: 's-1', topicId: 't-1', accessLevel: 'FREE', price: null,
  durationSeconds: 2520, downloadable: false, ...changes,
});

export const paper = (changes = {}) => ({
  type: 'QUESTION_PAPER', id: 'pap-1', title: 'UCE Mathematics Paper 1 (2023)', status: 'PUBLISHED', examinationType: 'PAST_PAPER',
  educationLevelId: 'l-4', subjectId: 's-1', topicId: null, accessLevel: 'FREE', price: null, year: 2023,
  downloadable: true, ...changes,
});

export const material = (changes = {}) => ({
  type: 'ACADEMIC_MATERIAL', id: 'mat-1', title: 'Quadratic formula sheet', status: 'PUBLISHED',
  educationLevelId: 'l-4', subjectId: 's-1', topicId: 't-1', accessLevel: 'FREE', price: null,
  materialType: 'FORMULA_SHEET', downloadable: true, ...changes,
});

export const guide = (changes = {}) => ({
  type: 'PREMIUM_GUIDE', id: 'gui-1', title: 'Worked answers', status: 'PUBLISHED', educationLevelId: 'l-4',
  subjectId: 's-1', topicId: null, accessLevel: 'PREMIUM', price: { amount: 15000, currency: 'UGX' },
  questionPaperId: 'pap-1', downloadable: true, ...changes,
});

/** A line of GET /api/learning/history. */
export const line = (resource, changes = {}) => ({
  resource, lastAccessedAt: '2026-12-14T08:00:00Z', resumeAtSeconds: null, completed: false, ...changes,
});
