import { beforeEach, describe, expect, it, vi } from "vitest";
import { mount } from "@vue/test-utils";
import { api, route, router } from "../test/mocks";
import { click, findButtons, loginAs, mountPage, resetPage, textOf } from "../test/page";
import { useAuthStore } from "../stores/auth";
import { useCartStore } from "../stores/cartStore";
import { useStoreStore } from "../stores/storeStore";
import AppFooter from "../components/layout/AppFooter.vue";
import AuthLayout from "./AuthLayout.vue";
import ChoiceLayout from "./ChoiceLayout.vue";
import CustomerLayout from "./CustomerLayout.vue";
import DashboardLayout from "./DashboardLayout.vue";
import DefaultLayout from "./DefaultLayout.vue";

vi.mock("../services/api", async () => (await import("../test/mocks")).apiModule);
vi.mock("vue-router", async () => (await import("../test/mocks")).vueRouterModule);

const show = (layout) => mountPage(layout, { realLayout: true, slots: { default: "Page content" } });
const labels = (wrapper) => wrapper.findAll("button").map(textOf);

beforeEach(() => resetPage());

describe.each([["AuthLayout", AuthLayout], ["ChoiceLayout", ChoiceLayout]])("%s", (_, layout) => {
  it("shows the page content", () => {
    expect(mount(layout, { slots: { default: "Page content" } }).text()).toContain("Page content");
  });

  it("can be empty", () => {
    expect(mount(layout).text()).not.toContain("Page content");
  });
});

describe.each([["DefaultLayout", DefaultLayout], ["CustomerLayout", CustomerLayout]])("%s", (_, layout) => {
  it("offers login to a guest, not the account menu", async () => {
    const wrapper = await show(layout);

    expect(wrapper.text()).toContain("Page content");
    expect(wrapper.text()).not.toContain("Budi");
    await click(wrapper, "Login");

    expect(router.push).toHaveBeenCalledWith({ name: "login" });
  });

  it("logs the user out from the account menu", async () => {
    loginAs("CUSTOMER");
    api.post.mockResolvedValue({});
    const wrapper = await show(layout);
    expect(findButtons(wrapper, "Login")).toHaveLength(0);

    await click(wrapper, "Budi");
    await click(wrapper, "Logout");

    expect(api.post).toHaveBeenCalledWith("/api/auth/logout");
    expect(useAuthStore().isAuthenticated).toBe(false);
    expect(window.location.assign).toHaveBeenCalledExactlyOnceWith("/login");
  });

  it("closes the account menu on a click outside it", async () => {
    loginAs("CUSTOMER");
    const wrapper = await show(layout);
    await click(wrapper, "Budi");
    expect(findButtons(wrapper, "Logout")).toHaveLength(1);

    document.dispatchEvent(new Event("click"));
    await wrapper.vm.$nextTick();

    expect(findButtons(wrapper, "Logout")).toHaveLength(0);
  });
});

describe("CustomerLayout cart badge", () => {
  it.each([[3, "3"], [100, "99+"]])("shows %i items as %s", async (quantity, badge) => {
    const cart = useCartStore();
    cart.addItem({ id: "p1", price: 1 }, { id: "s1" });
    cart.updateQuantity("p1", "s1", quantity);

    expect(labels(await show(CustomerLayout))).toContain(badge);
  });

  it("is hidden for an empty cart", async () => {
    expect(labels(await show(CustomerLayout))).not.toContain("0");
  });
});

describe("AppFooter", () => {
  it("offers products to a logged in user", async () => {
    loginAs("CUSTOMER");
    const wrapper = await mountPage(AppFooter);

    await click(wrapper, "Explore Products");

    expect(router.push).toHaveBeenCalledWith({ name: "explore" });
    expect(findButtons(wrapper, "Login")).toHaveLength(0);
  });

  it("offers login and register to a guest", async () => {
    const wrapper = await mountPage(AppFooter);

    await click(wrapper, "Register");

    expect(router.push).toHaveBeenCalledWith({ name: "register" });
    expect(findButtons(wrapper, "Explore Products")).toHaveLength(0);
  });
});

describe("DashboardLayout", () => {
  const store = { id: "s1", name: "Toko A" };

  it("opens the assigned store of an employee", async () => {
    loginAs("ADMIN", { assignedStore: store });
    const wrapper = await show(DashboardLayout);
    expect(useStoreStore().activeStore).toEqual(store);

    await click(wrapper, "Employees");

    expect(router.push).toHaveBeenCalledWith({ name: "employee-store-employees", params: { storeId: "s1" } });
  });

  it("does not show employee, category and supplier menus to staff", async () => {
    loginAs("STAFF", { assignedStore: store });
    const menu = labels(await show(DashboardLayout));

    expect(menu).toEqual(expect.arrayContaining(["Dashboard", "Products", "Orders", "Purchase Order", "Profile"]));
    for (const hidden of ["Employees", "Categories", "Supplier", "Settings"]) expect(menu).not.toContain(hidden);
  });

  it("shows store menus to an owner only after a store is chosen", async () => {
    loginAs("OWNER");
    const wrapper = await show(DashboardLayout);
    expect(labels(wrapper)).toContain("My Stores");
    expect(labels(wrapper)).not.toContain("Settings");

    useStoreStore().setActiveStore(store);
    await wrapper.vm.$nextTick();
    expect(labels(wrapper)).toContain("Settings");
    await click(wrapper, "My Stores");

    expect(useStoreStore().activeStore).toBeNull();
    expect(router.push).toHaveBeenCalledWith({ name: "owner-stores" });
  });

  it.each([
    ["s1", store],
    ["not-mine", null],
  ])("takes the store %s from the URL after a refresh", async (storeId, expected) => {
    loginAs("OWNER", { stores: [{ id: "s2", name: "Toko B" }, store] });
    route.params = { storeId };
    const wrapper = await show(DashboardLayout);

    expect(useStoreStore().activeStore).toEqual(expected);
    expect(labels(wrapper).includes("Settings")).toBe(!!expected);
  });

  it("keeps the full data of the store that is already open", async () => {
    const full = { ...store, address: "Jakarta" };
    loginAs("OWNER", { stores: [store] });
    route.params = { storeId: "s1" };
    useStoreStore().setActiveStore(full);
    await show(DashboardLayout);

    expect(useStoreStore().activeStore).toEqual(full);
  });

  it("shows no store menu to an unknown role", async () => {
    loginAs("OTHER");
    const menu = labels(await show(DashboardLayout));

    for (const hidden of ["Dashboard", "Products", "Orders", "All Stores"]) expect(menu).not.toContain(hidden);
  });

  it("logs out to the login page", async () => {
    loginAs("OWNER");
    api.post.mockResolvedValue({});
    const wrapper = await show(DashboardLayout);

    await wrapper.findAll("button").find((b) => b.text().includes("Budi")).trigger("click");
    await click(wrapper, "Logout");

    expect(useAuthStore().isAuthenticated).toBe(false);
    expect(window.location.assign).toHaveBeenCalledExactlyOnceWith("/login");
  });
});
