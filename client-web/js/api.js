const TOKEN_KEY = 'skull_token';
const USER_KEY = 'skull_user'; // { id, username, admin }

function getToken() { return localStorage.getItem(TOKEN_KEY); }
function getUser() {
  try { return JSON.parse(localStorage.getItem(USER_KEY)); } catch { return null; }
}

function saveSession(token, user) {
  localStorage.setItem(TOKEN_KEY, token);
  localStorage.setItem(USER_KEY, JSON.stringify(user));
}

function clearSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

// Appel HTTP générique.
// - ajoute le JWT (Authorization: Bearer <token>) sauf si options.auth === false
async function apiRequest(baseUrl, endpoint, options = {}) {
  const headers = {
    'Content-Type': 'application/json',
    ...options.headers
  };

  if (options.auth !== false) {
    const token = getToken();

    if (token) {
      headers.Authorization = `Bearer ${token}`;
    }
  }

  const response = await fetch(`${baseUrl}${endpoint}`, {
    ...options,
    headers
  });

  if (!response.ok) {
    const body = await response.json().catch(() => null);
    const error = new Error(body?.message || `Erreur ${response.status}`);
    error.status = response.status;
    throw error;
  }

  return response.status === 204 ? null : response.json();
}

let messageTimer = null;
function showMessage(element, text, type = 'error') {
  element.textContent = (type === 'error' ? 'erreur' : 'valid ') + text;
  element.className = `message ${type}`;
  element.hidden = false;
  element.onclick = () => { element.hidden = true; };
  clearTimeout(messageTimer);
  messageTimer = setTimeout(() => { element.hidden = true; }, type === 'error' ? 8000 : 4000);
}