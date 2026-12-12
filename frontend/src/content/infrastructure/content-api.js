// Adapter: the content endpoints of the REST API (rest-api/README.md), and the curriculum and profile endpoints the
// content screens read names from, behind the port the use cases call.

/** @param http shared/http.js */
export function createContentApi(http) {
  const encode = encodeURIComponent;
  return {
    /** Published resources; a filter left empty is not sent. */
    search: filters => {
      const query = new URLSearchParams();
      for (const [name, value] of Object.entries(filters)) {
        if (value !== undefined && value !== null && value !== '') query.append(name, value);
      }
      const text = query.toString();
      return http.get(text ? `/api/content?${text}` : '/api/content');
    },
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
    levels: () => http.get('/api/curriculum/levels'),
    subjects: () => http.get('/api/curriculum/subjects'),
    topicsOf: subjectId => http.get(`/api/curriculum/subjects/${encode(subjectId)}/topics`),
    profile: () => http.get('/api/me'),
  };
}
