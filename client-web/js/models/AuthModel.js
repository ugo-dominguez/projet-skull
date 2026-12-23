import { apiRequest } from '../core/http.js';
import { saveSession } from './SessionModel.js';

export class AuthModel {
  validateRegistration({ email, username, password, confirm }) {
    if (!email || !username) return 'Veuillez renseigner un email et un pseudo.';
    if (password.length < 6) return 'Le mot de passe doit contenir au moins 6 caractères.';
    if (password !== confirm) return 'Les mots de passe ne correspondent pas.';
    return null;
  }

  async login(email, password) {
    const data = await apiRequest(CONFIG.PLAYER_SERVICE_URL, '/players/login', {
      method: 'POST',
      auth: false,
      body: JSON.stringify({ email, password }),
    });
    saveSession(data.token, { id: data.id, username: data.username, admin: Boolean(data.admin) });
  }

  register(email, username, password) {
    return apiRequest(CONFIG.PLAYER_SERVICE_URL, '/players', {
      method: 'POST',
      auth: false,
      body: JSON.stringify({ email, username, password }),
    });
  }
}
