import { errorMessage } from '../core/http.js';
import { LadderModel } from '../models/LadderModel.js';
import { HistoryView } from '../views/HistoryView.js';
import { handleAuthError, requireAuth } from './AuthGuard.js';

export class HistoryController {
  constructor() {
    this.ladder = new LadderModel();
    this.view = new HistoryView();
  }

  async init() {
    if (!requireAuth()) return;
    try {
      this.view.render(await this.ladder.fetchMyHistory());
    } catch (err) {
      if (!handleAuthError(err)) this.view.showMessage(errorMessage(err, "Impossible de charger l'historique."));
    }
  }
}
