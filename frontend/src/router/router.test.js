import { beforeEach, describe, expect, it, vi } from "vitest";
import { nextTick } from "vue";
import { api } from "../test/mocks";
import { ok, rejection, resetPage } from "../test/page";
import { setLocale, t } from "../i18n";
import router from "./index";

vi.mock("../services/api", async () => (await import("../test/mocks")).apiModule);

const open = async (path, user) => {
  if (user) api.get.mockResolvedValue(ok(user));
  else api.get.mockRejectedValue(rejection("Unauthorized", 401));
  await router.push(path);
  return router.currentRoute.value;
};

describe("router guard", () => {
  beforeEach(async () => {
    resetPage();
    window.scrollTo = vi.fn();
    await open("/404");
    resetPage();
  });

  it.each(["/", "/explore", "/stores/toko-a", "/cart", "/login"])("lets a guest open %s", async (path) => {
    expect((await open(path)).path).toBe(path);
  });

  it.each(["/profile", "/checkout", "/orders", "/dashboard/owner", "/dashboard/admin", "/dashboard/store/s1"])(
    "sends a guest from %s to login and remembers the page",
    async (path) => {
      const current = await open(path);

      expect(current.name).toBe("login");
      expect(current.query.redirect).toBe(path);
    },
  );

  it.each([
    ["OWNER", "/dashboard/owner/stores/create", "Buat toko - RetailHub"],
    ["CUSTOMER", "/checkout", "Checkout - RetailHub"],
    ["SUPER_ADMIN", "/dashboard/admin", "Semua toko - RetailHub"],
    ["STAFF", "/dashboard/store/s1/products", "Produk - RetailHub"],
    ["MANAGER", "/dashboard/store/s1/employees", "Karyawan - RetailHub"],
  ])("lets %s open %s", async (role, path, title) => {
    expect((await open(path, { roles: [role] })).path).toBe(path);
    expect(document.title).toBe(title);
  });

  it.each([
    ["CUSTOMER", "/dashboard/owner"],
    ["CUSTOMER", "/dashboard/admin"],
    ["OWNER", "/checkout"],
    ["OWNER", "/dashboard/admin"],
    ["STAFF", "/dashboard/store/s1/employees"],
    ["STAFF", "/dashboard/owner/stores/s1/settings"],
    ["SUPER_ADMIN", "/orders"],
  ])("does not let %s open %s", async (role, path) => {
    expect((await open(path, { roles: [role] })).name).toBe("forbidden");
  });

  it.each([
    [{ roles: ["OWNER"] }, "/dashboard/owner"],
    [{ roles: ["CUSTOMER"] }, "/dashboard/customer"],
    [{ roles: ["SUPER_ADMIN"] }, "/dashboard/admin"],
    [{ roles: ["STAFF"], assignedStore: { id: "s1" } }, "/dashboard/store/s1"],
  ])("sends the logged in user %o from login and /dashboard to %s", async (user, dashboard) => {
    expect((await open("/login", user)).path).toBe(dashboard);

    await open("/404");
    resetPage();
    expect((await open("/dashboard", user)).path).toBe(dashboard);
  });

  it.each([[{ roles: ["STAFF"], assignedStore: null }], [{ roles: [] }]])(
    "shows the forbidden page to the logged in user %o without a dashboard",
    async (user) => {
      expect((await open("/login", user)).name).toBe("forbidden");
    },
  );

  it.each([
    ["/stores/toko-a?q=sepatu", "/login"],
    ["/explore", "/register"],
    ["/cart", "/login"],
  ])("remembers that a guest came from %s to %s", async (shopPage, page) => {
    await open(shopPage);

    const current = await open(page);

    expect(current.path).toBe(page);
    expect(current.query.redirect).toBe(shopPage);
  });

  it.each(["/", "/404", "/register"])("does not return a guest to %s after login", async (path) => {
    await open(path);

    expect((await open("/login")).query.redirect).toBeUndefined();
  });

  it.each(["customer", "owner"])("opens the one register page from the old address /register/%s", async (type) => {
    const current = await open(`/register/${type}?redirect=/cart`);

    expect(current.path).toBe("/register");
    expect(current.query).toEqual({ as: type, redirect: "/cart" });
  });

  it("does not know another register address", async () => {
    expect((await open("/register/admin")).name).toBe("not-found");
  });

  it("sends a guest from /dashboard to login", async () => {
    const current = await open("/dashboard");

    expect(current.name).toBe("login");
    expect(current.query.redirect).toBe("/dashboard");
  });

  it("shows the not found page for an unknown address and keeps the address", async () => {
    const current = await open("/unknown/page");

    expect(current.name).toBe("not-found");
    expect(current.path).toBe("/unknown/page");
  });

  it.each([null, 500, 503])("does not ask for a login when the server fails with %s", async (status) => {
    api.get.mockRejectedValue(rejection("Server error", status));
    await router.push("/dashboard/owner/stores?page=2");

    expect(router.currentRoute.value.name).toBe("server-error");
    expect(router.currentRoute.value.fullPath).toBe("/dashboard/owner/stores?page=2");

    // The server is back: the next page asks again
    expect((await open("/dashboard/owner", { roles: ["OWNER"] })).name).toBe("dashboard-owner");
  });

  it("still opens a public page when the server fails", async () => {
    api.get.mockRejectedValue(rejection("Server error", 500));
    await router.push("/explore");

    expect(router.currentRoute.value.name).toBe("explore");
  });

  it("translates the page title when the language changes", async () => {
    await open("/cart");
    expect(document.title).toBe("Keranjang - RetailHub");

    setLocale("en");
    await nextTick();
    expect(document.title).toBe("Cart - RetailHub");
    setLocale("id");
  });

  it("has a translated title on every page", () => {
    const titles = router.getRoutes().map((r) => r.meta.title).filter(Boolean);

    expect(titles.filter((title) => t(title) === title)).toEqual([]);
  });
});
