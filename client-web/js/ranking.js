if (requireAuth()) { initHeader(); }

const message = document.getElementById('message');
const body = document.getElementById('ranking-body');

loadRanking();

async function loadRanking() {
  try {
    const rows = await apiRequest(CONFIG.LADDER_SERVICE_URL, '/ladder?sort=wins&limit=50');
    body.innerHTML = '';
    rows.forEach((r) => {
      const tr = document.createElement('tr');
      [r.rank, r.username, r.wins ?? 0, r.gamesPlayed ?? 0, `${Math.round((r.ratio ?? 0) * 100)} %`].forEach((v) => {
        const td = document.createElement('td');
        td.textContent = v;
        tr.appendChild(td);
      });
      body.appendChild(tr);
    });
  } catch (err) {
    if (handleAuthError(err)) return;
    showMessage(message, err.status ? err.message : 'Impossible de charger le classement.');
  }
}