if (!getToken() || !getUser()) location.replace('login.html');

const message = document.getElementById('message');
const body = document.getElementById('ranking-body');

loadRanking();

// GET /ladder -> [{ username, points, wins, games }] (déjà trié par points)
async function loadRanking() {
  try {
    const rows = await apiRequest(CONFIG.LADDER_SERVICE_URL, '/ladder');
    body.innerHTML = '';
    rows.forEach((r, i) => {
      const tr = document.createElement('tr');
      [i + 1, r.username, r.points ?? 0, r.wins ?? 0, r.games ?? 0].forEach((v) => {
        const td = document.createElement('td');
        td.textContent = v;
        tr.appendChild(td);
      });
      body.appendChild(tr);
    });
  } catch (err) {
    if (err.status === 401 || err.status === 403) { clearSession(); location.replace('login.html'); return; }
    showMessage(message, err.status === 404
      ? 'Route GET /ladder non disponible sur ladder-service (voir CLIENT-ROUTES.md).'
      : err.message);
  }
}
