if (requireAuth()) { initHeader(); }

const message = document.getElementById('message');
const body = document.getElementById('history-body');
const emptyEl = document.getElementById('empty');

loadHistory();

async function loadHistory() {
  try {
    const rows = await apiRequest(CONFIG.LADDER_SERVICE_URL, `/players/${getUser().id}/history`);
    body.innerHTML = '';
    emptyEl.hidden = rows.length > 0;
    rows.forEach((r) => {
      const tr = document.createElement('tr');
      const values = [
        r.gameId ? r.gameId.slice(0, 8) : '-',
        r.date ? new Date(r.date).toLocaleString('fr-FR') : '-',
        r.position ?? '-',
        r.points ?? '-',
        r.result ?? '-',
      ];
      values.forEach((v) => {
        const td = document.createElement('td');
        td.textContent = v;
        tr.appendChild(td);
      });
      body.appendChild(tr);
    });
  } catch (err) {
    if (handleAuthError(err)) return;
    showMessage(message, err.status === 404
        ? 'Route GET /players/{id}/history non disponible sur ladder-service (voir CLIENT-ROUTES.md).'
        : err.message);
  }
}