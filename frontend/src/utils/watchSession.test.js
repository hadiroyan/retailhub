import { beforeEach, describe, expect, it } from "vitest";
import axios from "axios";
import { loginAs, resetPage } from "../test/page";
import { useAuthStore } from "../stores/auth";
import { watchSession } from "./watchSession";

/** An axios instance whose every request fails with this status. */
const failing = (status) => {
  const api = axios.create({
    adapter: async (config) => {
      throw Object.assign(new Error("Request failed"), { config, response: { status } });
    },
  });
  watchSession(api);
  return api;
};

describe("watchSession", () => {
  beforeEach(() => {
    resetPage("OWNER");
    window.history.replaceState(null, "", "/dashboard/owner/stores?page=2");
  });

  it("sends the user to login once and remembers the page", async () => {
    const api = failing(401);

    await Promise.allSettled([api.get("/a"), api.get("/b")]);

    expect(useAuthStore().isAuthenticated).toBe(false);
    expect(window.location.assign).toHaveBeenCalledExactlyOnceWith(
      "/login?expired=1&redirect=%2Fdashboard%2Fowner%2Fstores%3Fpage%3D2",
    );
  });

  it.each([["OWNER", 403], ["OWNER", 500], [null, 401]])("leaves the error of %s with status %i to the page", async (role, status) => {
    loginAs(role);

    await expect(failing(status).get("/a")).rejects.toMatchObject({ response: { status } });

    expect(window.location.assign).not.toHaveBeenCalled();
  });
});
