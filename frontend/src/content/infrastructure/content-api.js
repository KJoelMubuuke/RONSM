// Adapter: the content endpoints of the REST API (rest-api/README.md), and the curriculum and profile endpoints the
// content screens read names from, behind the port the use cases call.

/** The path with the filters as its query; a filter left empty is not sent, a list is sent once per value. */
function withQuery(path, filters) {
  const query = new URLSearchParams();
  for (const [name, value] of Object.entries(filters)) {
    for (const one of [value].flat()) if (one !== undefined && one !== null && one !== '') query.append(name, one);
  }
  const text = query.toString();
  return text ? `${path}?${text}` : path;
}

/** @param http shared/http.js */
export function createContentApi(http) {
  const encode = encodeURIComponent;
  return {
    /** Published resources; a filter left empty is not sent. */
    search: filters => http.get(withQuery('/api/content', filters)),
    /** NFR-002, A-48: one page of the same search: { items, total, page, size } */
    page: filters => http.get(withQuery('/api/content/page', filters)),
    /** FR-033: the years that have a published question paper, newest first */
    paperYears: () => http.get('/api/content/question-papers/years'),
    /** @param kind lessons, materials, question-papers or premium-guides */
    describe: (kind, id) => http.get(`/api/content/${kind}/${encode(id)}`),
    /** FR-039: the published guides that solve a question paper */
    guidesFor: paperId => http.get(`/api/content/question-papers/${encode(paperId)}/guides`),
    /** FR-013, FR-024, FR-034: a short-lived link to read or watch the file (SRS 9.3, A-37) */
    open: (kind, id) => http.post(`/api/content/${kind}/${encode(id)}/open`),
    /** FR-025, FR-035: a short-lived link to download the file, where downloading is allowed */
    download: (kind, id) => http.post(`/api/content/${kind}/${encode(id)}/download`),
    /** FR-043: a link to a guide's free sample */
    preview: guideId => http.get(`/api/content/premium-guides/${encode(guideId)}/preview`),
    /** SRS 9.3, A-37: a signed link to send a new file to storage, and the key it will have there */
    prepareUpload: request => http.post('/api/content/uploads', request),
    /** FR-018, FR-027, FR-037, FR-051: a new resource, as a draft */
    create: (kind, body) => http.post(`/api/content/${kind}`, body),
    /** FR-049 */
    setPrice: (kind, id, price) => http.put(`/api/content/${kind}/${encode(id)}/price`, price),
    /** SRS 14.2 */
    submit: (kind, id) => http.post(`/api/content/${kind}/${encode(id)}/submit`),
    /** FR-051, SRS 16.2: its creator edits a draft; an administrator corrects anything not archived */
    updateDetails: (kind, id, details) => http.put(`/api/content/${kind}/${encode(id)}/details`, details),
    /** SRS 14.1: what waits for review, oldest first */
    reviewQueue: () => http.get('/api/content/review-queue'),
    /** SRS 6.10: every resource in any status, by type and status; administrators only */
    managed: filters => http.get(withQuery('/api/content/manage', filters)),
    /** SRS 6.10, 16.1: one resource in any status, with its origin and whether its rights are confirmed */
    managedOne: (kind, id) => http.get(`/api/content/manage/${kind}/${encode(id)}`),
    /** SRS 4.2: a content creator's own work, in every status */
    mine: () => http.get('/api/content/mine'),
    /** FR-019 */
    approve: (kind, id) => http.post(`/api/content/${kind}/${encode(id)}/approve`),
    /** SRS 16.1, FR-038 */
    confirmRights: (kind, id) => http.post(`/api/content/${kind}/${encode(id)}/confirm-rights`),
    publish: (kind, id) => http.post(`/api/content/${kind}/${encode(id)}/publish`),
    /** FR-019: back to its creator as a draft */
    requestChanges: (kind, id) => http.post(`/api/content/${kind}/${encode(id)}/request-changes`),
    /** SRS 4.3, FR-047: out of the catalogue for good; those who bought it keep it (A-18) */
    archive: (kind, id) => http.post(`/api/content/${kind}/${encode(id)}/archive`),
    /** FR-057: highlighted on the home screen, or no longer */
    setFeatured: (kind, id, featured) => http.put(`/api/content/${kind}/${encode(id)}/featured`, { featured }),
    levels: () => http.get('/api/curriculum/levels'),
    subjects: () => http.get('/api/curriculum/subjects'),
    topicsOf: subjectId => http.get(`/api/curriculum/subjects/${encode(subjectId)}/topics`),
    profile: () => http.get('/api/me'),
    /** FR-016, FR-026: what the student saved for later (learning's endpoints), and saving or unsaving one */
    saved: () => http.get('/api/learning/saved'),
    /** FR-017: a signed link to a lesson's WebVTT transcript */
    transcript: id => http.get(`/api/content/lessons/${encode(id)}/transcript`),
    save: (kind, id) => http.put(`/api/learning/saved/${kind}/${encode(id)}`),
    unsave: (kind, id) => http.delete(`/api/learning/saved/${kind}/${encode(id)}`),
  };
}
