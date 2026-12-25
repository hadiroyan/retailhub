import { describe, expect, it } from "vitest";
import { afterLogin } from "./afterLogin";

const dashboard = { name: "dashboard" };
const go = (role, meta, redirect = "/page") => {
  const router = { resolve: (path) => ({ path, meta }) };
  return afterLogin(router, { query: { redirect } }, role);
};

describe("afterLogin", () => {
  it.each([
    ["CUSTOMER", {}],
    ["CUSTOMER", { requiresAuth: true, roles: ["CUSTOMER"] }],
    ["OWNER", { requiresAuth: true, roles: ["OWNER"] }],
    ["OWNER", { requiresAuth: true }],
  ])("returns a %s to a page with %j", (role, meta) => {
    expect(go(role, meta).path).toBe("/page");
  });

  it.each([
    ["an owner who came from the shop", "OWNER", {}],
    ["a role that cannot open the page", "STAFF", { requiresAuth: true, roles: ["OWNER"] }],
    ["an unknown role", null, {}],
    ["a login without a page to return to", "CUSTOMER", {}, ""],
  ])("opens the dashboard for %s", (_, role, meta, redirect) => {
    expect(go(role, meta, redirect)).toEqual(dashboard);
  });
});
