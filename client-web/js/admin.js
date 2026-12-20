<<<<<<< HEAD
if (!getToken() || !getUser()) location.replace('login.html');

const message = document.getElementById('message');
const reportsBody = document.getElementById('reports-body');

document.getElementById('skin-form').addEventListener('submit', createSkin);

loadReports();

// GET /admin/reports (player-service) -> [{ id, reportedUserId, reportedUsername, reportedBy, reason }]
async function loadReports() {
  try {
    const reports = await apiRequest(CONFIG.PLAYER_SERVICE_URL, '/admin/reports');
    reportsBody.innerHTML = '';
    document.getElementById('reports-empty').hidden = reports.length > 0;
    reports.forEach((r) => {
      const tr = document.createElement('tr');
      [r.reportedUsername, r.reportedBy, r.reason].forEach((v) => {
        const td = document.createElement('td');
        td.textContent = v ?? '-';
        tr.appendChild(td);
      });
      const td = document.createElement('td');
      const btn = document.createElement('button');
      btn.className = 'small';
      btn.textContent = 'Bannir';
      btn.addEventListener('click', () => banPlayer(r.reportedUserId, btn));
      td.appendChild(btn);
      tr.appendChild(td);
      reportsBody.appendChild(tr);
    });
  } catch (err) {
    if (err.status === 401 || err.status === 403) {
      showMessage(message, 'Accès réservé aux administrateurs.');
      return;
    }
    showMessage(message, err.status === 404
      ? 'Route GET /admin/reports non disponible sur player-service (voir CLIENT-ROUTES.md).'
      : err.message);
  }
}

// POST /admin/players/{id}/ban -> 204
async function banPlayer(userId, button) {
  button.disabled = true;
  try {
    await apiRequest(CONFIG.PLAYER_SERVICE_URL, `/admin/players/${userId}/ban`, { method: 'POST' });
    showMessage(message, 'Joueur banni.', 'success');
    loadReports();
  } catch (err) {
    showMessage(message, err.message);
    button.disabled = false;
  }
}

// POST /skins (market-service) body : { name, price }
async function createSkin(event) {
  event.preventDefault();
  try {
    await apiRequest(CONFIG.MARKET_SERVICE_URL, '/skins', {
      method: 'POST',
      body: JSON.stringify({
        name: document.getElementById('skin-name').value,
        price: parseInt(document.getElementById('skin-price').value, 10),
      }),
    });
    showMessage(message, 'Apparence créée.', 'success');
    event.target.reset();
  } catch (err) {
    showMessage(message, err.message);
  }
}
=======
if (requireAdmin()) {
    initHeader();
    loadAll();
}

const message = document.getElementById('message');

function loadAll() { loadReports(); loadPlayers(); }

function row(titleText, metaText, buttons, extraClass = '') {
    const li = document.createElement('li');
    li.className = 'game-item' + (extraClass ? ' ' + extraClass : '');
    const info = document.createElement('div');
    info.className = 'item-info';
    const t = document.createElement('strong');
    t.textContent = titleText;
    const m = document.createElement('div');
    m.className = 'game-meta';
    m.textContent = metaText;
    info.append(t, m);
    const actions = document.createElement('div');
    actions.className = 'item-actions';
    buttons.forEach((b) => {
        const btn = document.createElement('button');
        btn.className = 'small'
            + (b.secondary ? ' secondary' : '')
            + (b.danger ? ' danger' : '')
            + (b.success ? ' success' : '');
        btn.textContent = b.label;
        btn.addEventListener('click', () => b.run(btn));
        actions.appendChild(btn);
    });
    li.append(info, actions);
    return li;
}

async function call(path, okText, button) {
    if (button) button.disabled = true;
    try {
        await apiRequest(CONFIG.PLAYER_SERVICE_URL, path, { method: 'PUT' });
        showMessage(message, okText, 'success');
        loadAll();
    } catch (err) {
        if (!handleAuthError(err)) {
            showMessage(message, err.status ? err.message : 'Action impossible.');
            if (button) button.disabled = false;
        }
    }
}

async function loadReports() {
    const list = document.getElementById('report-list');
    try {
        const reports = await apiRequest(CONFIG.PLAYER_SERVICE_URL, '/reports');
        list.innerHTML = '';
        document.getElementById('empty-reports').hidden = reports.length > 0;
        reports.forEach((r) => list.appendChild(row(
            `${r.reportedName} signalé par ${r.reporterName}`,
            `${new Date(r.date).toLocaleString('fr-FR')} · ${r.reason}`,
            [
                { label: 'Bannir', danger: true,
                    run: (b) => confirm('Bannir ce joueur ?') && call(`/reports/${r.id}/ban`, 'Joueur banni.', b) },
                { label: 'Sans suite', secondary: true,
                    run: (b) => call(`/reports/${r.id}/dismiss`, 'Signalement classé.', b) },
            ])));
    } catch (err) {
        if (!handleAuthError(err)) showMessage(message, 'Impossible de charger les signalements.');
    }
}

async function loadPlayers() {
    const list = document.getElementById('player-list');
    try {
        const players = await apiRequest(CONFIG.PLAYER_SERVICE_URL, '/players');
        list.innerHTML = '';
        players.forEach((p) => {
            let buttons = [];
            if (!p.admin) {
                buttons = p.banned
                    ? [{ label: 'Débannir', success: true,
                        run: (b) => call(`/players/${p.id}/unban`, 'Joueur débanni.', b) }]
                    : [{ label: 'Bannir', danger: true,
                        run: (b) => confirm(`Bannir ${p.username} ?`) && call(`/players/${p.id}/ban`, 'Joueur banni.', b) }];
            }
            list.appendChild(row(
                p.username + (p.admin ? ' (admin)' : '') + (p.banned ? ' · BANNI' : ''),
                p.email, buttons, p.banned ? 'banned' : ''));
        });
    } catch (err) {
        if (!handleAuthError(err)) showMessage(message, 'Impossible de charger les joueurs.');
    }
}
>>>>>>> origin/develop
