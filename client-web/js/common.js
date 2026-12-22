function logout() {
    clearSession();
    location.replace('login.html');
}

function requireAuth() {
    if (!getToken() || !getUser()) { location.replace('login.html'); return false; }
    return true;
}

function requireAdmin() {
    if (!requireAuth()) return false;
    if (!getUser().admin) { location.replace('dashboard.html'); return false; }
    return true;
}

function handleAuthError(err) {
    if (err.status === 401) { logout(); return true; }
    if (err.status === 403) { location.replace('dashboard.html'); return true; }
    return false;
}

function initHeader() {
    const header = document.getElementById('app-header');
    if (!header) return;
    const user = getUser();
    header.innerHTML = '';

    const title = document.createElement('h1');
    const brand = document.createElement('a');
    brand.className = 'brand';
    brand.href = 'dashboard.html';
    brand.textContent = 'SKULL';
    title.appendChild(brand);

    const nav = document.createElement('nav');
    const links = [['dashboard.html', 'Parties'], ['history.html', 'Historique'], ['ranking.html', 'Classement'], ['marketplace.html', 'Marketplace']];
    if (user && user.admin) links.push(['admin.html', 'Administration']);

    const current = location.pathname.split('/').pop() || 'index.html';
    links.forEach(([href, label]) => {
        const a = document.createElement('a');
        a.href = href;
        a.textContent = label;
        if (href === current) a.className = 'active';
        nav.appendChild(a);
    });

    const out = document.createElement('button');
    out.className = 'secondary small';
    out.textContent = `Se déconnecter (${user ? user.username : ''})`;
    out.addEventListener('click', logout);
    nav.appendChild(out);

    header.append(title, nav);
}