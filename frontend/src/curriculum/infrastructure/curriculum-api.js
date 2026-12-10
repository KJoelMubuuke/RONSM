// Adapter: the curriculum endpoints of the REST API (rest-api/README.md), behind the port the use cases call.

/** @param http shared/http.js */
export function createCurriculumApi(http) {
  const subject = id => `/api/curriculum/subjects/${encodeURIComponent(id)}`;
  return {
    subjects: () => http.get('/api/curriculum/subjects'),
    createSubject: name => http.post('/api/curriculum/subjects', { name }),
    renameSubject: (id, name) => http.put(subject(id), { name }),
    topicsOf: subjectId => http.get(`${subject(subjectId)}/topics`),
    createTopic: (subjectId, name) => http.post(`${subject(subjectId)}/topics`, { name }),
    renameTopic: (id, name) => http.put(`/api/curriculum/topics/${encodeURIComponent(id)}`, { name }),
  };
}
