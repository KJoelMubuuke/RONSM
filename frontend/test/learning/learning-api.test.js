import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createLearningApi } from '../../src/learning/infrastructure/learning-api.js';
import { recordingHttp } from '../fakes.js';

// Each port method and the request it makes: the learning endpoints in rest-api/README.md (SRS 6.7, 8.1), and the
// content, curriculum and profile endpoints the learning screens read resources, names and the student's class from.
const requests = [
  ['saved', [], ['get', '/api/learning/saved']],
  ['save', ['lessons', 'l/1'], ['put', '/api/learning/saved/lessons/l%2F1']],
  ['unsave', ['materials', 'm/1'], ['delete', '/api/learning/saved/materials/m%2F1']],
  ['purchased', [], ['get', '/api/learning/purchased']],
  ['history', [], ['get', '/api/learning/history']],
  ['progress', ['l/1'], ['get', '/api/learning/lessons/l%2F1/progress']],
  ['savePosition', ['l/1', 860], ['put', '/api/learning/lessons/l%2F1/position', { positionSeconds: 860 }]],
  ['complete', ['l/1'], ['post', '/api/learning/lessons/l%2F1/complete']],
  ['dashboard', [], ['get', '/api/learning/dashboard']],
  ['recommended', [{ type: 'ACADEMIC_MATERIAL', limit: 3 }], ['get', '/api/learning/recommended?type=ACADEMIC_MATERIAL&limit=3']],
  ['recommended', [{}], ['get', '/api/learning/recommended']],
  ['describe', ['premium-guides', 'g/1'], ['get', '/api/content/premium-guides/g%2F1']],
  ['open', ['lessons', 'l/1'], ['post', '/api/content/lessons/l%2F1/open']],
  ['download', ['question-papers', 'p/1'], ['post', '/api/content/question-papers/p%2F1/download']],
  ['recent', [20], ['get', '/api/content/recent?limit=20']],
  ['page', [{ type: 'LESSON', size: 3 }], ['get', '/api/content/page?type=LESSON&size=3']],
  ['search', [{ type: 'QUESTION_PAPER', subjectId: 's-1', keyword: '' }], ['get', '/api/content?type=QUESTION_PAPER&subjectId=s-1']],
  ['levels', [], ['get', '/api/curriculum/levels']],
  ['subjects', [], ['get', '/api/curriculum/subjects']],
  ['topicsOf', ['s/1'], ['get', '/api/curriculum/subjects/s%2F1/topics']],
  ['profile', [], ['get', '/api/me']],
];

for (const [method, args, request] of requests) {
  test(`${method}(${JSON.stringify(args).slice(1, -1)}) calls ${request[0].toUpperCase()} ${request[1]}`, async () => {
    const { http, calls } = recordingHttp();

    const answer = await createLearningApi(http)[method](...args);

    assert.deepEqual(calls, [request]);
    assert.equal(answer, 'answer');
  });
}

test('the adapter offers exactly the methods the use cases need', () => {
  const { http } = recordingHttp();
  assert.deepEqual(Object.keys(createLearningApi(http)).sort(), [...new Set(requests.map(([method]) => method))].sort());
});
