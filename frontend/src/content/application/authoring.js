// Use cases: adding and editing content (FR-018, FR-027, FR-037, FR-039, FR-049, FR-051, SRS 14.2, 16.2). Each file
// goes from the browser straight to storage through a signed link (SRS 9.3, A-37); the API then records the resource
// as a draft, and it is submitted for review. A step that fails after the resource is recorded leaves the draft, and
// the message says so. An edit saves the corrected details, a guide's new price, and can send a draft to review.

/** The type of a file the browser names no type for, from its ending: the kinds storage accepts (A-37). */
const TYPES = { pdf: 'application/pdf', png: 'image/png', jpg: 'image/jpeg', jpeg: 'image/jpeg', mp4: 'video/mp4', vtt: 'text/vtt' };

/**
 * @param api           content/infrastructure/content-api.js, or a fake in tests
 * @param sendFile      content/infrastructure/file-sender.js: (signed link, file, type) => sent
 * @param videoDuration content/infrastructure/video-duration.js: (video file) => its length in seconds
 */
export function createAuthoring({ api, sendFile, videoDuration }) {
  /** Sends the file to storage; gives what the API records about it. */
  async function store(kind, file, what = 'file') {
    if (!file) throw new Error(`Choose the ${what} to upload.`);
    const ending = (file.name ?? '').match(/\.([a-z0-9]+)$/i)?.[1]?.toLowerCase() ?? '';
    const contentType = file.type || TYPES[ending] || '';
    const upload = await api.prepareUpload({ kind, contentType });
    await sendFile(upload.uploadUrl, file, contentType);
    return { storageKey: upload.storageKey, format: upload.format, sizeBytes: file.size };
  }
  const storeIfChosen = async (kind, file) => (file ? store(kind, file) : null);

  /** SRS 16.1: every resource says where it comes from, and whom to credit. */
  const details = fields => ({
    title: (fields.title ?? '').trim(),
    description: (fields.description ?? '').trim(),
    educationLevelId: fields.educationLevelId,
    subjectId: fields.subjectId,
    topicId: fields.topicId || null,
    origin: fields.origin,
    attribution: (fields.attribution ?? '').trim(),
  });

  /** Records the draft; then FR-049: a premium resource's price, in Uganda shillings; then SRS 14.2: the review. */
  async function record(kind, body, fields, premium) {
    const { title } = body.details;
    const created = await api.create(kind, body);
    try {
      if (premium && fields.price) await api.setPrice(kind, created.id, { amount: Number(fields.price), currency: 'UGX' });
      await api.submit(kind, created.id);
    } catch (error) {
      throw new Error(`“${title}” was saved as a draft, but: ${error.message}`);
    }
    return { id: created.id, title };
  }

  return {
    /**
     * FR-051, SRS 16.2: saves the corrected details; FR-049: then a guide's new price; SRS 14.2: then, when asked
     * (then: 'submit'), sends the draft to review. A step that fails after the details are saved says so.
     */
    async saveEdits(item, fields) {
      const { kind, id } = item;
      const corrected = details(fields);
      await api.updateDetails(kind, id, corrected);
      const submitted = fields.then === 'submit';
      try {
        if (item.type === 'PREMIUM_GUIDE' && fields.price && fields.price !== item.fields.price) {
          await api.setPrice(kind, id, { amount: Number(fields.price), currency: 'UGX' });
        }
        if (submitted) await api.submit(kind, id);
      } catch (error) {
        throw new Error(`“${corrected.title}” was saved, but: ${error.message}`);
      }
      return { title: corrected.title, submitted };
    },

    /** FR-027 */
    async addMaterial(fields, { file }) {
      const stored = await store('DOCUMENT', file);
      return record('materials', { details: details(fields), accessLevel: fields.access, materialType: fields.materialType, file: stored },
        fields, fields.access === 'PREMIUM');
    },

    /** FR-018; FR-012: the length is read from the video before anything is sent; FR-017: the transcript is optional. */
    async addLesson(fields, { video, transcript }) {
      if (!video) throw new Error('Choose the video to upload.');
      const seconds = await videoDuration(video);
      const { storageKey: videoKey } = await store('VIDEO', video, 'video');
      const transcriptKey = (await storeIfChosen('TRANSCRIPT', transcript))?.storageKey ?? null;
      return record('lessons', { details: details(fields), accessLevel: fields.access, videoKey, durationSeconds: Math.round(seconds), transcriptKey },
        fields, fields.access === 'PREMIUM');
    },

    /** FR-030, FR-037; SRS 6.4: papers are always free. FR-033: the year may not apply. */
    async addPaper(fields, { file }) {
      const stored = await store('DOCUMENT', file);
      return record('question-papers', { details: details(fields), examinationType: fields.examinationType, year: fields.year ? Number(fields.year) : null, file: stored },
        fields, false);
    },

    /** FR-039: the paper it solves, if any; FR-043: an optional free sample. Guides are always premium. */
    async addGuide(fields, { file, preview }) {
      const stored = await store('DOCUMENT', file);
      const sample = await storeIfChosen('DOCUMENT', preview);
      return record('premium-guides', { details: details(fields), questionPaperId: fields.questionPaperId || null, file: stored, preview: sample },
        fields, true);
    },
  };
}
