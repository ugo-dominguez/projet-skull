import { MessageView } from './MessageView.js';

export class LoginView {
  constructor() {
    this.messages = new MessageView(document.getElementById('message'));
    this.form = document.getElementById('login-form');
    this.submitBtn = document.getElementById('submit-btn');
  }

  bindSubmit(handler) {
    this.form.addEventListener('submit', (event) => {
      event.preventDefault();
      handler({
        email: document.getElementById('email').value.trim(),
        password: document.getElementById('password').value,
      });
    });
  }

  setBusy(busy) { this.submitBtn.disabled = busy; }
  showMessage(text, type = 'error') { this.messages.show(text, type); }
}
