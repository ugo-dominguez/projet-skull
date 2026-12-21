const GAME_ID = new URLSearchParams(location.search).get('id');
const POLL_MS = 1500;
const PHASES = {
    WAITING: 'En attente de joueurs',
    PLACING: 'Pose des disques',
    BIDDING: 'Enchères',
    CHALLENGE: 'Défi en cours',
    FINISHED: 'Partie terminée',
};

const $ = (id) => document.getElementById(id);
const message = $('message');

let skins = {};
let state = null;
let lastKey = null;
let deadline = null;
let busy = false;
let pollTimer = null;

function glyph(type) { return type === 'FLOWER' ? '🌸' : '💀'; }

function discEl(type, skinId, opts = {}) {
    const d = document.createElement('span');
    d.className = 'disc' + (opts.small ? ' small' : '') + (opts.revealed ? ' revealed' : '');
    if (opts.hidden) {
        d.classList.add('hidden-disc');
        d.title = 'Disque caché';
        return d;
    }
    d.classList.add(type === 'FLOWER' ? 'flower' : 'skull');
    const skin = skins[skinId];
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

async function loadSkins() {
    try {
        const list = await apiRequest(CONFIG.MARKET_SERVICE_URL, '/skins');
        list.forEach((s) => { skins[s.id] = s; });
    } catch (err) { }
}

function renderStatus(s) {
    $('status-card').classList.toggle('my-turn', Boolean(s.myTurn));
    $('status-card').classList.toggle('finished', s.status === 'FINISHED');
    $('phase').textContent = PHASES[s.phase] + (s.roundNumber ? ` · manche ${s.roundNumber}` : '');

    let turn = '';
    if (s.status === 'IN_PROGRESS') turn = s.myTurn ? "À vous de jouer" : `Tour de ${s.currentPlayer}`;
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

function badge(text) {
    const b = document.createElement('span');
    b.className = 'badge';
    b.textContent = text;
    return b;
}

function renderPlayers(s) {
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
        if (p.seat === s.mySeat) h.appendChild(badge('vous'));
        if (p.ai && !p.left) h.appendChild(badge('IA'));
        if (p.left) h.appendChild(badge('parti (IA)'));
        if (p.eliminated) h.appendChild(badge('éliminé'));
        if (p.folded) h.appendChild(badge('retiré'));
        card.appendChild(h);

        const meta = document.createElement('div');
        meta.className = 'game-meta';
        meta.innerHTML = '';
        const stars = document.createElement('span');
        stars.className = 'score';
        stars.textContent = '★'.repeat(p.score) + '☆'.repeat(Math.max(0, 2 - p.score));
        meta.append(stars, ` · ${p.remainingDiscs} disque(s)`);

        const pile = document.createElement('div');
        pile.className = 'disc-row';
        p.revealed.forEach((t) => pile.appendChild(discEl(t, p.skinId, { small: true })));
        for (let i = 0; i < p.hidden; i++) pile.appendChild(discEl(null, null, { small: true, hidden: true }));
        card.appendChild(pile);

        const canReveal = a.canReveal && (a.mustRevealOwnFirst
            ? p.seat === s.mySeat
            : (a.revealTargets || []).includes(p.seat));
        if (canReveal) {
            const btn = document.createElement('button');
            btn.className = 'small';
            btn.textContent = p.seat === s.mySeat ? 'Retourner mon disque' : 'Retourner un disque ici';
            btn.addEventListener('click', () => act('reveal', { targetSeat: p.seat }));
            card.appendChild(btn);
        }
        if (p.userId && !p.ai && p.seat !== s.mySeat) {
            const report = document.createElement('button');
            report.className = 'small secondary';
            report.textContent = 'Signaler';
            report.addEventListener('click', () => reportPlayer(p));
            card.appendChild(report);
        }
        box.appendChild(card);
    });
}

function renderMe(s) {
    $('me').hidden = s.status === 'WAITING' || !s.me;
    if (!s.me) return;
    const mine = s.players.find((p) => p.seat === s.mySeat);
    const skinId = mine ? mine.skinId : null;

    const hand = $('hand');
    hand.innerHTML = '';
    for (let i = 0; i < s.me.handFlowers; i++) hand.appendChild(discEl('FLOWER', skinId));
    for (let i = 0; i < s.me.handSkulls; i++) hand.appendChild(discEl('SKULL', skinId));
    if (!s.me.handFlowers && !s.me.handSkulls) hand.textContent = 'Aucun disque en main.';

    const pile = $('my-pile');
    pile.innerHTML = '';
    s.me.pile.forEach((d) => pile.appendChild(discEl(d.type, skinId, { revealed: d.revealed })));
    if (!s.me.pile.length) pile.textContent = 'Pile vide.';
}

