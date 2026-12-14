// Screen binder: the Save for Later button of a details page (FR-016, FR-026). What is saved shows in My Library
// and Favourite Lessons (FR-063). Tested in test/content/save-button.test.js.

/** @param view the details page; its button carries data-action save, and its words a [data-part=label] */
export async function bindSaveButton(view, { saving, kind, id }) {
  const button = view.querySelector('[data-action=save]');
  if (!button || !id) return;
  const label = button.querySelector('[data-part=label]') ?? button;
  let saved;
  const show = () => {
    label.textContent = saved ? 'Saved' : 'Save for Later';
    button.setAttribute('aria-pressed', String(saved));
  };
  try {
    saved = await saving.isSaved(kind, id);
  } catch {
    button.hidden = true;
    return;
  }
  show();
  button.addEventListener('click', async () => {
    saved = await saving.toggle(kind, id, saved);
    show();
  });
}
