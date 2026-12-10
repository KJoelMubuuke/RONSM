import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createCurriculumApi } from '../../src/curriculum/infrastructure/curriculum-api.js';
import { recordingHttp } from '../fakes.js';

// Each port method and the request it makes: the endpoints in rest-api/README.md.
const requests = [
  ['subjects', [], ['get', '/api/curriculum/subjects']],
  ['createSubject', ['Art'], ['post', '/api/curriculum/subjects', { name: 'Art' }]],
  ['renameSubject', ['s/1', 'Fine Art'], ['put', '/api/curriculum/subjects/s%2F1', { name: 'Fine Art' }]],
  ['topicsOf', ['s/1'], ['get', '/api/curriculum/subjects/s%2F1/topics']],
  ['createTopic', ['s/1', 'Waves'], ['post', '/api/curriculum/subjects/s%2F1/topics', { name: 'Waves' }]],
  ['renameTopic', ['t/1', 'Light'], ['put', '/api/curriculum/topics/t%2F1', { name: 'Light' }]],
];

for (const [method, args, request] of requests) {
  test(`${method} calls ${request[0].toUpperCase()} ${request[1]}`, async () => {
    const { http, calls } = recordingHttp();

    const answer = await createCurriculumApi(http)[method](...args);

    assert.deepEqual(calls, [request]);
    assert.equal(answer, 'answer');
  });
}

test('the adapter offers exactly the methods the use cases need', () => {
  const { http } = recordingHttp();

  assert.deepEqual(Object.keys(createCurriculumApi(http)).sort(), requests.map(([method]) => method).sort());
});
