// Composition root of the content screens: it builds the use cases on the browser's HTTP client and binds whichever
// content views the screen has. accounts/ui/accounts.js, loaded by the same screens, keeps visitors out and fills
// the top bar. The binders are tested in test/content/lesson-screens.test.js, document-screens.test.js and
// file-actions.test.js, authoring-screens.test.js and review-screens.test.js; this
// file only joins them to the browser.
import { http, navigate, session } from '../../shared/ui/browser.js';
import { showMessage } from '../../shared/ui/forms.js';
import { createContentApi } from '../infrastructure/content-api.js';
import { createFileSaver } from '../infrastructure/file-saver.js';
import { createFileSender } from '../infrastructure/file-sender.js';
import { createVideoDuration } from '../infrastructure/video-duration.js';
import { createCatalogue } from '../application/catalogue.js';
import { createReading } from '../application/reading.js';
import { createAuthoring } from '../application/authoring.js';
import { createReview } from '../application/review.js';
import { bindLessonsCatalogue, bindLessonDetails, bindSubjectLessons, bindTopicLessons } from './lesson-screens.js';
import {
  bindMaterialsCatalogue, bindPapersLibrary, bindGuidesCatalogue,
  bindMaterialsBySubject, bindPapersBySubject, bindGuidesBySubject,
  bindMaterialDetails, bindPaperDetails, bindGuideDetails,
} from './document-screens.js';
import { bindFileActions } from './file-actions.js';
import { bindSaveButton } from './save-button.js';
import { bindReportLink } from './report-link.js';
import { createSaving } from '../application/saving.js';
import { createTranscripts } from '../application/transcripts.js';
import { bindDownloadableMaterials, bindLessonTranscript } from './offline-screens.js';
import { bindAddGuide, bindAddLesson, bindAddMaterial, bindAddPaper, bindEditForm } from './authoring-screens.js';
import {
  bindApprovalDetails, bindArchivedContent, bindManagement, bindPublishedContent, bindRequestChanges, bindReviewQueue,
} from './review-screens.js';

const api = createContentApi(http);
const catalogue = createCatalogue({ api });
const reading = createReading({ api });
const review = createReview({ api, catalogue });
const save = createFileSaver({ fetch: window.fetch.bind(window), document, URL: window.URL });
const authoring = createAuthoring({
  api, sendFile: createFileSender({ fetch: window.fetch.bind(window) }), videoDuration: createVideoDuration({ document, URL: window.URL }),
});
const saving = createSaving({ api });
// FR-017: the transcript is read straight from storage through its signed link (A-37).
const fetchText = async url => {
  const response = await window.fetch(url);
  if (!response.ok) throw new Error('The transcript could not be read. Try again.');
  return response.text();
};
const transcripts = createTranscripts({ api, catalogue, fetchText });
const find = selector => document.querySelector(selector);
const query = Object.fromEntries(new URLSearchParams(window.location.search));

/** Catalogues: the filter form and the list it fills. */
const catalogues = [
  ['lesson-filters', 'lessons', bindLessonsCatalogue],
  ['material-filters', 'materials', bindMaterialsCatalogue],
  ['paper-filters', 'papers', bindPapersLibrary],
  ['guide-filters', 'guides', bindGuidesCatalogue],
];
/** Pages about one subject or topic: the link gives the subject (and topic), and optionally the class. */
const places = [
  ['subject', bindSubjectLessons], ['topic', bindTopicLessons],
  ['materials-subject', bindMaterialsBySubject], ['papers-subject', bindPapersBySubject], ['guides-subject', bindGuidesBySubject],
];
/** Forms that add content: the form, and its binder. */
const additions = [['add-lesson', bindAddLesson], ['add-material', bindAddMaterial], ['add-paper', bindAddPaper], ['add-guide', bindAddGuide]];
/** Details pages: the link gives the id; their buttons open, download or preview the file of this kind. */
const details = [
  ['lesson', bindLessonDetails, 'lessons'], ['material', bindMaterialDetails, 'materials'],
  ['paper', bindPaperDetails, 'question-papers'], ['guide', bindGuideDetails, 'premium-guides'],
];

/**
 * The review screens (administrators): the queue, one item's review, sending a submission back, the published and
 * archived lists, and the management list of each kind (where a content creator sees their own work).
 */
async function startReview() {
  const waiting = find('[data-list=review]');
  if (waiting) await bindReviewQueue({ waiting, approved: find('[data-list=approved]') }, { review, document });
  const approval = find('[data-view=approval]');
  if (approval) {
    await bindApprovalDetails(approval, { review, kind: query.kind, id: query.id, document });
    bindFileActions(approval, { reading, kind: query.kind, id: query.id, document, navigate, save });
  }
  const changes = find('[data-view=changes]');
  if (changes) await bindRequestChanges(changes, { review, kind: query.kind, id: query.id, document });
  const published = find('[data-view=published]');
  if (published) await bindPublishedContent(published, { review, document, confirm: text => window.confirm(text) });
  const archived = find('[data-view=archived]');
  if (archived) await bindArchivedContent(archived, { review, document });
  const edit = find('[data-view=edit]');
  if (edit) await bindEditForm(edit, { review, authoring, catalogue, kind: query.kind, id: query.id, document });
  const manage = find('[data-view=manage]');
  if (manage) await bindManagement(manage, { review, type: manage.dataset.type, own: session.current()?.role === 'CONTENT_CREATOR', document });
}

async function start() {
  await startReview();
  for (const [name, bind] of additions) {
    const form = find(`form[data-form=${name}]`);
    if (form) await bind(form, { authoring, catalogue, document });
  }
  for (const [form, list, bind] of catalogues) {
    const filters = find(`form[data-form=${form}]`);
    if (filters) await bind({ filters, list: find(`[data-list=${list}]`) }, { catalogue, document });
  }
  for (const [name, bind] of places) {
    const view = find(`[data-view=${name}]`);
    if (view) await bind(view, { catalogue, query, document });
  }
  for (const [name, bind, kind] of details) {
    const view = find(`[data-view=${name}]`);
    if (!view) continue;
    await bind(view, { catalogue, id: query.id, document });
    bindFileActions(view, { reading, kind, id: query.id, document, navigate, save });
    await bindSaveButton(view, { saving, kind, id: query.id });
    if (kind === 'premium-guides') bindReportLink(view, { id: query.id });
  }
  const transcript = find('[data-view=transcript]');
  if (transcript) await bindLessonTranscript(transcript, { transcripts, id: query.id, document });
  const downloadable = find('[data-view=downloadable]');
  if (downloadable) await bindDownloadableMaterials(downloadable, { catalogue, document });
}

start().catch(error => {
  if (error.status === 401) return; // accounts.js sends the visitor to sign in
  showMessage(find('main') ?? document.body, error.message, document);
});
