// Screens: My Downloads and Download Details, the copies kept on this device (SRS 7.6, 13, A-39).
// Tested in test/learning/download-screens.test.js.
import { element, link, notAvailable, say, write } from '../../shared/ui/elements.js';
import { detailsOf, offlineOf } from './learning-elements.js';

export const MY_DOWNLOADS = '/learning/pages/my-downloads/MyDownloads.html';

const BUTTON = 'inline-flex items-center justify-center min-h-[44px] px-gutter-md rounded border font-label text-label-lg transition-colors duration-state-change';
const STATES = { ready: 'Offline Ready', failed: 'Download failed' };
const files = count => `${count} file${count === 1 ? '' : 's'}`;

function button(document, action, text, tone) {
  const made = element(document, 'button', `${BUTTON} ${tone}`, text);
  made.setAttribute('type', 'button');
  made.setAttribute('data-action', action);
  return made;
}

function cell(document, ...content) {
  const td = element(document, 'td', 'px-gutter-md py-gutter-sm align-top');
  td.append(...content);
  return td;
}

/** SRS 13.3: one row per copy: what it is, its type and size, whether it is ready, and what can be done with it. */
function row(document, copy, { retry, remove }) {
  const tr = element(document, 'tr', 'border-t border-outline-subtle');
  const title = element(document, 'a', 'font-title text-title-sm text-primary hover:underline', copy.title);
  title.setAttribute('href', offlineOf(copy));
  const ready = copy.status === 'ready';
  const actions = element(document, 'div', 'flex flex-wrap gap-gutter-xs');
  if (!ready) {
    const again = button(document, 'retry', 'Retry', 'border-secondary-blue text-secondary-blue hover:bg-surface-blue-tint');
    again.addEventListener('click', () => retry(copy));
    actions.append(again);
  }
  const forget = button(document, 'delete', 'Delete', 'border-outline-subtle text-on-surface hover:bg-surface-neutral-tint');
  forget.addEventListener('click', () => remove(copy));
  actions.append(forget);
  tr.append(
    cell(document, title, element(document, 'p', 'font-body text-body-sm text-text-muted', copy.place)),
    cell(document, element(document, 'span', 'font-body text-body-sm', [copy.noun, copy.fileType, copy.size].filter(Boolean).join(' • '))),
    cell(document, element(document, 'span', `font-label text-label-md ${ready ? 'text-primary-green' : 'text-error'}`, STATES[copy.status] ?? copy.status)),
    cell(document, actions));
  return tr;
}

/** SRS 13.3: the copies kept here, the space they use, and retry and delete; A-39: those removed as access ended. */
export async function bindMyDownloads(view, { downloads, document }) {
  const slot = name => view.querySelector(`[data-downloads=${name}]`);
  const list = view.querySelector('[data-list=downloads]');

  async function show() {
    const found = await downloads.list();
    write(slot('used'), found.used || '0 KB');
    write(slot('ready'), `Offline Ready (${files(found.ready)})`);
    const withdrawn = slot('withdrawn');
    if (withdrawn) {
      withdrawn.hidden = found.withdrawn.length === 0;
      withdrawn.textContent = `Removed from this device because your access ended: ${found.withdrawn.join(', ')}.`;
    }
    const actions = {
      retry: async copy => { await downloads.keep(copy.kind, copy.id).catch(error => write(slot('problem'), error.message)); await show(); },
      remove: async copy => { await downloads.forget(copy.kind, copy.id); await show(); },
    };
    if (found.copies.length) {
      list.replaceChildren(...found.copies.map(copy => row(document, copy, actions)));
    } else {
      const empty = element(document, 'td', 'px-gutter-md py-gutter-lg font-body text-body-md text-text-muted',
        'Nothing kept offline yet. Open a paper, note or guide you can use and choose Offline Copy to keep it on this device.');
      empty.setAttribute('colspan', '4');
      const tr = element(document, 'tr');
      tr.append(empty);
      list.replaceChildren(tr);
    }
  }
  await show();
}

/** What the page says of a copy, or of a resource with no copy here. */
function stateOf(copy, resource) {
  if (copy?.status === 'ready') {
    const facts = [copy.fileType && `File type: ${copy.fileType}`, copy.size && `Size: ${copy.size}`, `Kept on ${copy.saved}`];
    return ['Offline Ready', `${facts.filter(Boolean).join(' • ')}. Opens without a connection on this device.`];
  }
  if (copy) return ['Download failed', 'The file could not be fetched. Try again when you have a connection.'];
  if (!resource.downloadable) return ['Online only', `This ${resource.noun.toLowerCase()} needs an internet connection: it cannot be kept on this device.`];
  return ['Not kept offline', `${[resource.noun, resource.place].filter(Boolean).join(' • ')}. Keep a copy on this device to read it without a connection.`];
}

/**
 * SRS 7.6, 13.3: one copy: open it from this device, delete it, keep or retry it. The link gives kind and id.
 * @param toUrl makes a link to a kept file (URL.createObjectURL in the browser)
 */
export async function bindDownloadDetails(view, { downloads, kind, id, document, navigate, toUrl }) {
  const slot = name => view.querySelector(`[data-download=${name}]`);
  const action = name => view.querySelector(`[data-action=${name}]`);
  const show = (name, shown) => { const found = action(name); if (found) found.hidden = !shown; };

  async function render() {
    const { copy, resource } = await downloads.details(kind, id);
    if (!copy && !resource) return say(view, document, notAvailable('download'));
    const title = copy?.title ?? resource.title;
    write(slot('crumb'), title);
    write(slot('title'), title);
    const [state, about] = stateOf(copy, resource);
    write(slot('state'), state);
    write(slot('about'), about);
    link(slot('online'), detailsOf({ kind, id }));

    const ready = copy?.status === 'ready';
    show('open', ready);
    if (ready) link(action('open'), toUrl(await downloads.file(kind, id)));
    show('delete', Boolean(copy));
    show('keep', !ready && (Boolean(copy) || Boolean(resource?.downloadable)));
    write(action('keep'), copy ? 'Retry Download' : 'Keep Offline Copy');
    return undefined;
  }

  action('keep')?.addEventListener('click', async () => {
    write(slot('problem'), '');
    try {
      await downloads.keep(kind, id);
    } catch (error) {
      write(slot('problem'), error.message);
    }
    await render();
  });
  action('delete')?.addEventListener('click', async () => {
    await downloads.forget(kind, id);
    navigate(MY_DOWNLOADS);
  });
  await render();
}
