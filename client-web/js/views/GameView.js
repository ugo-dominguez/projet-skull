import { MessageView } from './MessageView.js';

const PHASES = {
  WAITING: 'En attente de joueurs',
  PLACING: 'Pose des disques',
  BIDDING: 'Enchères',
  CHALLENGE: 'Défi en cours',
  FINISHED: 'Partie terminée',
};

const $ = (id) => document.getElementById(id);
const glyph = (type) => (type === 'FLOWER' ? '🌸' : '💀');

export class GameView {
  constructor() {
    this.messages = new MessageView($('message'));
    this.skins = {};
    this.handlers = {};
  }

  setSkins(skins) { this.skins = skins; }

  bind(handlers) {
    this.handlers = handlers;
    $('place-flower').addEventListener('click', () => handlers.onPlace('FLOWER'));
    $('place-skull').addEventListener('click', () => handlers.onPlace('SKULL'));
    $('fold-btn').addEventListener('click', () => handlers.onFold());
    $('bid-btn').addEventListener('click', () => handlers.onBid(parseInt($('bid-value').value, 10)));
    $('leave-btn').addEventListener('click', () => handlers.onLeave());
  }

  render(state) {
    this.#renderStatus(state);
    this.#renderPlayers(state);
    this.#renderMe(state);
    this.renderControls(state);
  }

  renderCountdown(seconds) {
    const c = $('countdown');
    if (seconds == null) { c.textContent = ''; return; }
    const mm = Math.floor(seconds / 60);
    const ss = String(seconds % 60).padStart(2, '0');
    c.textContent = ` · délai : ${mm}:${ss}`;
  }

  setBusy() {
    ['place-flower', 'place-skull', 'bid-btn', 'fold-btn'].forEach((id) => { $(id).disabled = true; });
  }

  renderControls(s) {
    const a = s.actions || {};
    $('controls').hidden = s.status !== 'IN_PROGRESS';
    $('leave-btn').hidden = s.status === 'FINISHED';

    $('place-flower').disabled = !a.canPlaceFlower;
    $('place-skull').disabled = !a.canPlaceSkull;
    $('fold-btn').disabled = !a.canFold;
    $('bid-btn').disabled = !a.canBid;

    const bid = $('bid-value');
    bid.disabled = !a.canBid;
    if (a.canBid) {
      bid.min = a.minBid;
      bid.max = a.maxBid;
      const v = parseInt(bid.value, 10);
      if (document.activeElement !== bid && (isNaN(v) || v < a.minBid || v > a.maxBid)) bid.value = a.minBid;
    }

    let hint = "Ce n'est pas votre tour.";
    if (s.myTurn) {
      if (s.phase === 'PLACING') hint = 'Posez un disque face cachée. Quand tout le monde a posé, vous pouvez lancer une enchère.';
      else if (s.phase === 'BIDDING') hint = 'Surenchérissez ou retirez-vous de la manche.';
      else if (s.phase === 'CHALLENGE') {
        hint = a.mustRevealOwnFirst
          ? "Retournez d'abord toute votre pile (bouton sur votre carte)."
          : "Choisissez la pile d'un adversaire (bouton sur sa carte).";
      }
    }
    $('hint').textContent = hint;
  }

  showMessage(text, type = 'error') { this.messages.show(text, type); }
  hideMessage() { this.messages.hide(); }
  confirm(text) { return window.confirm(text); }
  askReportReason(username) { return window.prompt(`Pourquoi signaler ${username} ?`, 'Suspicion de triche'); }

  #renderStatus(s) {
    $('status-card').classList.toggle('my-turn', Boolean(s.myTurn));
    $('status-card').classList.toggle('finished', s.status === 'FINISHED');
    $('phase').textContent = PHASES[s.phase] + (s.roundNumber ? ` · manche ${s.roundNumber}` : '');

    let turn = '';
    if (s.status === 'IN_PROGRESS') turn = s.myTurn ? 'À vous de jouer' : `Tour de ${s.currentPlayer}`;
    if (s.status === 'WAITING') turn = "En attente d'autres joueurs…";
    $('turn-text').textContent = turn;

    let bid = '';
    if (s.phase === 'CHALLENGE') {
      const challenger = s.players.find((p) => p.seat === s.challengerSeat);
      bid = `Défi : ${challenger ? challenger.username : '?'} doit retourner ${s.targetBid} fleur(s) `
        + `(${s.revealedFlowers} déjà retournée(s)).`;
    } else if (s.currentBid != null) {
      bid = `Enchère actuelle : ${s.currentBid} par ${s.currentBidder}. Disques sur la table : ${s.discsOnTable}.`;
    } else if (s.status === 'IN_PROGRESS') {
      bid = `Disques sur la table : ${s.discsOnTable}.`;
    }
    $('bid-info').textContent = bid;

