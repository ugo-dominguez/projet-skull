export class MessageView {
  constructor(element) {
    this.element = element;
    this.timer = null;
  }

  show(text, type = 'error') {
    const el = this.element;
    el.textContent = text;
    el.className = `message ${type}`;
    el.hidden = false;
    el.onclick = () => { el.hidden = true; };
    clearTimeout(this.timer);
    this.timer = setTimeout(() => { el.hidden = true; }, type === 'error' ? 8000 : 4000);
  }

  hide() {
    this.element.hidden = true;
  }
}
