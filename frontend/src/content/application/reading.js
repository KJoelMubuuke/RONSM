// Use cases: opening, downloading and previewing a resource's file (FR-013, FR-024, FR-025, FR-034, FR-035,
// FR-043). The API checks access and answers with a short-lived signed link to the file in storage (SRS 9.3, A-37);
// this says how the screen should show it.

const IMAGE = /\.(png|jpe?g)$/i;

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
    download: async (kind, id) => (await api.download(kind, id)).url,
    preview: async guideId => {
      const preview = await api.preview(guideId);
      return { url: preview.url, shownAs: shownAs('premium-guides', preview.storageKey) };
    },
  };
}
