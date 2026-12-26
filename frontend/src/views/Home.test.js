import { beforeEach, describe, expect, it, vi } from "vitest";
import { setLocale } from "../i18n";
import { api, router } from "../test/mocks";
import { answerGet, click, field, findButtons, loginAs, mountPage, pageOf, rejection, resetPage, submit } from "../test/page";
import { RouterLinkStub } from "@vue/test-utils";
import Home from "./Home.vue";

vi.mock("../services/api", async () => (await import("../test/mocks")).apiModule);
vi.mock("vue-router", async () => (await import("../test/mocks")).vueRouterModule);

const url = "/api/v1/products";
const product = { id: "p1", sku: "SHOE", name: "Boots", price: 10000, stockQuantity: 9, store: { id: "s1", name: "Toko A", slug: "toko-a" } };

describe("Home", () => {
  beforeEach(() => {
    setLocale("en");
    resetPage();
    answerGet({ [url]: pageOf([product]) });
  });

  it("shows real products with their store", async () => {
    const wrapper = await mountPage(Home);

    expect(api.get).toHaveBeenCalledExactlyOnceWith(url, { params: { page: 0, size: 8 } });
    expect(wrapper.text()).toContain("Boots");
    expect(wrapper.text()).toContain("Toko A");
  });

  it("can try again when the products cannot be loaded", async () => {
    api.get.mockRejectedValue(rejection("Server error", 500));
    const wrapper = await mountPage(Home);
    expect(wrapper.text()).toContain("Server error");
    expect(wrapper.text()).toContain("Do you own a store?");

    answerGet({ [url]: pageOf([product]) });
    await click(wrapper, "Try again");

    expect(wrapper.text()).toContain("Boots");
  });

  it.each([[" boots ", { q: "boots" }], ["  ", {}]])("searches '%s' on the explore page", async (text, query) => {
    const wrapper = await mountPage(Home);

    await field(wrapper, "Search products...").setValue(text);
    await submit(wrapper);

    expect(router.push).toHaveBeenCalledExactlyOnceWith({ name: "explore", query });
  });

  it("links to login and register for a guest, and not for a customer", async () => {
    const pages = async () => (await mountPage(Home, { realLayout: true }))
      .findAllComponents(RouterLinkStub).map((link) => link.props("to").name);
    expect(await pages()).toEqual(expect.arrayContaining(["login", "register"]));

    loginAs("CUSTOMER");
    expect(await pages()).not.toContain("login");
  });

  it("invites a guest to open a store, and nobody who is logged in", async () => {
    await click(await mountPage(Home), "Sign up as a store owner");
    expect(router.push).toHaveBeenCalledWith({ name: "register", query: { as: "owner" } });

    resetPage("CUSTOMER");
    answerGet({ [url]: pageOf([product]) });
    expect(findButtons(await mountPage(Home), "Sign up as a store owner")).toHaveLength(0);
  });

  it("draws the street behind the footer for a guest, and not for a customer", async () => {
    const street = async () => (await mountPage(Home, { realLayout: true })).find("footer .street").exists();
    expect(await street()).toBe(true);

    loginAs("CUSTOMER");
    expect(await street()).toBe(false);
  });
});
