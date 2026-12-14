// Use case: the user's notifications (SRS 6.9): the inbox, marking one read, and the opt-in for alerts about new
// content, which are promotional and so off until the user turns them on.
import { day } from '../../shared/format.js';

const CATEGORIES = { NEW_CONTENT: 'New content', ANNOUNCEMENT: 'Announcement', PURCHASE_CONFIRMATION: 'Purchase', ACCOUNT_SECURITY: 'Account security' };

export function createNotifications({ api }) {
  return {
    inbox: async () => (await api.inbox()).map(notice => ({
      ...notice, categoryName: CATEGORIES[notice.category] ?? notice.category, day: day(notice.createdAt),
    })),
    markRead: id => api.markRead(id),
    newContentAlerts: async () => (await api.preferences()).newContentAlerts,
    setNewContentAlerts: enabled => api.setNewContentAlerts(enabled),
  };
}
