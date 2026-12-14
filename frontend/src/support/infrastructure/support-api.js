// Adapter: the support endpoints of the REST API (rest-api/README.md, FR-052, FR-071, FR-072), and the user details
// the administrators' queues name senders with (FR-009).

/** @param http shared/http.js */
export function createSupportApi(http) {
  const encode = encodeURIComponent;
  return {
    /** @param request {category, message} */
    submit: request => http.post('/api/support/requests', request),
    mine: () => http.get('/api/support/requests/mine'),
    /** SRS 14.1: open requests, the oldest first (administrators) */
    open: () => http.get('/api/support/requests'),
    resolve: (id, note) => http.post(`/api/support/requests/${encode(id)}/resolve`, { note }),
    user: userId => http.get(`/api/admin/users/${encode(userId)}`),
  };
}
