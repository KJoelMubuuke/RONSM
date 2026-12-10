// Test doubles shared by the tests. No test library is needed: node:test and node:assert come with Node.

/** A fetch that answers with the given responses in turn and records each call. An Error in the list is thrown. */
export function fakeFetch(...answers) {
  const calls = [];
  const fetch = async (url, init) => {
    calls.push({ url, init });
    const next = answers.shift();
    if (next instanceof Error) throw next;
    return next;
  };
  return { fetch, calls };
}

export function jsonAnswer(status, body, contentType = 'application/json') {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': contentType } });
}

/** The part of window.localStorage the session store uses. */
export function memoryStorage() {
  const items = new Map();
  return {
    getItem: key => (items.has(key) ? items.get(key) : null),
    setItem: (key, value) => items.set(key, String(value)),
    removeItem: key => items.delete(key),
  };
}

/** An API port that records calls; each method answers with what `answers` gives for it. */
export function fakeApi(answers = {}) {
  const calls = [];
  const api = new Proxy({}, {
    get: (_, method) => async (...args) => {
      calls.push([method, ...args]);
      const answer = answers[method];
      if (answer instanceof Error) throw answer;
      return typeof answer === 'function' ? answer(...args) : answer;
    },
  });
  return { api, calls };
}

/** A session store held in memory, with the same methods as the real one. */
export function fakeSession(current = null) {
  let session = current;
  return {
    save: s => { session = s; },
    current: () => session,
    token: () => session?.token ?? null,
    clear: () => { session = null; },
  };
}

/** An error shaped like the ones the HTTP client throws. */
export function apiError(status, detail = 'refused') {
  return Object.assign(new Error(detail), { name: 'ApiError', status, title: 'Refused', detail });
}

/** The shared HTTP client (shared/http.js), recording each request; every request answers 'answer'. */
export function recordingHttp() {
  const calls = [];
  const http = {};
  for (const method of ['get', 'post', 'put', 'delete']) {
    http[method] = async (path, body) => { calls.push(body === undefined ? [method, path] : [method, path, body]); return 'answer'; };
  }
  return { http, calls };
}
