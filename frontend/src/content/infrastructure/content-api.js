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
    levels: () => http.get('/api/curriculum/levels'),
    subjects: () => http.get('/api/curriculum/subjects'),
    topicsOf: subjectId => http.get(`/api/curriculum/subjects/${encode(subjectId)}/topics`),
    profile: () => http.get('/api/me'),
  };
}
