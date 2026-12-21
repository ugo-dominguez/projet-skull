if (!getToken() || !getUser()) location.replace('login.html');

const gameId = new URLSearchParams(location.search).get('id');
const message = document.getElementById('message');
const playBtn = document.getElementById('play-btn');
const challengeBtn = document.getElementById('challenge-btn');
let selectedCard = null;
let timer = null;

playBtn.addEventListener('click', () => sendAction({ type: 'PLAY', card: selectedCard }));
challengeBtn.addEventListener('click', () => sendAction({ type: 'CHALLENGE' }));

if (!gameId) {
  showMessage(message, 'Aucune partie sélectionnée. Revenez au tableau de bord.');
} else {
  refresh();
  timer = setInterval(refresh, 2000);
}

// GET /games/{id} -> { id, status, currentPlayer, players: [{ username, ai, left, cardsInPlay }], hand: [...] }
async function refresh() {
  try {
    const state = await apiRequest(CONFIG.GAME_SERVICE_URL, `/games/${gameId}`);
    render(state);
  } catch (err) {
    if (err.status === 401 || err.status === 403) {
      clearSession();
      location.replace('login.html');
      return;
    }
    if (err.status === 404) clearInterval(timer);
    showMessage(message, err.status === 404
      ? 'Route GET /games/{id} non disponible sur game-service (voir CLIENT-ROUTES.md).'
      : err.message);
  }
}

function render(state) {
  const me = getUser();
  document.getElementById('title').textContent = `Partie ${state.id.slice(0, 8)}`;
  document.getElementById('status').textContent = `Statut : ${state.status} · Tour de : ${state.currentPlayer || '-'}`;

  const seats = document.getElementById('seats');
  seats.innerHTML = '';
  state.players.filter((p) => !p.left).forEach((p) => {
    const div = document.createElement('div');
    div.className = 'seat' + (p.username === state.currentPlayer ? ' current' : '');
    div.textContent = `${p.username}${p.ai ? ' (IA)' : ''} · ${p.cardsInPlay ?? 0} carte(s) posée(s)`;
    seats.appendChild(div);
  });

  const hand = document.getElementById('hand');
  hand.innerHTML = '';
  (state.hand || []).forEach((card) => {
    const b = document.createElement('button');
    b.className = 'card-pill' + (selectedCard === card ? ' selected' : '');
    b.textContent = card;
    b.addEventListener('click', () => { selectedCard = card; render(state); });
    hand.appendChild(b);
  });

  const myTurn = state.currentPlayer === me.username && state.status === 'IN_PROGRESS';
  playBtn.disabled = !myTurn || !selectedCard;
  challengeBtn.disabled = !myTurn;
}

// POST /games/{id}/actions  body : { type: 'PLAY' | 'CHALLENGE', card? }
async function sendAction(body) {
  try {
    await apiRequest(CONFIG.GAME_SERVICE_URL, `/games/${gameId}/actions`, {
      method: 'POST',
      body: JSON.stringify(body),
    });
    selectedCard = null;
    showMessage(message, 'Action envoyée.', 'success');
    refresh();
  } catch (err) {
    showMessage(message, err.message);
  }
}
