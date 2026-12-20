<<<<<<< HEAD
if (!getToken() || !getUser()) location.replace('login.html');

const message = document.getElementById('message');
const skinsEl = document.getElementById('skins');
const purchaseEl = document.getElementById('purchase');
const purchaseForm = document.getElementById('purchase-form');
let pending = null; // { skin, challengeId }

document.getElementById('cancel-btn').addEventListener('click', closePurchase);
purchaseForm.addEventListener('submit', submitPurchase);

loadSkins();

// GET /skins (market-service) -> [{ id, name, price, owned }]
async function loadSkins() {
  try {
    const skins = await apiRequest(CONFIG.MARKET_SERVICE_URL, '/skins');
    skinsEl.innerHTML = '';
    skins.forEach((s) => {
      const div = document.createElement('div');
      div.className = 'skin' + (s.owned ? ' owned' : '');
      const title = document.createElement('strong');
      title.textContent = s.name;
      const btn = document.createElement('button');
      btn.className = 'small';
      btn.textContent = s.owned ? 'Possédée' : 'Acheter';
      btn.disabled = !!s.owned;
      btn.addEventListener('click', () => startPurchase(s));
      div.append(title, document.createElement('br'), btn);
      skinsEl.appendChild(div);
    });
  } catch (err) {
    if (err.status === 401 || err.status === 403) { clearSession(); location.replace('login.html'); return; }
    showMessage(message, err.status === 404
      ? 'Route GET /skins non disponible sur market-service (voir CLIENT-ROUTES.md).'
      : err.message);
  }
}

// GET /skins/{id}/challenge -> { challengeId, expression }
async function startPurchase(skin) {
  try {
    const challenge = await apiRequest(CONFIG.MARKET_SERVICE_URL, `/skins/${skin.id}/challenge`);
    pending = { skin, challengeId: challenge.challengeId };
    document.getElementById('purchase-name').textContent = skin.name;
    document.getElementById('challenge-text').textContent = `Résolvez : ${challenge.expression}`;
    document.getElementById('answer').value = '';
    purchaseEl.hidden = false;
  } catch (err) {
    showMessage(message, err.message);
  }
}

// POST /skins/{id}/buy  body : { challengeId, answer }
async function submitPurchase(event) {
  event.preventDefault();
  if (!pending) return;
  const answer = parseInt(document.getElementById('answer').value, 10);
  try {
    await apiRequest(CONFIG.MARKET_SERVICE_URL, `/skins/${pending.skin.id}/buy`, {
      method: 'POST',
      body: JSON.stringify({ challengeId: pending.challengeId, answer }),
    });
    showMessage(message, `« ${pending.skin.name} » achetée.`, 'success');
    closePurchase();
    loadSkins();
  } catch (err) {
    showMessage(message, err.message);
  }
}

function closePurchase() {
  pending = null;
  purchaseEl.hidden = true;
}
=======
if (requireAuth()) { initHeader(); }
const gridEl = document.getElementById('skin-grid');
const emptyEl = document.getElementById('empty');
const message = document.getElementById('message');

document.getElementById('refresh-btn').addEventListener('click', loadSkins);


if (getUser().admin) {
  document.getElementById('admin-card').hidden = false;
  document.getElementById('create-form').addEventListener('submit', createSkin);
}



//  si le fichier n'existe pas encore, on affiche un emoji à la place
function tileImage(src, fallback, alt) {
  const img = document.createElement('img');
  img.src = src;
  img.alt = alt;
  img.onerror = () => {
    const div = document.createElement('div');
    div.className = 'tile-fallback';
    div.textContent = fallback;
    div.title = alt;
    img.replaceWith(div);
  };
  return img;
}

async function loadSkins() {
  message.hidden = true;
  try {
    // GET /skins : toutes les apparences ; GET /me/skins : celles du joueur (pour savoir laquelle est équipée)
    const [skins, mine] = await Promise.all([
      apiRequest(CONFIG.MARKET_SERVICE_URL, '/skins'),
      apiRequest(CONFIG.MARKET_SERVICE_URL, '/me/skins'),
    ]);
    const equippedId = (mine.find((s) => s.equipped) || {}).skinId;
    renderSkins(skins, equippedId);
  } catch (err) {
    if (!handleAuthError(err)) {
      showMessage(message, err.status ? err.message : 'Impossible de charger la marketplace.');
    }
  }
}

