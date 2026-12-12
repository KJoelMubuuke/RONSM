// Adapter: sends a new file straight to storage with the signed link the API gave (SRS 9.3, A-37), so files never
// pass through the API server. The store must allow this site to send it (CORS).

/** @param fetch the browser's fetch */
export function createFileSender({ fetch }) {
  return async (url, file, contentType) => {
    let response;
    try {
      response = await fetch(url, { method: 'PUT', body: file, headers: { 'Content-Type': contentType } });
    } catch {
      throw new Error('The file could not be uploaded: storage cannot be reached. Please try again.');
    }
    if (!response.ok) throw new Error(`The file could not be uploaded (${response.status}). Please try again.`);
  };
}
