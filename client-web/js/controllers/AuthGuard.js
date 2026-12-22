import { clearSession, getUser, isLoggedIn } from '../models/SessionModel.js';
import { HeaderView } from '../views/HeaderView.js';

export function logout() {
  clearSession();
  location.replace('login.html');
}

export function requireAuth() {
  if (!isLoggedIn()) { location.replace('login.html'); return false; }
  new HeaderView().render(getUser(), logout);
  return true;
}

export function requireAdmin() {
  if (!requireAuth()) return false;
  if (!getUser().admin) { location.replace('dashboard.html'); return false; }
  return true;
}

export function redirectIfLoggedIn() {
  if (isLoggedIn()) { location.replace('dashboard.html'); return true; }
  return false;
}

export function handleAuthError(err) {
  if (err.status === 401) { logout(); return true; }
  if (err.status === 403) { location.replace('dashboard.html'); return true; }
  return false;
}
