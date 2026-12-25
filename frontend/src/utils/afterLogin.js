import { ROLES, ROUTE_NAMES } from "./constants";

/** Where to go after login: the page the guest came from, or the dashboard when this role has no use for that page. */
export function afterLogin(router, route, role) {
  const target = route.query.redirect && router.resolve(route.query.redirect);
  const { roles, requiresAuth } = target?.meta ?? {};
  // A public page is part of the shop, so only a customer goes back to it
  const allowed = target && (roles ? roles.includes(role) : requiresAuth || role === ROLES.CUSTOMER);
  return allowed ? target : { name: ROUTE_NAMES.DASHBOARD };
}
