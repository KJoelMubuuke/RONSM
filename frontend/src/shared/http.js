// Adapter: the only place that talks HTTP to the REST API. Use cases get it through a module's API adapter.

/** A refusal or failure from the API. status 0 means the server could not be reached. */
export class ApiError extends Error {
  constructor(status, title, detail) {
    super(detail || title);
    this.name = 'ApiError';
    this.status = status;
    this.title = title;
    this.detail = detail;
  }
}

/**
 * @param fetch   the browser's fetch (a fake in tests)
 * @param session gives the token of the signed-in user, or null
 * @param baseUrl put in front of every path; empty when the screens and the API share an origin
 */
export function createHttpClient({ fetch, session, baseUrl = '' }) {
  async function send(method, path, body) {
    const headers = { Accept: 'application/json, application/problem+json' };
    const token = session.token();
    if (token) headers.Authorization = `Bearer ${token}`;
    const init = { method, headers };
    if (body !== undefined) {
      headers['Content-Type'] = 'application/json';
      init.body = JSON.stringify(body);
    }

    let response;
    try {
      response = await fetch(baseUrl + path, init);
    } catch {
      throw new ApiError(0, 'Cannot reach the server', 'Cannot reach the server. Check your connection and try again.');
    }

    const text = await response.text();
    const json = parse(text, response.headers.get('Content-Type'));
    if (response.ok) return json;
    throw new ApiError(response.status,
      json?.title ?? `Request failed (${response.status})`,
      json?.detail ?? `The server answered ${response.status}. Please try again.`);
  }

  return {
    get: path => send('GET', path),
    post: (path, body) => send('POST', path, body),
    put: (path, body) => send('PUT', path, body),
    delete: path => send('DELETE', path),
  };
}

function parse(text, contentType) {
  if (!text || !/json/.test(contentType ?? '')) return null;
  try {
    return JSON.parse(text);
  } catch {
    return null;
  }
}
