// A very small stand-in for the browser DOM: enough for the screen binders, so they are tested without a browser.
// Selectors: tag, [attr], [attr=value] and their combinations, such as form[data-form=sign-in].

class FakeElement {
  constructor(tag, attributes = {}, children = []) {
    this.tagName = tag.toUpperCase();
    this.attributes = { ...attributes };
    this.children = [];
    this.listeners = {};
    this.textContent = '';
    this.value = attributes.value ?? '';
    this.disabled = false;
    this.checked = 'checked' in attributes;
    this.hidden = 'hidden' in attributes;
    this.className = attributes.class ?? '';
    this.append(...children);
  }
  get name() { return this.attributes.name; }
  get type() { return this.attributes.type; }
  get dataset() {
    const data = {};
    for (const [key, value] of Object.entries(this.attributes)) {
      if (key.startsWith('data-')) data[key.slice(5).replace(/-([a-z])/g, (_, c) => c.toUpperCase())] = value;
    }
    return data;
  }
  getAttribute(key) { return this.attributes[key] ?? null; }
  setAttribute(key, value) { this.attributes[key] = String(value); }
  append(...nodes) {
    for (const node of nodes) {
      const child = typeof node === 'string' ? Object.assign(new FakeElement('#text'), { textContent: node }) : node;
      child.parent = this;
      this.children.push(child);
    }
  }
  prepend(node) { this.append(node); this.children.unshift(this.children.pop()); }
  replaceChildren(...nodes) { this.children = []; this.append(...nodes); }
  remove() { this.parent.children = this.parent.children.filter(child => child !== this); }
  get text() { return this.textContent + this.children.map(c => c.text).join(''); }
  get elements() { return this.descendants().filter(e => e.name); }
  descendants() { return this.children.flatMap(c => [c, ...c.descendants()]); }
  querySelectorAll(selector) { return this.descendants().filter(e => matches(e, selector)); }
  querySelector(selector) { return this.querySelectorAll(selector)[0] ?? null; }
  addEventListener(type, listener) { (this.listeners[type] ??= []).push(listener); }
  /** Fires an event and waits for async listeners; returns the event so tests can see preventDefault. */
  async fire(type) {
    const event = { type, target: this, defaultPrevented: false, preventDefault() { this.defaultPrevented = true; } };
    await Promise.all((this.listeners[type] ?? []).map(listener => listener(event)));
    return event;
  }
}

function matches(element, selector) {
  const [, tag, rest] = selector.match(/^([a-z0-9]*)(.*)$/i);
  if (tag && element.tagName !== tag.toUpperCase()) return false;
  for (const [, key, value] of rest.matchAll(/\[([a-z-]+)(?:=["']?([^\]"']*)["']?)?\]/gi)) {
    if (!(key in element.attributes)) return false;
    if (value !== undefined && element.attributes[key] !== value) return false;
  }
  return true;
}

export const el = (tag, attributes, ...children) => new FakeElement(tag, attributes, children);

/** A document whose body holds the given elements. */
export function fakeDocument(...children) {
  const body = el('body', {}, ...children);
  return { body, querySelector: s => body.querySelector(s), querySelectorAll: s => body.querySelectorAll(s), createElement: tag => el(tag) };
}

/** A navigate function that records where the screen was sent. */
export function recordingNavigate() {
  const visited = [];
  const navigate = path => visited.push(path);
  return { navigate, visited };
}
