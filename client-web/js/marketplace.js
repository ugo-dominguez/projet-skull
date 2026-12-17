if (!getToken() || !getUser()) location.replace('login.html');

const gridEl = document.getElementById('skin-grid');
const emptyEl = document.getElementById('empty');
const message = document.getElementById('message');

document.getElementById('logout-btn').addEventListener('click', logout);
document.getElementById('refresh-btn').addEventListener('click', loadSkins);

// Le formulaire de création n'est affiché qu'aux admins (le serveur vérifie aussi le rôle)
if (getUser().admin) {
  document.getElementById('admin-card').hidden = false;
  document.getElementById('create-form').addEventListener('submit', createSkin);
}

function logout() {
  clearSession();
  location.replace('login.html');
}

function handleAuthError(err) {
  if (err.status === 401) {
    logout();
    return true;
  }
  return false;
}

// Image de la tuile ; si le fichier n'existe pas encore, on affiche un emoji à la place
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

  // Apparences débloquées en premier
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

// Achat, étape 1 : demander un calcul au serveur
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

// Achat, étape 2 : envoyer la réponse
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
