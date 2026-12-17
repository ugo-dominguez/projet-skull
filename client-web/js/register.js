const form = document.getElementById('register-form');
const message = document.getElementById('message');
const submitBtn = document.getElementById('submit-btn');

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  const email = document.getElementById('email').value.trim();
  const username = document.getElementById('username').value.trim();
  const password = document.getElementById('password').value;
  const confirm = document.getElementById('confirm').value;

  if (!email || !username) {
    showMessage(message, 'Veuillez renseigner un email et un pseudo.');
    return;
  }

  if (password.length < 6) {
    showMessage(message, 'Le mot de passe doit contenir au moins 6 caractères.');
    return;
  }

  if (password !== confirm) {
    showMessage(message, 'Les mots de passe ne correspondent pas.');
    return;
  }

  submitBtn.disabled = true;
  try {
    // POST /players -> { id, email, username }
    await apiRequest(CONFIG.PLAYER_SERVICE_URL, '/players', {
      method: 'POST',
      auth: false,
      body: JSON.stringify({ email, username, password }),
    });
    showMessage(message, 'Compte créé ! Redirection vers la connexion...', 'success');
    setTimeout(() => location.href = 'login.html', 1200);
  } catch (err) {
    let text;
    if (!err.status) {
      text = 'Impossible de joindre le serveur.';
    } else if (err.status === 409) {
      text = err.message;
    } else if (err.status === 400) {
      text = err.message && !err.message.startsWith('Erreur ')
          ? err.message
          : 'Données d\'inscription invalides.';
    } else {
      text = err.message || `Erreur lors de l'inscription (${err.status}).`;
    }
    showMessage(message, text);
    submitBtn.disabled = false;
  }
});