if (!getToken() || !getUser()) location.replace('login.html');

const message = document.getElementById('message');
const body = document.getElementById('history-body');
const emptyEl = document.getElementById('empty');

loadHistory();

async function loadHistory() {
  try {
    const parties = await apiRequest(CONFIG.LADDER_SERVICE_URL, '/me/history');
    body.innerHTML = '';
    emptyEl.hidden = parties.length > 0;

    parties.forEach((partie) => {
      const moi = partie.players.find((joueur) => joueur.userId === getUser().id);

      const ligne = body.insertRow();
      ligne.insertCell().textContent = partie.gameId.slice(0, 8);
      ligne.insertCell().textContent = new Date(partie.finishedAt).toLocaleString('fr-FR');
      ligne.insertCell().textContent = moi.score;
      ligne.insertCell().textContent = moi.winner ? 'Victoire' : 'Défaite';

      const ligneDetail = body.insertRow();
      ligneDetail.hidden = true;
      const caseDetail = ligneDetail.insertCell();
      caseDetail.colSpan = 5;

      partie.players.forEach((joueur) => {
        const bloc = document.createElement('div');
        bloc.textContent = `${joueur.displayName} : score ${joueur.score}, tuiles ${joueur.remainingDiscs}`;
        caseDetail.appendChild(bloc);
        //si le joueur n'est pas une IA ou nous-même il est possible de le signaler pour triche..
        if (!joueur.ai && joueur.userId !== getUser().id) {
          const bouton = document.createElement('button');
          bouton.textContent = 'Signaler';
          bouton.onclick = () => report(joueur, partie.gameId);
          bloc.appendChild(bouton);
        }
      });

      // bouton qui affiche ou cache le détail
      const bouton = document.createElement('button');
      bouton.textContent = 'Détail';
      bouton.onclick = () => { ligneDetail.hidden = !ligneDetail.hidden; };
      ligne.insertCell().appendChild(bouton);
    });
  } catch (erreur) {
    if (erreur.status === 401) {
      clearSession();
      location.replace('login.html');
      return;
    }
    showMessage(message, erreur.message);
  }
}


async function report(player, gameId) {
  const reason = prompt(`Pourquoi signaler ${player.displayName} ?`, 'Suspicion de triche');
  if (reason === null) return;
  if (!reason.trim()) {
    showMessage(message, 'La raison du signalement est obligatoire.');
    return;
  }

  try {
    await apiRequest(CONFIG.PLAYER_SERVICE_URL, '/reports', {
      method: 'POST',
      body: JSON.stringify({ reportedId: player.userId, gameId, reason: reason.trim() }),
    });
    showMessage(message, `${player.displayName} a été signalé. Merci, un administrateur va examiner le signalement.`, 'success');
  } catch (err) {
    if (err.status === 401) { clearSession(); location.replace('login.html'); return; }
    showMessage(message, err.status ? err.message : "Impossible d'envoyer le signalement.");
  }
}
