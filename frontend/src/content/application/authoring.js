// Use cases: adding content (FR-018, FR-027, FR-037, FR-051, SRS 14.2). The file goes from the browser straight to
// storage through a signed link (SRS 9.3, A-37); the API then records the resource as a draft, and it is submitted
// for review. A step that fails after the resource is recorded leaves the draft, and the message says so.

/** The type of a file the browser names no type for, from its ending: the kinds storage accepts (A-37). */
const TYPES = { pdf: 'application/pdf', png: 'image/png', jpg: 'image/jpeg', jpeg: 'image/jpeg', mp4: 'video/mp4', vtt: 'text/vtt' };

/**
 * @param api      content/infrastructure/content-api.js, or a fake in tests
 * @param sendFile content/infrastructure/file-sender.js: (signed link, file, type) => sent
 */
export function createAuthoring({ api, sendFile }) {
  async function store(kind, file) {
    if (!file) throw new Error('Choose the file to upload.');
    const ending = (file.name ?? '').match(/\.([a-z0-9]+)$/i)?.[1]?.toLowerCase() ?? '';
    const contentType = file.type || TYPES[ending] || '';
    const upload = await api.prepareUpload({ kind, contentType });
    await sendFile(upload.uploadUrl, file, contentType);
    return { storageKey: upload.storageKey, format: upload.format, sizeBytes: file.size };
  }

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

  /** FR-049: a premium resource's price, in Uganda shillings; then SRS 14.2: the review. */
  async function finish(kind, id, title, fields) {
    try {
      if (fields.access === 'PREMIUM' && fields.price) await api.setPrice(kind, id, { amount: Number(fields.price), currency: 'UGX' });
      await api.submit(kind, id);
    } catch (error) {
      throw new Error(`“${title}” was saved as a draft, but: ${error.message}`);
    }
    return { id, title };
  }

  return {
    /** FR-027 */
    async addMaterial(fields, file) {
      const stored = await store('DOCUMENT', file);
      const body = { details: details(fields), accessLevel: fields.access, materialType: fields.materialType, file: stored };
      const created = await api.create('materials', body);
      return finish('materials', created.id, body.details.title, fields);
    },
  };
}
