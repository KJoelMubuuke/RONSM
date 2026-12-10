// Serves the screens in src/ and passes every /api request on to the REST API, so both share one origin
// (the API needs no CORS settings). Development and demo use; uses only Node's own modules.
//
//   npm start                                  -> http://localhost:3000
//   PORT=4000 RONSM_API_URL=http://host:8080 npm start
import http from 'node:http';
import { createReadStream } from 'node:fs';
import { stat } from 'node:fs/promises';
import { extname, join, resolve, sep } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const HOME = '/accounts/pages/student-login/StudentLogin.html';
const TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json',
  '.png': 'image/png',
  '.svg': 'image/svg+xml',
  '.ico': 'image/x-icon',
};

export function createServer({ root, apiUrl }) {
  const site = resolve(root);
  const api = new URL(apiUrl);

  return http.createServer((request, response) => {
    if (request.url === '/api' || request.url.startsWith('/api/') || request.url.startsWith('/api?')) {
      passToApi(request, response, api);
    } else {
      serveFile(request, response, site);
    }
  });
}

function passToApi(request, response, api) {
  const outgoing = http.request({
    protocol: api.protocol,
    hostname: api.hostname,
    port: api.port,
    method: request.method,
    path: request.url,
    headers: { ...request.headers, host: api.host },
  }, answer => {
    response.writeHead(answer.statusCode, answer.headers);
    answer.pipe(response);
  });
  outgoing.on('error', () => {
    if (response.headersSent) return response.destroy();
    response.writeHead(502, { 'Content-Type': 'application/problem+json' });
    response.end(JSON.stringify({
      title: 'Bad Gateway',
      status: 502,
      detail: `The REST API at ${api.origin} is not answering. Start it, then try again.`,
    }));
  });
  request.pipe(outgoing);
}

async function serveFile(request, response, site) {
  let path;
  try {
    path = decodeURIComponent(new URL(request.url, 'http://site').pathname);
  } catch {
    return answer(response, 400, 'Bad request');
  }
  if (path === '/') {
    response.writeHead(302, { Location: HOME });
    return response.end();
  }

  const file = resolve(join(site, path));
  if (!file.startsWith(site + sep)) return answer(response, 404, 'Not found');
  try {
    if (!(await stat(file)).isFile()) return answer(response, 404, 'Not found');
  } catch {
    return answer(response, 404, 'Not found');
  }
  response.writeHead(200, { 'Content-Type': TYPES[extname(file)] ?? 'application/octet-stream', 'Cache-Control': 'no-cache' });
  createReadStream(file).pipe(response);
}

function answer(response, status, text) {
  response.writeHead(status, { 'Content-Type': 'text/plain; charset=utf-8' });
  response.end(text);
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  const port = Number(process.env.PORT ?? 3000);
  const apiUrl = process.env.RONSM_API_URL ?? 'http://localhost:8080';
  createServer({ root: fileURLToPath(new URL('./src', import.meta.url)), apiUrl })
    .listen(port, () => console.log(`RONSM screens on http://localhost:${port} (REST API: ${apiUrl})`));
}
