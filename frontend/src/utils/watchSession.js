import { useAuthStore } from "../stores/auth";
import { ROUTE_PATHS } from "./constants";

/** Sends a user whose session ended to login, and back to the same page after it. */
export function watchSession(api) {
  api.interceptors.response.use(null, (error) => {
    const authStore = useAuthStore();
    // Without a user it is a guest or a wrong password, which the page handles
    if (error.response?.status === 401 && authStore.isAuthenticated) {
      authStore.resetAuth(); // so other failed requests of this page do nothing
      const query = new URLSearchParams({ expired: 1, redirect: window.location.pathname + window.location.search });
      // A full page load, as in logout: it clears the data of this account
      window.location.assign(`${ROUTE_PATHS.LOGIN}?${query}`);
    }
    return Promise.reject(error);
  });
}
