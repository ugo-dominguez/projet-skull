import { MessageView } from './MessageView.js';

export class MarketplaceView {
  constructor() {
    this.messages = new MessageView(document.getElementById('message'));
    this.grid = document.getElementById('skin-grid');
    this.emptyEl = document.getElementById('empty');
    this.cards = new Map();
  }

  bindRefresh(handler) {
    document.getElementById('refresh-btn').addEventListener('click', handler);
  }

  enableAdminForm(handler) {
    document.getElementById('admin-card').hidden = false;
    document.getElementById('create-form').addEventListener('submit', (event) => {
      event.preventDefault();
      handler({
        name: document.getElementById('skin-name').value.trim(),
        description: document.getElementById('skin-desc').value.trim(),
        flowerImage: document.getElementById('skin-flower').value.trim(),
        skullImage: document.getElementById('skin-skull').value.trim(),
      });
    });
  }

  resetCreateForm() {
    document.getElementById('create-form').reset();
  }

  renderSkins({ skins, equippedId }, handlers) {
    this.grid.innerHTML = '';
    this.cards.clear();
    this.emptyEl.hidden = skins.length > 0;

    skins.forEach((skin) => {
      const card = document.createElement('div');
      card.className = 'skin-card';

      const tiles = document.createElement('div');
      tiles.className = 'skin-tiles';
      tiles.append(
        this.#tileImage(skin.flowerImage, '🌸', 'Fleur ' + skin.name),
        this.#tileImage(skin.skullImage, '💀', 'Crâne ' + skin.name));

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

      const zone = document.createElement('div');
      const button = document.createElement('button');
      button.className = 'small';

      if (!skin.unlocked) {
        button.textContent = 'Acheter';
        this.#onClick(button, () => handlers.onBuy(skin));
      } else if (skin.id === equippedId) {
        button.textContent = 'Équipée';
        button.disabled = true;
      } else {
        button.textContent = 'Équiper';
        button.classList.add('secondary');
        this.#onClick(button, () => handlers.onEquip(skin));
      }

      card.append(tiles, name, desc, button, zone);
      this.grid.appendChild(card);
      this.cards.set(skin.id, { zone, button });
    });
  }

  showChallenge(skinId, challenge, onSubmit) {
    const { zone } = this.cards.get(skinId);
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
    validate.addEventListener('click', async () => {
      validate.disabled = true;
      if ((await onSubmit(parseInt(input.value, 10))) === false) validate.disabled = false;
    });
    input.addEventListener('keydown', (e) => { if (e.key === 'Enter') validate.click(); });

    zone.append(label, question, input, validate);
    input.focus();
  }

  resetChallenge(skinId) {
    const card = this.cards.get(skinId);
    if (!card) return;
    card.zone.innerHTML = '';
    card.zone.className = '';
    card.button.disabled = false;
  }

  showMessage(text, type = 'error') { this.messages.show(text, type); }
  hideMessage() { this.messages.hide(); }

  #onClick(button, run) {
    button.addEventListener('click', async () => {
      button.disabled = true;
      if ((await run()) === false) button.disabled = false;
    });
  }

  #tileImage(src, fallback, alt) {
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
}
