import { beforeEach, describe, expect, it, vi } from "vitest";
import { RouterLinkStub } from "@vue/test-utils";
import { api, route } from "../test/mocks";
import { click, findButtons, loginAs, mountPage, resetPage, textOf } from "../test/page";
import { useAuthStore } from "../stores/auth";
import { useCartStore } from "../stores/cartStore";
import { useStoreStore } from "../stores/storeStore";
import AccountMenu from "../components/layout/AccountMenu.vue";
import AppFooter from "../components/layout/AppFooter.vue";
import AuthLayout from "./AuthLayout.vue";
import CustomerLayout from "./CustomerLayout.vue";
import DashboardLayout from "./DashboardLayout.vue";

vi.mock("../services/api", async () => (await import("../test/mocks")).apiModule);
vi.mock("vue-router", async () => (await import("../test/mocks")).vueRouterModule);

const show = (layout) => mountPage(layout, { realLayout: true, slots: { default: "Page content" } });
const links = (wrapper, part = "*") => wrapper.findAllComponents(RouterLinkStub).filter((link) => link.element.closest(part)).map((link) => [textOf(link), link.props("to")]);
const labels = (wrapper) => links(wrapper).map(([label]) => label);
const openAccount = (wrapper) => wrapper.find('[aria-label="Akun Budi"]').trigger("click");

beforeEach(() => {
  resetPage();
  route.name = undefined;
  localStorage.clear();
});

describe("AuthLayout", () => {
  it("shows the page content and a link to the home page", async () => {
    const wrapper = await show(AuthLayout);

    expect(wrapper.find("main").text()).toBe("Page content");
    expect(wrapper.findComponent(RouterLinkStub).props("to")).toBe("/");
  });

  it("can be empty", async () => {
    expect((await mountPage(AuthLayout, { realLayout: true })).text()).not.toContain("Page content");
  });
});

describe("CustomerLayout", () => {
  it("offers cart, login and register to a guest, not the account menu", async () => {
    const wrapper = await show(CustomerLayout);

    expect(wrapper.find("main").text()).toBe("Page content");
    expect(wrapper.text()).not.toContain("Budi");
    expect(wrapper.find("header").text()).not.toContain("EN"); // the language is in the footer
    expect(links(wrapper, "header").map(([, to]) => to.name)).toEqual(["home", "explore", "cart", "login", "register"]);
  });

  it.each([
    ["CUSTOMER", ["home", "explore", "order-history", "cart"]],
    ["OWNER", ["home", "explore"]],
  ])("shows cart and orders only to a role that can order: %s", async (role, names) => {
    loginAs(role);

    expect(links(await show(CustomerLayout), "header").map(([, to]) => to.name)).toEqual(names);
  });

  it.each([[3, "3"], [100, "99+"]])("shows %i items in the cart as %s", async (quantity, badge) => {
    const cart = useCartStore();
    cart.addItem({ id: "p1", price: 1 }, { id: "s1" });
    cart.updateQuantity("p1", "s1", quantity);

    expect(labels(await show(CustomerLayout))).toContain(badge);
  });

  it("shows no number for an empty cart", async () => {
    expect(labels(await show(CustomerLayout))).not.toContain("0");
  });
});

describe("AccountMenu", () => {
  it.each([
    ["CUSTOMER", "Pembeli", ["order-history", "profile"]],
    ["OWNER", "Pemilik toko", ["dashboard", "profile"]],
  ])("shows the role and pages of %s", async (role, label, names) => {
    loginAs(role);
    const wrapper = await mountPage(AccountMenu);
    expect(links(wrapper)).toEqual([]);

    await openAccount(wrapper);

    expect(wrapper.text()).toContain(label);
    expect(links(wrapper).map(([, to]) => to.name)).toEqual(names);
  });

  it("logs the user out to the login page", async () => {
    loginAs("CUSTOMER");
    api.post.mockResolvedValue({});
    const wrapper = await mountPage(AccountMenu);

    await openAccount(wrapper);
    await click(wrapper, "Keluar");

    expect(api.post).toHaveBeenCalledWith("/api/auth/logout");
    expect(useAuthStore().isAuthenticated).toBe(false);
    expect(window.location.assign).toHaveBeenCalledExactlyOnceWith("/login");
  });

  it.each([
    ["a click outside it", () => document.dispatchEvent(new Event("click"))],
    ["Escape", (wrapper) => wrapper.trigger("keydown", { key: "Escape" })],
  ])("closes on %s", async (_, act) => {
    loginAs("CUSTOMER");
    const wrapper = await mountPage(AccountMenu);
    await openAccount(wrapper);
    expect(findButtons(wrapper, "Keluar")).toHaveLength(1);

    act(wrapper);
    await wrapper.vm.$nextTick();

    expect(findButtons(wrapper, "Keluar")).toHaveLength(0);
  });
});

describe("AppFooter", () => {
  it("offers products to a logged in user", async () => {
    loginAs("CUSTOMER");

    expect(links(await mountPage(AppFooter))).toEqual([["Jelajahi produk", { name: "explore" }]]);
  });

  it("offers login and register to a guest", async () => {
    expect(links(await mountPage(AppFooter))).toEqual([
      ["Masuk", { name: "login" }],
      ["Daftar", { name: "register" }],
    ]);
  });
});

