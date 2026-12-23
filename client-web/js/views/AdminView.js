import { MessageView } from './MessageView.js';

export class AdminView {
  constructor() {
    this.messages = new MessageView(document.getElementById('message'));
    this.reportList = document.getElementById('report-list');
    this.emptyReports = document.getElementById('empty-reports');
    this.playerList = document.getElementById('player-list');
  }

  renderReports(reports, handlers) {
    this.reportList.innerHTML = '';
    this.emptyReports.hidden = reports.length > 0;
    reports.forEach((r) => this.reportList.appendChild(this.#row(
      `${r.reportedName} signalé par ${r.reporterName}`,
      `${new Date(r.date).toLocaleString('fr-FR')} · ${r.reason}`,
      [
        { label: 'Bannir', danger: true, run: () => handlers.onBan(r) },
        { label: 'Sans suite', secondary: true, run: () => handlers.onDismiss(r) },
      ])));
  }

  renderPlayers(players, handlers) {
    this.playerList.innerHTML = '';
    players.forEach((p) => {
      let buttons = [];
      if (!p.admin) {
        buttons = p.banned
          ? [{ label: 'Débannir', success: true, run: () => handlers.onUnban(p) }]
          : [{ label: 'Bannir', danger: true, run: () => handlers.onBan(p) }];
      }
      this.playerList.appendChild(this.#row(
        p.username + (p.admin ? ' (admin)' : '') + (p.banned ? ' · BANNI' : ''),
        p.email, buttons, p.banned ? 'banned' : ''));
    });
  }

  showMessage(text, type = 'error') { this.messages.show(text, type); }
  confirm(text) { return window.confirm(text); }

  #row(titleText, metaText, buttons, extraClass = '') {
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
      btn.addEventListener('click', async () => {
        btn.disabled = (await b.run()) !== false;
      });
      actions.appendChild(btn);
    });

    li.append(info, actions);
    return li;
  }
}
