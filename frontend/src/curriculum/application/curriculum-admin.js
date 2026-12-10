// Use cases: administrators keep the curriculum's subjects and topics (SRS 5.2, 5.3, FR-027).
// Port `api`: curriculum/infrastructure/curriculum-api.js. The API decides who may change what.

export function createCurriculumAdmin({ api }) {
  return {
    /** SRS 5.2: sorted by name by the API. */
    subjects: () => api.subjects(),

    /** SRS 5.3: every topic with the name of its subject, subject by subject. */
    async topics() {
      const subjects = await api.subjects();
      const lists = await Promise.all(subjects.map(subject => api.topicsOf(subject.id)));
      return subjects.flatMap((subject, i) => lists[i].map(topic => ({ ...topic, subjectName: subject.name })));
    },

    /** FR-027 */
    addSubject: name => api.createSubject(name.trim()),
    renameSubject: (id, name) => api.renameSubject(id, name.trim()),
    addTopic: (subjectId, name) => api.createTopic(subjectId, name.trim()),
    renameTopic: (id, name) => api.renameTopic(id, name.trim()),
  };
}
