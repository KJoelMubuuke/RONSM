// Adapters: the copies kept on this device for offline use (SRS 7.6, 13), in the browser's IndexedDB, and the files
// behind the API's short-lived signed links. A copy is a plain record: kind, id, what the list shows, and the file.

const DATABASE = 'ronsm-offline';
const COPIES = 'copies';

const done = request => new Promise((resolve, reject) => {
  request.onsuccess = () => resolve(request.result);
  request.onerror = () => reject(request.error);
});

const keyOf = (kind, id) => `${kind}/${id}`;

/** @param indexedDB window.indexedDB */
export function createOfflineStore(indexedDB) {
  let opened;
  const database = () => {
    opened ??= new Promise((resolve, reject) => {
      const request = indexedDB.open(DATABASE, 1);
      request.onupgradeneeded = () => request.result.createObjectStore(COPIES, { keyPath: 'key' });
      request.onsuccess = () => resolve(request.result);
      request.onerror = () => reject(request.error);
    });
    return opened;
  };
  const copies = async mode => (await database()).transaction(COPIES, mode).objectStore(COPIES);

  return {
    all: async () => done((await copies('readonly')).getAll()),
    get: async (kind, id) => (await done((await copies('readonly')).get(keyOf(kind, id)))) ?? null,
    put: async copy => { await done((await copies('readwrite')).put({ ...copy, key: keyOf(copy.kind, copy.id) })); },
    remove: async (kind, id) => { await done((await copies('readwrite')).delete(keyOf(kind, id))); },
  };
}

/** @param fetch window.fetch. @returns fetchFile(url): the file as a Blob; a refusal or broken connection is an error */
export function createFileFetcher(fetch) {
  return async url => {
    const response = await fetch(url);
    if (!response.ok) throw new Error(`The file could not be fetched (${response.status}). Try again.`);
    return response.blob();
  };
}
