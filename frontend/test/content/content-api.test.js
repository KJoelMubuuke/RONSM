import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createContentApi } from '../../src/content/infrastructure/content-api.js';
import { recordingHttp } from '../fakes.js';

// Each port method and the request it makes: the endpoints in rest-api/README.md.
const requests = [
  ['search', [{ type: 'LESSON', subjectId: 's/1', keyword: 'light waves' }],
    ['get', '/api/content?type=LESSON&subjectId=s%2F1&keyword=light+waves']],
  ['search', [{ type: 'LESSON', educationLevelId: '', topicId: null, year: undefined }], ['get', '/api/content?type=LESSON']],
  ['search', [{ type: 'PREMIUM_GUIDE', questionPaperId: ['p-1', 'p-2'] }], ['get', '/api/content?type=PREMIUM_GUIDE&questionPaperId=p-1&questionPaperId=p-2']],
  ['page', [{ type: 'LESSON', accessLevel: 'FREE', page: 2 }], ['get', '/api/content/page?type=LESSON&accessLevel=FREE&page=2']],
  ['paperYears', [], ['get', '/api/content/question-papers/years']],
  ['describe', ['lessons', 'l/1'], ['get', '/api/content/lessons/l%2F1']],
  ['guidesFor', ['p/1'], ['get', '/api/content/question-papers/p%2F1/guides']],
  ['open', ['materials', 'm/1'], ['post', '/api/content/materials/m%2F1/open']],
  ['download', ['question-papers', 'p/1'], ['post', '/api/content/question-papers/p%2F1/download']],
  ['preview', ['g/1'], ['get', '/api/content/premium-guides/g%2F1/preview']],
  ['prepareUpload', [{ kind: 'DOCUMENT', contentType: 'application/pdf' }], ['post', '/api/content/uploads', { kind: 'DOCUMENT', contentType: 'application/pdf' }]],
  ['create', ['materials', { title: 'Sheet' }], ['post', '/api/content/materials', { title: 'Sheet' }]],
  ['setPrice', ['materials', 'm/1', { amount: 3000, currency: 'UGX' }], ['put', '/api/content/materials/m%2F1/price', { amount: 3000, currency: 'UGX' }]],
  ['submit', ['materials', 'm/1'], ['post', '/api/content/materials/m%2F1/submit']],
  ['updateDetails', ['lessons', 'l/1', { title: 'Refraction' }], ['put', '/api/content/lessons/l%2F1/details', { title: 'Refraction' }]],
  ['reviewQueue', [], ['get', '/api/content/review-queue']],
  ['managed', [{ status: 'APPROVED', type: '' }], ['get', '/api/content/manage?status=APPROVED']],
  ['managedOne', ['premium-guides', 'g/1'], ['get', '/api/content/manage/premium-guides/g%2F1']],
  ['mine', [], ['get', '/api/content/mine']],
  ['approve', ['lessons', 'l/1'], ['post', '/api/content/lessons/l%2F1/approve']],
  ['confirmRights', ['lessons', 'l/1'], ['post', '/api/content/lessons/l%2F1/confirm-rights']],
  ['publish', ['lessons', 'l/1'], ['post', '/api/content/lessons/l%2F1/publish']],
  ['requestChanges', ['lessons', 'l/1'], ['post', '/api/content/lessons/l%2F1/request-changes']],
  ['archive', ['lessons', 'l/1'], ['post', '/api/content/lessons/l%2F1/archive']],
  ['setFeatured', ['lessons', 'l/1', true], ['put', '/api/content/lessons/l%2F1/featured', { featured: true }]],
  ['levels', [], ['get', '/api/curriculum/levels']],
  ['subjects', [], ['get', '/api/curriculum/subjects']],
  ['topicsOf', ['s/1'], ['get', '/api/curriculum/subjects/s%2F1/topics']],
  ['profile', [], ['get', '/api/me']],
  ['saved', [], ['get', '/api/learning/saved']],
  ['save', ['materials', 'mat 1'], ['put', '/api/learning/saved/materials/mat%201']],
  ['unsave', ['question-papers', 'pap-1'], ['delete', '/api/learning/saved/question-papers/pap-1']],
  ['transcript', ['les 1'], ['get', '/api/content/lessons/les%201/transcript']],
];

for (const [method, args, request] of requests) {
  test(`${method}(${JSON.stringify(args).slice(1, -1)}) calls ${request[0].toUpperCase()} ${request[1]}`, async () => {
    const { http, calls } = recordingHttp();

    const answer = await createContentApi(http)[method](...args);

    assert.deepEqual(calls, [request]);
    assert.equal(answer, 'answer');
  });
}

test('the adapter offers exactly the methods the use cases need', () => {
  const { http } = recordingHttp();

  assert.deepEqual(Object.keys(createContentApi(http)).sort(), [...new Set(requests.map(([method]) => method))].sort());
});
