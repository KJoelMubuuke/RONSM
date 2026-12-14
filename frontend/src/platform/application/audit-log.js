// Use case: the audit log (SRS 14.1, 16): who did what to which record, and when. Staff are named by their contact;
// an account erased since (SRS 16.3) keeps its id.
import { day } from '../../shared/format.js';

const inWords = action => action.charAt(0) + action.slice(1).toLowerCase().replaceAll('_', ' ');

export function createAuditLog({ api }) {
  return {
    async entries() {
      const [log, users] = await Promise.all([api.auditLog(), api.users()]);
      const contacts = new Map(users.map(user => [user.id, user.contact]));
      return log.map(entry => ({
        who: contacts.get(entry.actor) ?? entry.actor,
        action: inWords(entry.action),
        target: entry.target,
        when: `${day(entry.occurredAt)}, ${entry.occurredAt.slice(11, 16)}`,
      }));
    },
  };
}
