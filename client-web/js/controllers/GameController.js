import { errorMessage } from '../core/http.js';
import { GameModel } from '../models/GameModel.js';
import { ReportsModel } from '../models/ReportsModel.js';
import { SkinsModel } from '../models/SkinsModel.js';
import { GameView } from '../views/GameView.js';
import { handleAuthError, requireAuth } from './AuthGuard.js';

const POLL_MS = 1500;

export class GameController {
  constructor(gameId) {
    this.gameId = gameId;
    this.game = new GameModel(gameId);
    this.skins = new SkinsModel();
    this.reports = new ReportsModel();
    this.view = new GameView();
    this.busy = false;
    this.pollTimer = null;
  }

  async init() {
    if (!this.gameId) { location.replace('dashboard.html'); return; }
    if (!requireAuth()) return;

    this.view.bind({
      onPlace: (type) => this.act('place', { type }),
      onFold: () => this.act('fold'),
      onBid: (value) => this.bid(value),
      onReveal: (targetSeat) => this.act('reveal', { targetSeat }),
      onLeave: () => this.leave(),
      onReport: (player) => this.report(player),
    });

    try { this.view.setSkins(await this.skins.loadAll()); } catch { /* images par défaut */ }

    await this.refresh();
    this.pollTimer = setInterval(() => this.refresh(), POLL_MS);
    setInterval(() => this.view.renderCountdown(this.game.secondsLeft()), 1000);
  }

  async refresh() {
    if (this.busy || document.hidden) return;
    try {
      this.onState(await this.game.fetchState());
    } catch (err) {
      if (handleAuthError(err)) return;
      if (err.status === 404) { location.replace('dashboard.html'); return; }
      this.view.showMessage(errorMessage(err, 'Serveur injoignable.'));
    }
  }

  async act(path, body) {
    this.busy = true;
    this.view.setBusy();
    try {
      const changed = await this.game.act(path, body);
      this.view.hideMessage();
      this.onState(changed);
    } catch (err) {
      if (handleAuthError(err)) return;
      this.view.showMessage(errorMessage(err, 'Serveur injoignable.'));
    } finally {
      this.busy = false;
    }
    if (this.game.state) this.view.renderControls(this.game.state);
  }

  bid(value) {
    if (Number.isNaN(value)) { this.view.showMessage("Saisissez une valeur d'enchère."); return; }
    return this.act('bid', { value });
  }

  async leave() {
    if (this.game.isRunning()
        && !this.view.confirm('Quitter la partie en cours ? Une IA vous remplacera et vous serez compté comme perdant.')) {
      return;
    }
    try {
      await this.game.leave();
      location.href = 'dashboard.html';
    } catch (err) {
      if (!handleAuthError(err)) this.view.showMessage(errorMessage(err, 'Impossible de quitter.'));
    }
  }

  async report(player) {
    const reason = this.view.askReportReason(player.username);
    if (reason === null) return;
    const problem = this.reports.validateReason(reason);
    if (problem) { this.view.showMessage(problem); return; }
    try {
      await this.reports.report(player.userId, this.gameId, reason);
      this.view.showMessage(`${player.username} a été signalé. Merci, un administrateur va examiner le signalement.`, 'success');
    } catch (err) {
      if (!handleAuthError(err)) this.view.showMessage(errorMessage(err, "Impossible d'envoyer le signalement."));
    }
  }

  onState(changed) {
    if (changed) this.view.render(this.game.state);
    if (this.game.isFinished() && this.pollTimer) {
      clearInterval(this.pollTimer);
      this.pollTimer = null;
    }
  }
}
