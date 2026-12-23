import { errorMessage } from '../core/http.js';
import { AuthModel } from '../models/AuthModel.js';
import { LoginView } from '../views/LoginView.js';
import { redirectIfLoggedIn } from './AuthGuard.js';

export class LoginController {
  constructor() {
    this.auth = new AuthModel();
    this.view = new LoginView();
  }

  init() {
    if (redirectIfLoggedIn()) return;
    this.view.bindSubmit((form) => this.submit(form));
  }

  async submit({ email, password }) {
    this.view.setBusy(true);
    try {
      await this.auth.login(email, password);
      location.href = 'dashboard.html';
    } catch (err) {
      this.view.showMessage(this.#errorText(err));
      this.view.setBusy(false);
    }
  }

  #errorText(err) {
    if (err.status === 401) return 'Identifiants incorrects.';
    if (err.status === 403) return 'Ce compte est banni.';
    return errorMessage(err, 'Impossible de joindre le serveur.');
  }
}
