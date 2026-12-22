const MIN_PLAYERS = 3;
const MAX_PLAYERS = 6;
const STATUS = { WAITING: 'En attente', IN_PROGRESS: 'En cours', FINISHED: 'Terminée' };

const message = document.getElementById('message');
const openList = document.getElementById('game-list');
const openEmpty = document.getElementById('empty');
const myList = document.getElementById('my-list');
const myEmpty = document.getElementById('my-empty');
let ownedSkins = [];

function pickSkin() {
  const v = document.getElementById('skin').value;
  if (v === 'random') {
    return ownedSkins.length
        ? ownedSkins[Math.floor(Math.random() * ownedSkins.length)].skinId
        : null;
  }
  return v || null;
}

async function loadSkins() {
  try {
    ownedSkins = await apiRequest(CONFIG.MARKET_SERVICE_URL, '/me/skins');
  } catch (err) {
    if (handleAuthError(err)) return;
    ownedSkins = [];
  }
  const select = document.getElementById('skin');
  ownedSkins.forEach((s) => {
    const o = document.createElement('option');
    o.value = s.skinId;
    o.textContent = s.name;
    select.appendChild(o);
  });
}

function gameRow(game, buttons) {
  const li = document.createElement('li');
  li.className = 'game-item';

  const info = document.createElement('div');
  info.className = 'item-info';
  const title = document.createElement('strong');
  title.textContent = `Partie ${game.id.slice(0, 8)}`;
  const meta = document.createElement('div');
  meta.className = 'game-meta';
  meta.textContent = `${game.humansJoined}/${game.humanSlots} joueurs humains · ${game.aiCount} IA · ${STATUS[game.status] || game.status}`;
  info.append(title, meta);

  const actions = document.createElement('div');
  actions.className = 'item-actions';
  buttons.forEach((b) => {
    const btn = document.createElement('button');
    btn.className = 'small' + (b.secondary ? ' secondary' : '');
    btn.textContent = b.label;
    btn.addEventListener('click', () => b.run(btn));
    actions.appendChild(btn);
  });

  li.append(info, actions);
  return li;
}

function render(open, mine) {
  const mineIds = new Set(mine.map((g) => g.id));
  const joinable = open.filter((g) => !mineIds.has(g.id) && g.humansJoined < g.humanSlots);

  myList.innerHTML = '';
  myEmpty.hidden = mine.length > 0;
  mine.forEach((g) => myList.appendChild(gameRow(g, [
    { label: 'Ouvrir', run: () => { location.href = `game.html?id=${g.id}`; } },
    { label: 'Quitter', secondary: true, run: (b) => leaveGame(g, b) },
  ])));

  openList.innerHTML = '';
  openEmpty.hidden = joinable.length > 0;
  joinable.forEach((g) => openList.appendChild(gameRow(g, [
    { label: 'Rejoindre', run: (b) => joinGame(g.id, b) },
  ])));
}

async function loadGames() {
  try {
    const [open, mine] = await Promise.all([
      apiRequest(CONFIG.GAME_SERVICE_URL, '/games'),
      apiRequest(CONFIG.GAME_SERVICE_URL, '/games/mine'),
    ]);
    render(open, mine);
  } catch (err) {
    if (!handleAuthError(err)) {
      showMessage(message, err.status ? err.message : 'Impossible de charger les parties.');
    }
  }
}

async function createGame(event) {
  event.preventDefault();
  const maxPlayers = parseInt(document.getElementById('max-players').value, 10);
  const aiCount = parseInt(document.getElementById('ai-count').value, 10);

  if (maxPlayers < MIN_PLAYERS || maxPlayers > MAX_PLAYERS) {
    showMessage(message, `Le nombre de joueurs doit être entre ${MIN_PLAYERS} et ${MAX_PLAYERS}.`);
    return;
  }
  if (aiCount < 0 || aiCount >= maxPlayers) {
    showMessage(message, "Le nombre d'IA doit être positif et inférieur au nombre de joueurs.");
    return;
  }

  try {
    const game = await apiRequest(CONFIG.GAME_SERVICE_URL, '/games', {
      method: 'POST',
      body: JSON.stringify({ maxPlayers, aiCount, skinId: pickSkin() }),
    });
    location.href = `game.html?id=${game.id}`;
  } catch (err) {
    if (!handleAuthError(err)) {
      showMessage(message, err.status ? err.message : 'Impossible de créer la partie.');
    }
  }
}

async function joinGame(gameId, button) {
  button.disabled = true;
  try {
    await apiRequest(CONFIG.GAME_SERVICE_URL, `/games/${gameId}/join`, {
      method: 'POST',
      body: JSON.stringify({ skinId: pickSkin() }),
    });
    location.href = `game.html?id=${gameId}`;
  } catch (err) {
    if (!handleAuthError(err)) {
      showMessage(message, err.status ? err.message : 'Impossible de rejoindre la partie.');
      button.disabled = false;
    }
  }
}

async function leaveGame(game, button) {
  if (game.status === 'IN_PROGRESS' &&
      !confirm('Quitter une partie en cours ? Une IA vous remplacera et vous serez compté comme perdant.')) return;
  button.disabled = true;
  try {
    await apiRequest(CONFIG.GAME_SERVICE_URL, `/games/${game.id}/leave`, { method: 'POST' });
    showMessage(message, 'Vous avez quitté la partie.', 'success');
    loadGames();
  } catch (err) {
    if (!handleAuthError(err)) {
      showMessage(message, err.status ? err.message : 'Impossible de quitter la partie.');
      button.disabled = false;
    }
  }
}

async function init() {
  document.getElementById('create-form').addEventListener('submit', createGame);
  document.getElementById('refresh-btn').addEventListener('click', loadGames);
  await loadSkins();
  loadGames();
  setInterval(loadGames, 5000);
}

if (requireAuth()) {
  initHeader();
  init();
}