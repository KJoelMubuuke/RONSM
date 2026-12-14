// Adapter: the notification endpoints of the REST API (rest-api/README.md, SRS 6.9).

/** @param http shared/http.js */
export function createNotificationsApi(http) {
  return {
    /** newest first */
    inbox: () => http.get('/api/notifications'),
    markRead: id => http.post(`/api/notifications/${encodeURIComponent(id)}/read`),
    preferences: () => http.get('/api/notifications/preferences'),
    setNewContentAlerts: newContentAlerts => http.put('/api/notifications/preferences', { newContentAlerts }),
  };
}
