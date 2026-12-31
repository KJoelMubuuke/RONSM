// Binds a form to an action: the browser does not reload the page, the button is disabled while the action runs,
// and a refusal is shown in the form.

/** @param action gets the form's named fields, such as { contact, password } */
export function onSubmit(form, action, document) {
  const button = form.querySelector('[type=submit]');
  form.addEventListener('submit', async event => {
    event.preventDefault();
    hideMessage(form);
    if (button) button.disabled = true;
    try {
      await action(fieldsOf(form));
    } catch (error) {
      showMessage(form, error.message, document);
    } finally {
      if (button) button.disabled = false;
    }
  });
}

/** The named fields; of radio buttons and boxes, only the chosen and ticked ones. */
export function fieldsOf(form) {
  const chosen = field => (field.type !== 'radio' && field.type !== 'checkbox') || field.checked;
  return Object.fromEntries([...form.elements].filter(field => field.name && chosen(field)).map(field => [field.name, field.value]));
}

/** @param kind 'error' or 'success' */
export function showMessage(form, text, document, kind = 'error') {
  let message = form.querySelector('[role=alert]');
  if (!message) {
    message = document.createElement('p');
    message.setAttribute('role', 'alert');
    form.prepend(message);
  }
  message.className = `font-body text-body-md rounded px-3 py-2 ${kind === 'success' ? 'text-primary-green bg-surface-green' : 'text-error bg-surface-exit'}`;
  message.textContent = text;
  message.hidden = false;
}

function hideMessage(form) {
  const message = form.querySelector('[role=alert]');
  if (message) message.hidden = true;
}

/**
 * A button beside a password field that shows what was typed, and hides it again: data-action=reveal-password, with
 * aria-controls naming the field. Its Material icon and spoken label say what the next press does.
 */
export function bindPasswordReveal(root) {
  for (const button of root.querySelectorAll('[data-action=reveal-password]')) {
    const field = root.querySelector(`input[id=${button.getAttribute('aria-controls')}]`);
    if (!field) continue;
    const icon = button.querySelector('span');
    button.addEventListener('click', () => {
      const shown = field.type === 'password';
      field.setAttribute('type', shown ? 'text' : 'password');
      button.setAttribute('aria-pressed', String(shown));
      button.setAttribute('aria-label', shown ? 'Hide password' : 'Show password');
      if (icon) icon.textContent = shown ? 'visibility_off' : 'visibility';
    });
  }
}
