// Use case: saving a resource for later from its details page (FR-016, FR-026); the saved list is shown in My
// Library and Favourite Lessons (FR-063).
import { KINDS } from './kinds.js';

export function createSaving({ api }) {
  return {
    isSaved: async (kind, id) => (await api.saved()).some(resource => KINDS[resource.type] === kind && resource.id === id),
    /** Saves or unsaves the resource, as it is now saved or not; gives whether it is saved afterwards. */
    async toggle(kind, id, saved) {
      if (saved) await api.unsave(kind, id);
      else await api.save(kind, id);
      return !saved;
    },
  };
}