describe("DashboardLayout", () => {
  const store = { id: "s1", name: "Toko A" };

  const storeMenu = ["Dashboard", "Pesanan", "Produk", "Kategori", "Pembelian stok", "Supplier", "Karyawan", "Pengaturan toko"];
  const menuOf = (wrapper) => links(wrapper, "aside").map(([label]) => label);

  it.each(["ADMIN", "MANAGER"])("opens the assigned store of an employee: %s", async (role) => {
    loginAs(role, { assignedStore: store });
    const wrapper = await show(DashboardLayout);

    expect(useStoreStore().activeStore).toEqual(store);
    expect(menuOf(wrapper)).toEqual([...storeMenu.slice(0, -1), "Profil"]);
    expect(links(wrapper)).toContainEqual(["Karyawan", expect.objectContaining({ name: "employee-store-employees", params: { storeId: "s1" } })]);
  });

  it("does not show employee, category, supplier and settings menus to staff", async () => {
    loginAs("STAFF", { assignedStore: store });

    expect(menuOf(await show(DashboardLayout))).toEqual(["Dashboard", "Pesanan", "Produk", "Pembelian stok", "Profil"]);
  });

  it("shows only the profile to an employee without a store", async () => {
    loginAs("STAFF");

    expect(menuOf(await show(DashboardLayout))).toEqual(["Profil"]);
  });

  it("shows store menus to an owner only after a store is chosen", async () => {
    loginAs("OWNER");
    const wrapper = await show(DashboardLayout);
    expect(menuOf(wrapper)).toEqual(["Toko saya", "Profil"]);

    useStoreStore().setActiveStore(store);
    await wrapper.vm.$nextTick();

    expect(menuOf(wrapper)).toEqual(["Toko saya", ...storeMenu]);
    expect(links(wrapper)).toContainEqual(["Pesanan", expect.objectContaining({ name: "store-orders", params: { storeId: "s1" } })]);
  });

  it.each([
    ["owner-stores", null],
    ["dashboard-owner", null],
    ["profile", store],
  ])("leaves the store on the list of stores only: %s", async (name, expected) => {
    loginAs("OWNER");
    route.name = name;
    useStoreStore().setActiveStore(store);
    await show(DashboardLayout);

    expect(useStoreStore().activeStore).toEqual(expected);
  });

  it("marks only the open page in the menu", async () => {
    loginAs("STAFF", { assignedStore: store });
    route.name = "employee-store-products";
    const wrapper = await show(DashboardLayout);

    expect(wrapper.findAll('[aria-current="page"]').map(textOf)).toEqual(["Produk"]);
  });

  it("remembers the collapsed sidebar on the next page", async () => {
    loginAs("OWNER");
    const wrapper = await show(DashboardLayout);
    expect(wrapper.find("aside").classes()).toContain("lg:w-56");

    await click(wrapper, "Sembunyikan menu");
    expect(wrapper.find("aside").classes()).toContain("lg:w-16");
    expect((await show(DashboardLayout)).find("aside").classes()).toContain("lg:w-16");
  });

  it("still collapses when the browser blocks storage", async () => {
    vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => { throw new Error("blocked"); });
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => { throw new Error("blocked"); });
    loginAs("OWNER");
    const wrapper = await show(DashboardLayout);

    await click(wrapper, "Sembunyikan menu");
    vi.restoreAllMocks();

    expect(wrapper.find("aside").classes()).toContain("lg:w-16");
  });

  it.each([
    ["the close button", (w) => w.find('[aria-label="Tutup menu"]').trigger("click")],
    ["the dark area", (w) => w.find(".fixed.inset-0").trigger("click")],
    ["Escape", (w) => w.trigger("keydown", { key: "Escape" })],
    ["a menu link", (w) => w.find("aside nav").trigger("click")],
  ])("closes the phone menu with %s", async (_, close) => {
    loginAs("OWNER");
    const wrapper = await show(DashboardLayout);
    expect(wrapper.find("aside").classes()).toContain("max-lg:hidden");

    await wrapper.find('[aria-label="Buka menu"]').trigger("click");
    expect(wrapper.find("aside").classes()).not.toContain("max-lg:hidden");

    await close(wrapper);
    expect(wrapper.find("aside").classes()).toContain("max-lg:hidden");
  });

  it.each([
    ["s1", store],
    ["not-mine", null],
  ])("takes the store %s from the URL after a refresh", async (storeId, expected) => {
    loginAs("OWNER", { stores: [{ id: "s2", name: "Toko B" }, store] });
    route.params = { storeId };
    const wrapper = await show(DashboardLayout);

    expect(useStoreStore().activeStore).toEqual(expected);
    expect(menuOf(wrapper).includes("Pengaturan toko")).toBe(!!expected);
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

    expect(menuOf(await show(DashboardLayout))).toEqual(["Profil"]);
  });

  it("shows all stores to the super admin", async () => {
    loginAs("SUPER_ADMIN");

    expect(menuOf(await show(DashboardLayout))).toEqual(["Semua toko", "Profil"]);
  });
});
