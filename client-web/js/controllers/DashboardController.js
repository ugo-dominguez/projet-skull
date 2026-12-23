import { errorMessage } from '../core/http.js';
import { LobbyModel } from '../models/LobbyModel.js';
import { SkinsModel } from '../models/SkinsModel.js';
import { DashboardView } from '../views/DashboardView.js';
import { handleAuthError, requireAuth } from './AuthGuard.js';

const REFRESH_MS = 5000;

export class DashboardController {
  constructor() {
    this.lobby = new LobbyModel();
    this.skins = new SkinsModel();
    this.view = new DashboardView();
  }

  async init() {
    if (!requireAuth()) return;

    this.view.bindCreate((form) => this.createGame(form));
    this.view.bindRefresh(() => this.refresh());

    await this.loadSkins();
    await this.refresh();
    setInterval(() => this.refresh(), REFRESH_MS);
  }

  async loadSkins() {
    try {
      this.view.renderSkinOptions(await this.skins.loadOwned());
    } catch (err) {
      handleAuthError(err);
    }
  }

  async refresh() {
    try {
      const lobby = await this.lobby.fetchLobby();
      this.view.renderLobby(lobby, {
        onOpen: (game) => this.openGame(game.id),
        onJoin: (game) => this.joinGame(game),
        onLeave: (game) => this.leaveGame(game),
      });
    } catch (err) {
      if (!handleAuthError(err)) this.view.showMessage(errorMessage(err, 'Impossible de charger les parties.'));
    }
  }

  async createGame({ maxPlayers, aiCount, skinChoice }) {
    const problem = this.lobby.validateNewGame(maxPlayers, aiCount);
    if (problem) { this.view.showMessage(problem); return; }
    try {
      const game = await this.lobby.create(maxPlayers, aiCount, this.skins.pickSkinId(skinChoice));
      this.openGame(game.id);
    } catch (err) {
      if (!handleAuthError(err)) this.view.showMessage(errorMessage(err, 'Impossible de créer la partie.'));
    }
  }

  async joinGame(game) {
    try {
      await this.lobby.join(game.id, this.skins.pickSkinId(this.view.getSkinChoice()));
      this.openGame(game.id);
      return true;
    } catch (err) {
      if (!handleAuthError(err)) this.view.showMessage(errorMessage(err, 'Impossible de rejoindre la partie.'));
      return false;
    }
  }

  async leaveGame(game) {
    if (this.lobby.leaveCostsLoss(game)
        && !this.view.confirm('Quitter une partie en cours ? Une IA vous remplacera et vous serez compté comme perdant.')) {
      return false;
    }
    try {
      await this.lobby.leave(game.id);
      this.view.showMessage('Vous avez quitté la partie.', 'success');
      await this.refresh();
      return true;
    } catch (err) {
      if (!handleAuthError(err)) this.view.showMessage(errorMessage(err, 'Impossible de quitter la partie.'));
      return false;
    }
  }

  openGame(gameId) {
    location.href = `game.html?id=${gameId}`;
  }
}
