import { apiRequest } from '../core/http.js';
import { getUser } from './SessionModel.js';

export class LadderModel {
  async fetchMyHistory() {
    const me = getUser();
    const games = await apiRequest(CONFIG.LADDER_SERVICE_URL, '/me/history');
    return games.map((g) => this.#toRow(g, me.id)).filter(Boolean);
  }

  fetchRanking(limit = 50) {
    return apiRequest(CONFIG.LADDER_SERVICE_URL, `/ladder?sort=wins&limit=${limit}`);
  }

  #toRow(game, userId) {
    const mine = game.players.find((p) => p.userId === userId);
    if (!mine) return null;
    const position = mine.winner ? 1 : 1 + game.players.filter((p) => p.score > mine.score).length;
    const result = mine.winner ? 'WIN' : (mine.hasLeft ? 'LEFT' : 'LOSS');
    return {
      gameId: game.gameId,
      finishedAt: game.finishedAt,
      position,
      totalPlayers: game.players.length,
      score: mine.score,
      result,
    };
  }
}
