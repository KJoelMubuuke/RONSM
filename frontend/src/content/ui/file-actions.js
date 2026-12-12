// Screen binder: the Open, Watch, Download and Preview buttons of a details page (FR-013, FR-024, FR-025, FR-034,
// FR-035, FR-043). The file is shown inside the page, in the part named viewer, from a short-lived signed link.

const REFUSALS = {
  403: 'This is premium: it opens once it has been bought.',
  503: 'Files cannot be opened yet. Please try again later.',
};

const VIEWERS = {
  pdf: (document, url) => attributes(document.createElement('iframe'), { src: url, title: 'Document', class: 'w-full h-[80vh] rounded-lg border border-outline-variant bg-surface' }),
  image: (document, url) => attributes(document.createElement('img'), { src: url, alt: 'Document', class: 'w-full rounded-lg border border-outline-variant' }),
  video: (document, url) => attributes(document.createElement('video'), { src: url, controls: '', preload: 'metadata', class: 'w-full rounded-lg bg-black' }),
};

function attributes(element, values) {
  for (const [name, value] of Object.entries(values)) element.setAttribute(name, value);
  return element;
}

/**
 * @param view     the details page; its buttons carry data-action open, download or preview
 * @param reading  content/application/reading.js
 * @param kind     lessons, materials, question-papers or premium-guides
 * @param save     content/infrastructure/file-saver.js
 */
export function bindFileActions(view, { reading, kind, id, document, navigate, save }) {
  const viewer = view.querySelector('[data-part=viewer]');
  const show = element => {
    if (!viewer) return;
    viewer.replaceChildren(element);
    viewer.hidden = false;
  };
  const refused = error => {
    const note = document.createElement('p');
    note.className = 'text-body-md text-on-surface-variant';
    note.textContent = REFUSALS[error.status] ?? error.message;
    show(note);
  };
  const on = (action, act) => {
    const button = view.querySelector(`[data-action=${action}]`);
    if (button) button.addEventListener('click', () => act().catch(refused));
  };
  on('open', async () => {
    const { url, shownAs } = await reading.open(kind, id);
    show(VIEWERS[shownAs](document, url));
  });
  on('preview', async () => {
    const { url, shownAs } = await reading.preview(id);
    show(VIEWERS[shownAs](document, url));
  });
  // FR-025, FR-035: saved under the title the page shows; if the page may not fetch the file, the browser opens it.
  on('download', async () => {
    const title = view.querySelector('[data-resource=title]')?.textContent ?? '';
    const { url, fileName } = await reading.download(kind, id, title);
    try {
      await save(url, fileName);
    } catch {
      navigate(url);
    }
  });
}