function renderSkins(skins, equippedId) {
  gridEl.innerHTML = '';
  emptyEl.hidden = skins.length > 0;

  skins.sort((a, b) => Number(b.unlocked) - Number(a.unlocked) || a.name.localeCompare(b.name));

  skins.forEach((skin) => {
    const card = document.createElement('div');
    card.className = 'skin-card';

    const tiles = document.createElement('div');
    tiles.className = 'skin-tiles';
    tiles.append(tileImage(skin.flowerImage, '🌸', 'Fleur ' + skin.name),
                 tileImage(skin.skullImage, '💀', 'Crâne ' + skin.name));

    const name = document.createElement('div');
    name.className = 'skin-name';
    name.textContent = skin.name + ' ';
    const badge = document.createElement('span');
    badge.className = 'badge ' + (skin.unlocked ? 'unlocked' : 'locked');
    badge.textContent = skin.unlocked ? 'Débloquée' : 'À acheter';
    name.appendChild(badge);

    const desc = document.createElement('div');
    desc.className = 'skin-desc';
    desc.textContent = skin.description || '';

    const zone = document.createElement('div');   // zone du calcul, remplie au clic sur Acheter
    const button = document.createElement('button');
    button.className = 'small';

    if (!skin.unlocked) {
      button.textContent = 'Acheter';
      button.addEventListener('click', () => askChallenge(skin, zone, button));
    } else if (skin.id === equippedId) {
      button.textContent = 'Équipée';
      button.disabled = true;
    } else {
      button.textContent = 'Équiper';
      button.classList.add('secondary');
      button.addEventListener('click', () => equipSkin(skin, button));
    }

    card.append(tiles, name, desc, button, zone);
    gridEl.appendChild(card);
  });
}


async function askChallenge(skin, zone, button) {
  button.disabled = true;
  try {
    const c = await apiRequest(CONFIG.MARKET_SERVICE_URL, `/skins/${skin.id}/challenge`, { method: 'POST' });
    showChallenge(skin, c, zone, button);
  } catch (err) {
    if (!handleAuthError(err)) {
      showMessage(message, err.status ? err.message : 'Impossible d\'obtenir un calcul.');
      button.disabled = false;
    }
  }
}

function showChallenge(skin, challenge, zone, button) {
  zone.innerHTML = '';
  zone.className = 'challenge';

  const label = document.createElement('div');
  label.className = 'skin-desc';
  label.textContent = 'Résolvez le calcul pour payer :';
  const question = document.createElement('div');
  question.className = 'question';
  question.textContent = challenge.question + ' = ?';
  const input = document.createElement('input');
  input.type = 'number';
  input.placeholder = 'Votre réponse';
  const validate = document.createElement('button');
  validate.className = 'small';
  validate.textContent = 'Valider';
  validate.addEventListener('click', () => purchase(skin, challenge, input, zone, button, validate));
  input.addEventListener('keydown', (e) => { if (e.key === 'Enter') validate.click(); });

  zone.append(label, question, input, validate);
  input.focus();
}


async function purchase(skin, challenge, input, zone, button, validate) {
  const answer = parseInt(input.value, 10);
  if (Number.isNaN(answer)) {
    showMessage(message, 'Entrez un nombre.');
    return;
  }
  validate.disabled = true;
  try {
    await apiRequest(CONFIG.MARKET_SERVICE_URL, `/skins/${skin.id}/purchase`, {
      method: 'POST',
      body: JSON.stringify({ challengeId: challenge.challengeId, answer }),
    });
    showMessage(message, `Bonne réponse ! L'apparence ${skin.name} est débloquée pour tous les joueurs.`, 'success');
    loadSkins();
  } catch (err) {
    if (!handleAuthError(err)) {
      // Un calcul ne sert qu'une fois : en cas d'erreur, il faut en redemander un
      showMessage(message, (err.status ? err.message : 'Achat impossible.') + ' Cliquez sur « Acheter » pour un nouveau calcul.');
      zone.innerHTML = '';
      zone.className = '';
      button.disabled = false;
    }
  }
}

async function equipSkin(skin, button) {
  button.disabled = true;
  try {
    await apiRequest(CONFIG.MARKET_SERVICE_URL, `/me/skins/${skin.id}/equip`, { method: 'PUT' });
    showMessage(message, `Apparence ${skin.name} équipée.`, 'success');
    loadSkins();
  } catch (err) {
    if (!handleAuthError(err)) {
      showMessage(message, err.status ? err.message : 'Impossible d\'équiper cette apparence.');
      button.disabled = false;
    }
  }
}

async function createSkin(event) {
  event.preventDefault();
  const body = {
    name: document.getElementById('skin-name').value.trim(),
    description: document.getElementById('skin-desc').value.trim(),
    flowerImage: document.getElementById('skin-flower').value.trim(),
    skullImage: document.getElementById('skin-skull').value.trim(),
  };
  try {
    await apiRequest(CONFIG.MARKET_SERVICE_URL, '/skins', { method: 'POST', body: JSON.stringify(body) });
    showMessage(message, `Apparence ${body.name} créée.`, 'success');
    event.target.reset();
    loadSkins();
  } catch (err) {
    if (!handleAuthError(err)) {
      showMessage(message, err.status ? err.message : 'Impossible de créer l\'apparence.');
    }
  }
}

loadSkins();
>>>>>>> origin/develop
