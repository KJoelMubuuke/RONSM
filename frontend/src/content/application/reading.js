// Use cases: opening, downloading and previewing a resource's file (FR-013, FR-024, FR-025, FR-034, FR-035,
// FR-043). The API checks access and answers with a short-lived signed link to the file in storage (SRS 9.3, A-37);
// this says how the screen should show it.

const IMAGE = /\.(png|jpe?g)$/i;
const ENDING = /\.[a-z0-9]+$/i;
// Characters that Windows, macOS or Android refuse in a file name, and control characters.
const REFUSED = /[\\/:*?"<>|\u0000-\u001f]/g;

function fileName(title, storageKey) {
  const name = (title ?? '').trim().replace(REFUSED, '-') || 'download';
  return name + ((storageKey ?? '').match(ENDING)?.[0] ?? '');
}

/** @param api content/infrastructure/content-api.js, or a fake in tests */
export function createReading({ api }) {
  // A lesson is a video (FR-013); any other file is a PDF or an image (FR-023, A-37).
  const shownAs = (kind, storageKey) => {
    if (kind === 'lessons') return 'video';
    return IMAGE.test(storageKey ?? '') ? 'image' : 'pdf';
  };
  return {
    /** @param kind lessons, materials, question-papers or premium-guides */
    open: async (kind, id) => {
      const delivery = await api.open(kind, id);
      return { url: delivery.url, shownAs: shownAs(kind, delivery.storageKey) };
    },
    /** The file is saved under the resource's title, with the ending of the stored file (.pdf, .png, .jpg). */
    download: async (kind, id, title) => {
      const delivery = await api.download(kind, id);
      return { url: delivery.url, fileName: fileName(title, delivery.storageKey) };
    },
    preview: async guideId => {
      const preview = await api.preview(guideId);
      return { url: preview.url, shownAs: shownAs('premium-guides', preview.storageKey) };
    },
  };
}
