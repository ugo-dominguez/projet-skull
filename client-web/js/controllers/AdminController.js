import { errorMessage } from '../core/http.js';
import { PlayersModel } from '../models/PlayersModel.js';
import { ReportsModel } from '../models/ReportsModel.js';
import { AdminView } from '../views/AdminView.js';
import { handleAuthError, requireAdmin } from './AuthGuard.js';

export class AdminController {
  constructor() {
    this.reports = new ReportsModel();
    this.players = new PlayersModel();
    this.view = new AdminView();
  }

  init() {
    if (!requireAdmin()) return;
    this.loadAll();
  }

  loadAll() {
    return Promise.all([this.loadReports(), this.loadPlayers()]);
  }

  async loadReports() {
    try {
      this.view.renderReports(await this.reports.listPending(), {
        onBan: (r) => this.#run(() => this.reports.ban(r.id), 'Joueur banni.', 'Bannir ce joueur ?'),
        onDismiss: (r) => this.#run(() => this.reports.dismiss(r.id), 'Signalement classé.'),
      });
    } catch (err) {
      if (!handleAuthError(err)) this.view.showMessage('Impossible de charger les signalements.');
    }
  }

  async loadPlayers() {
    try {
      this.view.renderPlayers(await this.players.list(), {
        onBan: (p) => this.#run(() => this.players.ban(p.id), 'Joueur banni.', `Bannir ${p.username} ?`),
        onUnban: (p) => this.#run(() => this.players.unban(p.id), 'Joueur débanni.'),
      });
    } catch (err) {
      if (!handleAuthError(err)) this.view.showMessage('Impossible de charger les joueurs.');
    }
  }

  async #run(action, successText, confirmText) {
    if (confirmText && !this.view.confirm(confirmText)) return false;
    try {
      await action();
      this.view.showMessage(successText, 'success');
      await this.loadAll();
      return true;
    } catch (err) {
      if (handleAuthError(err)) return true;
      this.view.showMessage(errorMessage(err, 'Action impossible.'));
      return false;
    }
  }
}
