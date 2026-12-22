import { errorMessage } from '../core/http.js';
import { LadderModel } from '../models/LadderModel.js';
import { RankingView } from '../views/RankingView.js';
import { handleAuthError, requireAuth } from './AuthGuard.js';

export class RankingController {
  constructor() {
    this.ladder = new LadderModel();
    this.view = new RankingView();
  }

  async init() {
    if (!requireAuth()) return;
    try {
      this.view.render(await this.ladder.fetchRanking());
    } catch (err) {
      if (!handleAuthError(err)) this.view.showMessage(errorMessage(err, 'Impossible de charger le classement.'));
    }
  }
}
