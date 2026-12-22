if (requireAuth()) { initHeader(); }

const message = document.getElementById('message');
const body = document.getElementById('history-body');
const emptyEl = document.getElementById('empty');

loadHistory();

async function loadHistory() {
  try {
    const games = await apiRequest(CONFIG.LADDER_SERVICE_URL, '/me/history');
    const me = getUser();
    body.innerHTML = '';
    emptyEl.hidden = games.length > 0;

    games.forEach((g) => {
      const mine = g.players.find((p) => p.userId === me.id);
      if (!mine) return;

      const position = mine.winner ? 1 : 1 + g.players.filter((p) => p.score > mine.score).length;
      const result = mine.winner ? 'Victoire' : (mine.hasLeft ? 'Abandon' : 'Défaite');

      const values = [
        g.gameId ? g.gameId.slice(0, 8) : '-',
        g.finishedAt ? new Date(g.finishedAt).toLocaleString('fr-FR') : '-',
        `${position} / ${g.players.length}`,
        mine.score,
        result,
      ];
      const tr = document.createElement('tr');
      values.forEach((v) => {
        const td = document.createElement('td');
        td.textContent = v;
        tr.appendChild(td);
      });
      body.appendChild(tr);
    });
  } catch (err) {
    if (handleAuthError(err)) return;
    showMessage(message, err.status ? err.message : 'Impossible de charger l\'historique.');
  }
}