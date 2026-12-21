// Adapter: the learning endpoints of the REST API (rest-api/README.md, SRS 6.7, 8.1), and the content, curriculum
// and profile endpoints the learning screens read resources, names and the student's class from, behind the port
// the use cases call.

/** The path with the filters as its query; a filter left empty is not sent. */
function withQuery(path, filters) {
  const query = new URLSearchParams();
  for (const [name, value] of Object.entries(filters)) {
    if (value !== undefined && value !== null && value !== '') query.append(name, value);
  }
  const text = query.toString();
  return text ? `${path}?${text}` : path;
}

/** @param http shared/http.js */
export function createLearningApi(http) {
  const encode = encodeURIComponent;
  const lesson = id => `/api/learning/lessons/${encode(id)}`;
  return {
    /** FR-063: saved resources, the most recently saved first */
    saved: () => http.get('/api/learning/saved'),
    /** FR-016, FR-026, FR-063. @param kind lessons, materials, question-papers or premium-guides */
    save: (kind, id) => http.put(`/api/learning/saved/${kind}/${encode(id)}`),
    unsave: (kind, id) => http.delete(`/api/learning/saved/${kind}/${encode(id)}`),
    /** FR-046, FR-047: what the student bought */
    purchased: () => http.get('/api/learning/purchased'),
    /** FR-059, FR-060: everything opened, the latest first, with where each lesson resumes */
    history: () => http.get('/api/learning/history'),
    /** FR-014, FR-061 */
    progress: id => http.get(`${lesson(id)}/progress`),
    savePosition: (id, positionSeconds) => http.put(`${lesson(id)}/position`, { positionSeconds }),
    complete: id => http.post(`${lesson(id)}/complete`),
    /** FR-062: recent, saved and purchased, in one request */
    dashboard: () => http.get('/api/learning/dashboard'),
    /** FR-058, SRS 8.1: for the student's class and subjects, of one kind if given */
    recommended: ({ type, limit }) => http.get(withQuery('/api/learning/recommended', { type, limit })),
    describe: (kind, id) => http.get(`/api/content/${kind}/${encode(id)}`),
    /** FR-013, FR-024, FR-034: also records the opening in the history (FR-059) */
    open: (kind, id) => http.post(`/api/content/${kind}/${encode(id)}/open`),
    /** FR-025, FR-035, SRS 13 */
    download: (kind, id) => http.post(`/api/content/${kind}/${encode(id)}/download`),
    /** FR-057 */
    recent: limit => http.get(withQuery('/api/content/recent', { limit })),
    search: filters => http.get(withQuery('/api/content', filters)),
    /** NFR-002, A-48: one page of the same search: { items, total, page, size } */
    page: filters => http.get(withQuery('/api/content/page', filters)),
    levels: () => http.get('/api/curriculum/levels'),
    subjects: () => http.get('/api/curriculum/subjects'),
    topicsOf: subjectId => http.get(`/api/curriculum/subjects/${encode(subjectId)}/topics`),
    profile: () => http.get('/api/me'),
  };
}
