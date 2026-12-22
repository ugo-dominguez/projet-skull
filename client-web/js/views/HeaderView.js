export class HeaderView {
  render(user, onLogout) {
    const header = document.getElementById('app-header');
    if (!header) return;
    header.innerHTML = '';

    const title = document.createElement('h1');
    const brand = document.createElement('a');
    brand.className = 'brand';
    brand.href = 'dashboard.html';
    brand.textContent = 'SKULL';
    title.appendChild(brand);

    const nav = document.createElement('nav');
    const links = [
      ['dashboard.html', 'Parties'],
      ['history.html', 'Historique'],
      ['ranking.html', 'Classement'],
      ['marketplace.html', 'Marketplace'],
    ];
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
    out.addEventListener('click', onLogout);
    nav.appendChild(out);

    header.append(title, nav);
  }
}
