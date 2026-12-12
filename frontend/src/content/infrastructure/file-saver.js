// Adapter: saves a file from a signed link to the device under a chosen name (FR-025, FR-035), so the student stays
// on the page. The browser reads the file from the store, so the store must allow this site to (CORS, A-37).

/**
 * @param fetch     the browser's fetch
 * @param document  the browser's document
 * @param URL       the browser's URL, which makes a temporary link to the file in memory
 * @param later     runs the clean-up once the browser has taken the file
 */
export function createFileSaver({ fetch, document, URL, later = action => setTimeout(action, 30_000) }) {
  return async (url, fileName) => {
    const response = await fetch(url);
    if (!response.ok) throw new Error(`The file could not be fetched (${response.status})`);
    const link = URL.createObjectURL(await response.blob());
    const anchor = document.createElement('a');
    anchor.href = link;
    anchor.download = fileName;
    document.body.append(anchor);
    anchor.click();
    anchor.remove();
    later(() => URL.revokeObjectURL(link));
  };
}
