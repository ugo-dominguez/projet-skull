import { apiRequest } from '../core/http.js';

export class ReportsModel {
  validateReason(reason) {
    return reason.trim() ? null : 'La raison du signalement est obligatoire.';
  }

  report(reportedId, gameId, reason) {
    return apiRequest(CONFIG.PLAYER_SERVICE_URL, '/reports', {
      method: 'POST',
      body: JSON.stringify({ reportedId, gameId, reason: reason.trim() }),
    });
  }

  listPending() {
    return apiRequest(CONFIG.PLAYER_SERVICE_URL, '/reports');
  }

  ban(reportId) {
    return apiRequest(CONFIG.PLAYER_SERVICE_URL, `/reports/${reportId}/ban`, { method: 'PUT' });
  }

  dismiss(reportId) {
    return apiRequest(CONFIG.PLAYER_SERVICE_URL, `/reports/${reportId}/dismiss`, { method: 'PUT' });
  }
}
