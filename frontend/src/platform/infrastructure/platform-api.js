// Adapter: the administrator's platform endpoints of the REST API (rest-api/README.md, SRS 4.3, 14.1).

/** @param http shared/http.js */
export function createPlatformApi(http) {
  return {
    /** newest first */
    auditLog: () => http.get('/api/admin/audit-log'),
    /** days as '2026-12-14', both included */
    salesReport: (from, to) => http.get(`/api/admin/sales-report?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`),
    users: () => http.get('/api/admin/users'),
    reviewQueue: () => http.get('/api/content/review-queue'),
    /** A-42 */
    settings: () => http.get('/api/admin/settings'),
    changeSettings: change => http.put('/api/admin/settings', change),
    /** A-52: the lesson passes on sale, at today's prices */
    lessonPasses: () => http.get('/api/lesson-passes'),
    changeLessonPassPrice: (plan, price) => http.put(`/api/admin/lesson-passes/${encodeURIComponent(plan)}/price`, price),
  };
}
