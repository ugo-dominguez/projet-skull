import { MessageView } from './MessageView.js';

const RESULT_LABELS = { WIN: 'Victoire', LEFT: 'Abandon', LOSS: 'Défaite' };

export class HistoryView {
  constructor() {
    this.messages = new MessageView(document.getElementById('message'));
    this.body = document.getElementById('history-body');
    this.emptyEl = document.getElementById('empty');
  }

  render(rows) {
    this.body.innerHTML = '';
    this.emptyEl.hidden = rows.length > 0;
    rows.forEach((r) => {
      const values = [
        r.gameId ? r.gameId.slice(0, 8) : '-',
        r.finishedAt ? new Date(r.finishedAt).toLocaleString('fr-FR') : '-',
        `${r.position} / ${r.totalPlayers}`,
        r.score,
        RESULT_LABELS[r.result] || '-',
      ];
      const tr = document.createElement('tr');
      values.forEach((v) => {
        const td = document.createElement('td');
        td.textContent = v;
        tr.appendChild(td);
      });
      this.body.appendChild(tr);
    });
  }

  showMessage(text, type = 'error') { this.messages.show(text, type); }
}
