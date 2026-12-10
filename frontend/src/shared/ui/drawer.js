// Opens and closes the side menu on small screens. One copy for every screen; the student screens and the
// administration screens use different element ids.
(function () {
  const menus = [
    { open: 'mobile-menu-open', close: 'mobile-menu-close', backdrop: 'mobile-drawer-backdrop', drawer: 'student-sidebar-drawer' },
    { open: 'admin-menu-open', close: 'admin-menu-close', backdrop: 'admin-backdrop', drawer: 'admin-drawer' },
  ];
  for (const ids of menus) {
    const drawer = document.getElementById(ids.drawer);
    if (!drawer) continue;
    const openButton = document.getElementById(ids.open);
    const show = shown => {
      drawer.classList.toggle('hidden', !shown);
      if (openButton) openButton.setAttribute('aria-expanded', String(shown));
    };
    openButton?.addEventListener('click', () => show(true));
    document.getElementById(ids.close)?.addEventListener('click', () => show(false));
    document.getElementById(ids.backdrop)?.addEventListener('click', () => show(false));
  }
})();
