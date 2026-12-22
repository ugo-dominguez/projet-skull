import { apiRequest } from '../core/http.js';

export const MIN_PLAYERS = 3;
export const MAX_PLAYERS = 6;

export class LobbyModel {
  validateNewGame(maxPlayers, aiCount) {
    if (Number.isNaN(maxPlayers) || maxPlayers < MIN_PLAYERS || maxPlayers > MAX_PLAYERS) {
      return `Le nombre de joueurs doit être entre ${MIN_PLAYERS} et ${MAX_PLAYERS}.`;
    }
    if (Number.isNaN(aiCount) || aiCount < 0 || aiCount >= maxPlayers) {
      return "Le nombre d'IA doit être positif et inférieur au nombre de joueurs.";
    }
    return null;
  }

  async fetchLobby() {
    const [open, mine] = await Promise.all([
      apiRequest(CONFIG.GAME_SERVICE_URL, '/games'),
      apiRequest(CONFIG.GAME_SERVICE_URL, '/games/mine'),
    ]);
    const mineIds = new Set(mine.map((g) => g.id));
    const joinable = open.filter((g) => !mineIds.has(g.id) && g.humansJoined < g.humanSlots);
    return { mine, joinable };
  }

  create(maxPlayers, aiCount, skinId) {
    return apiRequest(CONFIG.GAME_SERVICE_URL, '/games', {
      method: 'POST',
      body: JSON.stringify({ maxPlayers, aiCount, skinId }),
    });
  }

  join(gameId, skinId) {
    return apiRequest(CONFIG.GAME_SERVICE_URL, `/games/${gameId}/join`, {
      method: 'POST',
      body: JSON.stringify({ skinId }),
    });
  }

  leave(gameId) {
    return apiRequest(CONFIG.GAME_SERVICE_URL, `/games/${gameId}/leave`, { method: 'POST' });
  }

  leaveCostsLoss(game) {
    return game.status === 'IN_PROGRESS';
  }
}