function renderControls(s) {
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

    let hint = 'Ce n\'est pas votre tour.';
    if (s.myTurn) {
        if (s.phase === 'PLACING') hint = 'Posez un disque face cachée. Quand tout le monde a posé, vous pouvez lancer une enchère.';
        else if (s.phase === 'BIDDING') hint = 'Surenchérissez ou retirez-vous de la manche.';
        else if (s.phase === 'CHALLENGE') {
            hint = a.mustRevealOwnFirst
                ? 'Retournez d\'abord toute votre pile (bouton sur votre carte).'
                : 'Choisissez la pile d\'un adversaire (bouton sur sa carte).';
        }
    }
    $('hint').textContent = hint;
}

function render(s) {
    renderStatus(s);
    renderPlayers(s);
    renderMe(s);
    renderControls(s);
}

function apply(s) {
    state = s;
    deadline = s.turnSecondsLeft == null ? null : Date.now() + s.turnSecondsLeft * 1000;
    const { turnSecondsLeft, ...stable } = s;
    const key = JSON.stringify(stable);
    if (key !== lastKey) {
        lastKey = key;
        render(s);
    }
    if (s.status === 'FINISHED' && pollTimer) {
        clearInterval(pollTimer);
        pollTimer = null;
    }
}

async function refresh() {
    if (busy || document.hidden) return;
    try {
        apply(await apiRequest(CONFIG.GAME_SERVICE_URL, `/games/${GAME_ID}/state`));
    } catch (err) {
        if (handleAuthError(err)) return;
        if (err.status === 404) { location.replace('dashboard.html'); return; }
        showMessage(message, err.status ? err.message : 'Serveur injoignable.');
    }
}

async function act(path, body) {
    busy = true;
    ['place-flower', 'place-skull', 'bid-btn', 'fold-btn'].forEach((id) => { $(id).disabled = true; });
    try {
        const s = await apiRequest(CONFIG.GAME_SERVICE_URL, `/games/${GAME_ID}/${path}`, {
            method: 'POST',
            body: JSON.stringify(body || {}),
        });
        message.hidden = true;
        apply(s);
    } catch (err) {
        if (handleAuthError(err)) return;
        showMessage(message, err.status ? err.message : 'Serveur injoignable.');
    } finally {
        busy = false;
    }
    if (state) renderControls(state);
}

async function leave() {
    const running = state && state.status === 'IN_PROGRESS';
    if (running && !confirm('Quitter la partie en cours ? Une IA vous remplacera et vous serez compté comme perdant.')) return;
    try {
        await apiRequest(CONFIG.GAME_SERVICE_URL, `/games/${GAME_ID}/leave`, { method: 'POST' });
        location.href = 'dashboard.html';
    } catch (err) {
        if (!handleAuthError(err)) showMessage(message, err.status ? err.message : 'Impossible de quitter.');
    }
}

function tick() {
    const c = $('countdown');
    if (!deadline || !state || state.status !== 'IN_PROGRESS') { c.textContent = ''; return; }
    const left = Math.max(0, Math.round((deadline - Date.now()) / 1000));
    const mm = Math.floor(left / 60);
    const ss = String(left % 60).padStart(2, '0');
    c.textContent = ` · délai : ${mm}:${ss}`;
}

async function start() {
    if (!GAME_ID) { location.replace('dashboard.html'); return; }

    $('place-flower').addEventListener('click', () => act('place', { type: 'FLOWER' }));
    $('place-skull').addEventListener('click', () => act('place', { type: 'SKULL' }));
    $('fold-btn').addEventListener('click', () => act('fold'));
    $('bid-btn').addEventListener('click', () => {
        const value = parseInt($('bid-value').value, 10);
        if (isNaN(value)) { showMessage(message, 'Saisissez une valeur d\'enchère.'); return; }
        act('bid', { value });
    });
    $('leave-btn').addEventListener('click', leave);

    await loadSkins();
    await refresh();
    pollTimer = setInterval(refresh, POLL_MS);
    setInterval(tick, 1000);
}

if (requireAuth()) {
    initHeader();
    start();
}
async function reportPlayer(p) {
    const reason = prompt(`Pourquoi signaler ${p.username} ?`, 'Suspicion de triche');
    if (reason === null) return; // annulé
    if (!reason.trim()) {
        showMessage(message, 'La raison du signalement est obligatoire.');
        return;
    }
    try {
        await apiRequest(CONFIG.PLAYER_SERVICE_URL, '/reports', {
            method: 'POST',
            body: JSON.stringify({ reportedId: p.userId, gameId: GAME_ID, reason: reason.trim() }),
        });
        showMessage(message, `${p.username} a été signalé. Merci, un administrateur va examiner le signalement.`, 'success');
    } catch (err) {
        showMessage(message, err.status ? err.message : 'Impossible d\'envoyer le signalement.');
    }
}