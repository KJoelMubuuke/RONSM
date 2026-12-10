// Composition root for the browser: the one HTTP client and session store every module's screens use.
import { createHttpClient } from '../http.js';
import { createSessionStore } from '../session.js';

export const session = createSessionStore(window.localStorage);
export const http = createHttpClient({ fetch: (...args) => window.fetch(...args), session });
export const navigate = path => window.location.assign(path);
