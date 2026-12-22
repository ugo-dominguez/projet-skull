import { apiRequest } from '../core/http.js';

export class GameModel {
  constructor(gameId) {
    this.gameId = gameId;
    this.state = null;
    this.lastKey = null;
    this.deadline = null;
  }

  async fetchState() {
    return this.#apply(await apiRequest(CONFIG.GAME_SERVICE_URL, `/games/${this.gameId}/state`));
  }

  async act(path, body) {
    const state = await apiRequest(CONFIG.GAME_SERVICE_URL, `/games/${this.gameId}/${path}`, {
      method: 'POST',
      body: JSON.stringify(body || {}),
    });
    return this.#apply(state);
  }

  leave() {
    return apiRequest(CONFIG.GAME_SERVICE_URL, `/games/${this.gameId}/leave`, { method: 'POST' });
  }

  isRunning() { return Boolean(this.state) && this.state.status === 'IN_PROGRESS'; }
  isFinished() { return Boolean(this.state) && this.state.status === 'FINISHED'; }

  secondsLeft() {
    if (!this.deadline || !this.isRunning()) return null;
    return Math.max(0, Math.round((this.deadline - Date.now()) / 1000));
  }

  #apply(state) {
    this.state = state;
    this.deadline = state.turnSecondsLeft == null ? null : Date.now() + state.turnSecondsLeft * 1000;
    const { turnSecondsLeft, ...stable } = state;
    const key = JSON.stringify(stable);
    const changed = key !== this.lastKey;
    this.lastKey = key;
    return changed;
  }
}
