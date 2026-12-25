const WAIT = 2000;

/** For the router: a new page starts at the top, Back returns to where the user was. */
export function scrollBehavior(to, from, saved) {
  if (!saved) {
    // Typing in a search only changes the address, so the page stays where it is
    const samePage = to.path === from.path && to.query.page === from.query.page;
    return samePage ? false : { top: 0 };
  }
  // The list is still loading: wait until the page is long enough again
  const giveUp = Date.now() + WAIT;
  return new Promise((resolve) => {
    const check = () => {
      const enough = document.documentElement.scrollHeight - window.innerHeight >= saved.top;
      if (enough || Date.now() >= giveUp) resolve(saved);
      else setTimeout(check, 50);
    };
    check();
  });
}
