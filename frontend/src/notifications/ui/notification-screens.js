// Screen: Notifications (SRS 6.9). Tested in test/notifications/notification-screens.test.js.
import { element } from '../../shared/ui/elements.js';

/** The inbox, each unread notification marked read from here, and the opt-in for new-content alerts. */
export async function bindNotifications(view, { notifications, document }) {
  const list = view.querySelector('[data-list=notifications]');
  const optIn = view.querySelector('[name=newContentAlerts]');

  async function refresh() {
    const inbox = await notifications.inbox();
    if (inbox.length === 0) {
      list.replaceChildren(element(document, 'p', 'font-body text-body-md text-text-muted', 'No notifications yet.'));
      return;
    }
    list.replaceChildren(...inbox.map(notice => {
      const item = element(document, 'article', `p-gutter-md rounded-lg border ${notice.read ? 'border-outline-subtle bg-surface-card' : 'border-secondary-blue bg-surface-blue-tint'} flex items-start justify-between gap-gutter-md`);
      const words = element(document, 'div', 'min-w-0 flex flex-col gap-gutter-xs');
      words.append(
        element(document, 'span', 'font-label text-label-md text-secondary-blue', notice.read ? notice.categoryName : `${notice.categoryName} • Unread`),
        element(document, 'p', 'font-title text-title-sm text-on-surface', notice.title),
        element(document, 'p', 'font-body text-body-md text-on-surface', notice.body),
        element(document, 'span', 'font-body text-body-sm text-text-muted', notice.day));
      item.append(words);
      if (!notice.read) {
        const read = element(document, 'button', 'shrink-0 min-h-[44px] px-gutter-md rounded border border-secondary-blue text-secondary-blue hover:bg-surface-blue-tint font-label text-label-md', 'Mark as read');
        read.setAttribute('type', 'button');
        read.setAttribute('data-action', 'read');
        read.addEventListener('click', async () => {
          await notifications.markRead(notice.id);
          await refresh();
        });
        item.append(read);
      }
      return item;
    }));
  }

  if (optIn) {
    optIn.checked = await notifications.newContentAlerts();
    optIn.addEventListener('change', () => notifications.setNewContentAlerts(optIn.checked));
  }
  await refresh();
}
