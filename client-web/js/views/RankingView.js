import { MessageView } from './MessageView.js';

export class RankingView {
  constructor() {
    this.messages = new MessageView(document.getElementById('message'));
    this.body = document.getElementById('ranking-body');
  }

  render(rows) {
    this.body.innerHTML = '';
    rows.forEach((r) => {
      const values = [
        r.rank,
        r.username,
        r.wins ?? 0,
        r.gamesPlayed ?? 0,
        `${Math.round((r.ratio ?? 0) * 100)} %`,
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
