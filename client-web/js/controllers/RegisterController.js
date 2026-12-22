import { AuthModel } from '../models/AuthModel.js';
import { RegisterView } from '../views/RegisterView.js';

export class RegisterController {
  constructor() {
    this.auth = new AuthModel();
    this.view = new RegisterView();
  }

  init() {
    this.view.bindSubmit((form) => this.submit(form));
  }

  async submit(form) {
    const problem = this.auth.validateRegistration(form);
    if (problem) { this.view.showMessage(problem); return; }

    this.view.setBusy(true);
    try {
      await this.auth.register(form.email, form.username, form.password);
      this.view.showMessage('Compte créé ! Redirection vers la connexion...', 'success');
      setTimeout(() => { location.href = 'login.html'; }, 1200);
    } catch (err) {
      this.view.showMessage(this.#errorText(err));
      this.view.setBusy(false);
    }
  }

  #errorText(err) {
    if (!err.status) return 'Impossible de joindre le serveur.';
    if (err.status === 409) return err.message;
    if (err.status === 400) {
      return err.message && !err.message.startsWith('Erreur ')
        ? err.message
        : "Données d'inscription invalides.";
    }
    return err.message || `Erreur lors de l'inscription (${err.status}).`;
  }
}
