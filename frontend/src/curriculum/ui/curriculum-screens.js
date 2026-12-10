// Screens: Subject Management and Topic Management (administrators). Text only: nothing from the API is read as HTML.
import { onSubmit } from '../../shared/ui/forms.js';

function element(document, tag, className, text) {
  const made = document.createElement(tag);
  if (className) made.className = className;
  if (text !== undefined) made.textContent = text;
  return made;
}

/** A Rename button: asks for the new name, saves it, then shows the list again. Cancelling changes nothing. */
function renameButton(document, current, rename, { prompt, alert, show }) {
  const button = element(document, 'button', 'min-h-[44px] px-gutter-md rounded border border-outline-subtle font-label text-label-md text-primary hover:bg-surface-blue-tint', 'Rename');
  button.setAttribute('type', 'button');
  button.setAttribute('data-action', 'rename');
  button.addEventListener('click', async () => {
    const name = prompt(`New name for ${current}`, current);
    if (name === null || name === undefined) return;
    try {
      await rename(name);
      await show();
    } catch (error) {
      alert(error.message);
    }
  });
  return button;
}

/** SRS 5.2, FR-027: one card per subject, and a form that adds one. Gives a promise for the first showing. */
export function bindSubjects({ list, form }, { curriculum, prompt, alert, document }) {
  async function show() {
    const subjects = await curriculum.subjects();
    list.replaceChildren(...subjects.map(subject => {
      const card = element(document, 'div', 'bg-surface-card border border-outline-subtle rounded-lg p-gutter-lg flex justify-between items-center gap-gutter-sm');
      card.append(
        element(document, 'h2', 'font-title text-title-md text-primary', subject.name),
        renameButton(document, subject.name, name => curriculum.renameSubject(subject.id, name), { prompt, alert, show }));
      return card;
    }));
  }
  onSubmit(form, async ({ name }) => {
    await curriculum.addSubject(name);
    form.querySelector('[name=name]').value = '';
    await show();
  }, document);
  return show();
}

/** SRS 5.3, FR-027: one row per topic with its subject, and a form that adds one to a chosen subject. */
export function bindTopics({ list, form }, { curriculum, prompt, alert, document }) {
  const cell = (text, className = 'p-gutter-md font-body text-body-md text-on-surface') => element(document, 'td', className, text);
  async function show() {
    const topics = await curriculum.topics();
    if (topics.length === 0) {
      const empty = cell('No topic yet. Add the first one above.', 'p-gutter-md font-body text-body-md text-text-muted');
      empty.setAttribute('colspan', '3');
      const row = element(document, 'tr');
      row.append(empty);
      list.replaceChildren(row);
      return;
    }
    list.replaceChildren(...topics.map(topic => {
      const actions = cell();
      actions.append(renameButton(document, topic.name, name => curriculum.renameTopic(topic.id, name), { prompt, alert, show }));
      const row = element(document, 'tr');
      row.append(cell(topic.name), cell(topic.subjectName), actions);
      return row;
    }));
  }
  async function fillSubjects() {
    const subjects = await curriculum.subjects();
    form.querySelector('[name=subjectId]').replaceChildren(...subjects.map(subject => {
      const option = element(document, 'option', '', subject.name);
      option.value = subject.id;
      return option;
    }));
  }
  onSubmit(form, async ({ subjectId, name }) => {
    await curriculum.addTopic(subjectId, name);
    form.querySelector('[name=name]').value = '';
    await show();
  }, document);
  return Promise.all([fillSubjects(), show()]);
}
