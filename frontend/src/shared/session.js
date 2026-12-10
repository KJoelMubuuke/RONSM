// Adapter: keeps the signed-in session in the browser, so every page opened afterwards is signed in too.

const KEY = 'ronsm.session';

/**
 * @param storage window.localStorage (an in-memory fake in tests)
 * @param now     the clock; a session is forgotten once its expiresAt from the API has passed
 */
export function createSessionStore(storage, now = () => new Date()) {
  function current() {
    let session;
    try {
      session = JSON.parse(storage.getItem(KEY));
    } catch {
      session = null;
    }
    if (!session?.token) return null;
    if (new Date(session.expiresAt) <= now()) {
      storage.removeItem(KEY);
      return null;
    }
    return session;
  }

  return {
    save: session => storage.setItem(KEY, JSON.stringify(session)),
    current,
    token: () => current()?.token ?? null,
    clear: () => storage.removeItem(KEY),
  };
}