    let event = s.lastEvent || '';
    if (s.status === 'FINISHED') {
      const w = s.players.find((p) => p.seat === s.winnerSeat);
      event = (w ? `Vainqueur : ${w.username}. ` : 'Partie abandonnée. ') + event;
    }
    $('event').textContent = event;
  }

  #renderPlayers(s) {
    const box = $('players');
    box.innerHTML = '';
    const a = s.actions || {};

    s.players.forEach((p) => {
      const card = document.createElement('div');
      card.className = 'player-card'
        + (p.seat === s.mySeat ? ' me' : '')
        + (s.status === 'IN_PROGRESS' && p.seat === s.currentSeat ? ' current' : '')
        + (p.eliminated || p.left ? ' out' : '');

      const h = document.createElement('h3');
      h.textContent = p.username;
      if (p.seat === s.mySeat) h.appendChild(this.#badge('vous'));
      if (p.ai && !p.left) h.appendChild(this.#badge('IA'));
      if (p.left) h.appendChild(this.#badge('parti (IA)'));
      if (p.eliminated) h.appendChild(this.#badge('éliminé'));
      if (p.folded) h.appendChild(this.#badge('retiré'));
      card.appendChild(h);

      const meta = document.createElement('div');
      meta.className = 'game-meta';
      const stars = document.createElement('span');
      stars.className = 'score';
      stars.textContent = '★'.repeat(p.score) + '☆'.repeat(Math.max(0, 2 - p.score));
      meta.append(stars, ` · ${p.remainingDiscs} disque(s)`);

      const pile = document.createElement('div');
      pile.className = 'disc-row';
      p.revealed.forEach((t) => pile.appendChild(this.#disc(t, p.skinId, { small: true })));
      for (let i = 0; i < p.hidden; i++) pile.appendChild(this.#disc(null, null, { small: true, hidden: true }));
      card.appendChild(pile);

      const canReveal = a.canReveal && (a.mustRevealOwnFirst
        ? p.seat === s.mySeat
        : (a.revealTargets || []).includes(p.seat));
      if (canReveal) {
        const btn = document.createElement('button');
        btn.className = 'small';
        btn.textContent = p.seat === s.mySeat ? 'Retourner mon disque' : 'Retourner un disque ici';
        btn.addEventListener('click', () => this.handlers.onReveal(p.seat));
        card.appendChild(btn);
      }
      if (p.userId && !p.ai && p.seat !== s.mySeat) {
        const report = document.createElement('button');
        report.className = 'small secondary';
        report.textContent = 'Signaler';
        report.addEventListener('click', () => this.handlers.onReport(p));
        card.appendChild(report);
      }
      box.appendChild(card);
    });
  }

  #renderMe(s) {
    $('me').hidden = s.status === 'WAITING' || !s.me;
    if (!s.me) return;
    const mine = s.players.find((p) => p.seat === s.mySeat);
    const skinId = mine ? mine.skinId : null;

    const hand = $('hand');
    hand.innerHTML = '';
    for (let i = 0; i < s.me.handFlowers; i++) hand.appendChild(this.#disc('FLOWER', skinId));
    for (let i = 0; i < s.me.handSkulls; i++) hand.appendChild(this.#disc('SKULL', skinId));
    if (!s.me.handFlowers && !s.me.handSkulls) hand.textContent = 'Aucun disque en main.';

    const pile = $('my-pile');
    pile.innerHTML = '';
    s.me.pile.forEach((d) => pile.appendChild(this.#disc(d.type, skinId, { revealed: d.revealed })));
    if (!s.me.pile.length) pile.textContent = 'Pile vide.';
  }

  #badge(text) {
    const b = document.createElement('span');
    b.className = 'badge';
    b.textContent = text;
    return b;
  }

  #disc(type, skinId, opts = {}) {
    const d = document.createElement('span');
    d.className = 'disc' + (opts.small ? ' small' : '') + (opts.revealed ? ' revealed' : '');
    if (opts.hidden) {
      d.classList.add('hidden-disc');
      d.title = 'Disque caché';
      return d;
    }
    d.classList.add(type === 'FLOWER' ? 'flower' : 'skull');
    const skin = this.skins[skinId];
    const src = skin && (type === 'FLOWER' ? skin.flowerImage : skin.skullImage);
    if (src) {
      const img = document.createElement('img');
      img.src = src;
      img.alt = type === 'FLOWER' ? 'Fleur' : 'Crâne';
      img.addEventListener('error', () => img.replaceWith(document.createTextNode(glyph(type))));
      d.appendChild(img);
    } else {
      d.textContent = glyph(type);
    }
    return d;
  }
}
