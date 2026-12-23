import { apiRequest } from '../core/http.js';

export class PlayersModel {
  list() {
    return apiRequest(CONFIG.PLAYER_SERVICE_URL, '/players');
  }

  ban(playerId) {
    return apiRequest(CONFIG.PLAYER_SERVICE_URL, `/players/${playerId}/ban`, { method: 'PUT' });
  }

  unban(playerId) {
    return apiRequest(CONFIG.PLAYER_SERVICE_URL, `/players/${playerId}/unban`, { method: 'PUT' });
  }
}
