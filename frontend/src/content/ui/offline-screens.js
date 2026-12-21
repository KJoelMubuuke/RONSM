// Screens: Lesson Transcript (FR-017) and Downloadable Materials (FR-025, SRS 13.1, 13.3).
// Tested in test/content/offline-screens.test.js.
import { accessBadge, address, element, notAvailable, say, showPages, write } from './content-elements.js';

const PLAYER = '/learning/pages/video-lesson-player/VideoLessonPlayer.html';
const MATERIAL_DETAILS = '/content/pages/material-details/MaterialDetails.html';
/** Learning's page where a copy is kept on this device (SRS 13, A-39). */
const DOWNLOAD_DETAILS = '/learning/pages/download-details/DownloadDetails.html';

/** FR-017: the transcript's lines with their times, the way back to the player, and the file itself. */
export async function bindLessonTranscript(view, { transcripts, id, document }) {
  if (!id) return say(view, document, notAvailable('lesson'));
  const found = await transcripts.load(id);
  const slot = name => view.querySelector(`[data-transcript=${name}]`);
  write(slot('title'), found.title);
  write(slot('place'), found.place);
  slot('back')?.setAttribute('href', address(PLAYER, { id }));
  const file = slot('download');
  if (file) {
    file.hidden = !found.url;
    if (found.url) file.setAttribute('href', found.url);
  }
  const list = view.querySelector('[data-list=cues]');
  if (!found.cues?.length) {
    list.replaceChildren(element(document, 'p', 'font-body text-body-md text-text-muted', 'This lesson has no transcript yet.'));
    return undefined;
  }
  list.replaceChildren(...found.cues.map(cue => {
    const line = element(document, 'div', 'flex gap-gutter-md p-gutter-sm rounded hover:bg-surface-blue-tint');
    line.append(element(document, 'span', 'shrink-0 w-16 font-mono text-label-md text-secondary-blue tabular-nums', cue.at),
      element(document, 'p', 'font-body text-body-md text-on-surface', cue.text));
    return line;
  }));
  return undefined;
}

function linkTo(document, className, text, href) {
  const made = element(document, 'a', className, text);
  made.setAttribute('href', href);
  return made;
}

/** FR-025, SRS 13.1, 13.3: one row per downloadable material: its page, place, size, access, and Keep Offline. */
export async function bindDownloadableMaterials(view, { catalogue, document }) {
  const cell = (...content) => {
    const td = element(document, 'td', 'p-gutter-md align-top');
    td.append(...content);
    return td;
  };
  const acrossTheTable = (_, ...nodes) => {
    const across = cell(...nodes);
    across.setAttribute('colspan', '5');
    const row = element(document, 'tr', 'border-t border-outline-subtle text-center');
    row.append(across);
    return row;
  };
  const materialRow = (_, material) => {
    const row = element(document, 'tr', 'border-t border-outline-subtle');
    row.append(
      cell(linkTo(document, 'font-title text-title-sm text-primary hover:underline', material.title, address(MATERIAL_DETAILS, { id: material.id }))),
      cell(element(document, 'span', 'font-body text-body-sm', [material.subject, material.level].filter(Boolean).join(' • '))),
      cell(element(document, 'span', 'font-body text-body-sm tabular-nums', material.size)),
      cell(accessBadge(document, material.access)),
      cell(linkTo(document, 'inline-flex items-center min-h-[44px] px-gutter-md rounded border border-secondary-blue text-secondary-blue hover:bg-surface-blue-tint font-label text-label-lg', 'Keep Offline',
        address(DOWNLOAD_DETAILS, { kind: 'materials', id: material.id }))));
    return row;
  };
  await showPages(view.querySelector('[data-list=downloadable]'), document, page => catalogue.downloadable(page),
    { card: materialRow, none: 'No downloadable materials yet.', frame: acrossTheTable });
}
