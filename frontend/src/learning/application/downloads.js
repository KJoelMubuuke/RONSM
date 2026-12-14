// Use case: the copies kept on this device for offline use (SRS 7.6, 13): keep one (FR-025, FR-035), list them with
// their sizes and the space they use, retry a failed one, open and delete one (SRS 13.3). Premium copies are checked
// against the student's purchases whenever that can be done (SRS 13.3, A-39). Lessons stay online only (SRS 7.6).
import { day, size } from '../../shared/format.js';
import { createDescriber, KINDS } from './resources.js';

const ENDING = /\.([a-z0-9]+)$/i;
const newestFirst = (one, other) => (other.savedAt ?? '').localeCompare(one.savedAt ?? '');

/** What a screen shows of a copy: everything but the file itself. */
function shown({ file, ...copy }) {
  return { ...copy, size: size(copy.sizeBytes), saved: day(copy.savedAt) };
}

/** An error the API answered (it has a status) is a refusal; any other is a broken connection. */
const refused = error => Boolean(error?.status);

/**
 * @param store learning/infrastructure/offline-store.js, or a fake in tests
 * @param fetchFile reads a signed link as a Blob
 */
export function createDownloads({ api, store, fetchFile, now = () => new Date() }) {
  const describe = createDescriber({ api });

  /** The resource as the API describes it now, or null when it is gone, hidden or cannot be reached. */
  async function current(kind, id) {
    try {
      return await describe(await api.describe(kind, id));
    } catch (error) {
      if (!refused(error) || [403, 404].includes(error.status)) return null;
      throw error;
    }
  }

  /** SRS 13.3, A-39: premium copies the student no longer owns; none can be named while offline. */
  async function withdrawnFrom(copies) {
    const premium = copies.filter(copy => copy.access === 'PREMIUM');
    if (premium.length === 0) return [];
    try {
      const owned = new Set((await api.purchased()).map(resource => `${KINDS[resource.type]}/${resource.id}`));
      return premium.filter(copy => !owned.has(`${copy.kind}/${copy.id}`));
    } catch (error) {
      if (refused(error)) throw error;
      return [];
    }
  }

  return {
    /** Keeps a copy of a downloadable resource; one whose file cannot be fetched is kept as failed, to retry. */
    async keep(kind, id) {
      const resource = await describe(await api.describe(kind, id));
      if (!resource.downloadable) throw new Error(`This ${resource.noun.toLowerCase()} needs an internet connection: it cannot be kept offline.`);
      const copy = {
        kind, id, title: resource.title, noun: resource.noun, place: resource.place, access: resource.access,
        savedAt: now().toISOString(),
      };
      try {
        const delivery = await api.download(kind, id);
        const file = await fetchFile(delivery.url);
        const ending = (delivery.storageKey ?? '').match(ENDING)?.[1];
        Object.assign(copy, { status: 'ready', file, sizeBytes: file.size, fileType: ending ? ending.toUpperCase() : '' });
      } catch (error) {
        if (refused(error)) throw error;
        Object.assign(copy, { status: 'failed', file: null, sizeBytes: null, fileType: '' });
      }
      await store.put(copy);
      return shown(copy);
    },

    async list() {
      const copies = await store.all();
      const withdrawn = await withdrawnFrom(copies);
      await Promise.all(withdrawn.map(copy => store.remove(copy.kind, copy.id)));
      const kept = copies.filter(copy => !withdrawn.includes(copy)).sort(newestFirst);
      const ready = kept.filter(copy => copy.status === 'ready');
      return {
        copies: kept.map(shown),
        used: size(ready.reduce((total, copy) => total + (copy.sizeBytes ?? 0), 0)),
        ready: ready.length,
        withdrawn: withdrawn.map(copy => copy.title),
      };
    },

    /** The copy kept on this device (or null) and the resource as the API describes it (or null offline). */
    async details(kind, id) {
      const [copy, resource] = await Promise.all([store.get(kind, id), current(kind, id)]);
      return { copy: copy ? shown(copy) : null, resource };
    },

    /** The kept file, to open without a connection, or null. */
    file: async (kind, id) => (await store.get(kind, id))?.file ?? null,

    forget: (kind, id) => store.remove(kind, id),
  };
}
