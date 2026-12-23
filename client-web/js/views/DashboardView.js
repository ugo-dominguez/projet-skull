import { MessageView } from './MessageView.js';

const STATUS_LABELS = { WAITING: 'En attente', IN_PROGRESS: 'En cours', FINISHED: 'Terminée' };

export class DashboardView {
  constructor() {
    this.messages = new MessageView(document.getElementById('message'));
    this.openList = document.getElementById('game-list');
    this.openEmpty = document.getElementById('empty');
    this.myList = document.getElementById('my-list');
    this.myEmpty = document.getElementById('my-empty');
    this.skinSelect = document.getElementById('skin');
  }

  bindCreate(handler) {
    document.getElementById('create-form').addEventListener('submit', (event) => {
      event.preventDefault();
      handler({
        maxPlayers: parseInt(document.getElementById('max-players').value, 10),
        aiCount: parseInt(document.getElementById('ai-count').value, 10),
        skinChoice: this.skinSelect.value,
      });
    });
  }

  bindRefresh(handler) {
    document.getElementById('refresh-btn').addEventListener('click', handler);
  }

  getSkinChoice() { return this.skinSelect.value; }

  renderSkinOptions(skins) {
    skins.forEach((s) => {
      const option = document.createElement('option');
      option.value = s.skinId;
      option.textContent = s.name;
      this.skinSelect.appendChild(option);
    });
  }

  renderLobby({ mine, joinable }, handlers) {
    this.myList.innerHTML = '';
    this.myEmpty.hidden = mine.length > 0;
    mine.forEach((g) => this.myList.appendChild(this.#gameRow(g, [
      { label: 'Ouvrir', run: () => { handlers.onOpen(g); } },
      { label: 'Quitter', secondary: true, run: () => handlers.onLeave(g) },
    ])));

    this.openList.innerHTML = '';
    this.openEmpty.hidden = joinable.length > 0;
    joinable.forEach((g) => this.openList.appendChild(this.#gameRow(g, [
      { label: 'Rejoindre', run: () => handlers.onJoin(g) },
    ])));
  }

  showMessage(text, type = 'error') { this.messages.show(text, type); }
  hideMessage() { this.messages.hide(); }
  confirm(text) { return window.confirm(text); }

  #gameRow(game, buttons) {
    const li = document.createElement('li');
    li.className = 'game-item';

    const info = document.createElement('div');
    info.className = 'item-info';
    const title = document.createElement('strong');
    title.textContent = `Partie ${game.id.slice(0, 8)}`;
    const meta = document.createElement('div');
    meta.className = 'game-meta';
    meta.textContent = `${game.humansJoined}/${game.humanSlots} joueurs humains · ${game.aiCount} IA · `
      + (STATUS_LABELS[game.status] || game.status);
    info.append(title, meta);

    const actions = document.createElement('div');
    actions.className = 'item-actions';
    buttons.forEach((b) => {
      const btn = document.createElement('button');
      btn.className = 'small' + (b.secondary ? ' secondary' : '');
      btn.textContent = b.label;
      btn.addEventListener('click', async () => {
        btn.disabled = (await b.run()) !== false;
      });
      actions.appendChild(btn);
    });

    li.append(info, actions);
    return li;
  }
}
