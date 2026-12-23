import { MessageView } from './MessageView.js';

export class RegisterView {
  constructor() {
    this.messages = new MessageView(document.getElementById('message'));
    this.form = document.getElementById('register-form');
    this.submitBtn = document.getElementById('submit-btn');
  }

  bindSubmit(handler) {
    this.form.addEventListener('submit', (event) => {
      event.preventDefault();
      handler({
        email: document.getElementById('email').value.trim(),
        username: document.getElementById('username').value.trim(),
        password: document.getElementById('password').value,
        confirm: document.getElementById('confirm').value,
      });
    });
  }

  setBusy(busy) { this.submitBtn.disabled = busy; }
  showMessage(text, type = 'error') { this.messages.show(text, type); }
}
