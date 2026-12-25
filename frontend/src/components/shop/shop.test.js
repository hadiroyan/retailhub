import { beforeEach, afterEach, describe, expect, it, vi } from "vitest";
import { flushPromises, mount } from "@vue/test-utils";
import { createMemoryHistory, createRouter } from "vue-router";
import { api } from "../../test/mocks";
import { click, field, findButtons, loginAs, ok, pageOf, resetPage } from "../../test/page";
import { useCartStore } from "../../stores/cartStore";
import ProductDetailPage from "../../views/customer/ProductDetailPage.vue";
import CartControl from "./CartControl.vue";
import ProductList from "./ProductList.vue";
import ProductPhoto from "./ProductPhoto.vue";

vi.mock("../../services/api", async () => (await import("../../test/mocks")).apiModule);

const store = { id: "s1", name: "Toko A", slug: "toko-a" };
const product = (name, stockQuantity = 10) => ({ id: name, sku: name, name, price: 1000, stockQuantity, imageUrls: [], store });

// The real router: these tests are about the address
async function mountAt(address, component, props) {
  const page = { template: "<div />" };
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: "/explore", name: "explore", component: page },
      { path: "/login", name: "login", component: page },
      { path: "/stores/:slug", name: "store-detail", component: page },
      { path: "/stores/:storeSlug/products/:sku", name: "product-detail", component: page },
    ],
  });
  await router.push(address);
  const wrapper = mount(component, { props, global: { plugins: [router], stubs: { CustomerLayout: { template: "<div><slot /></div>" } } } });
  await flushPromises();
  return { router, wrapper };
}
const openList = (address) => mountAt(address, ProductList, { url: "/products", emptyText: "Kosong" });
const params = () => api.get.mock.lastCall[1].params;

beforeEach(() => {
  vi.useFakeTimers({ toFake: ["setTimeout", "clearTimeout"] });
  resetPage("CUSTOMER");
  api.get.mockResolvedValue(ok(pageOf([product("Sepatu")], 60)));
});
afterEach(() => vi.useRealTimers());

describe("ProductList", () => {
  const type = async (wrapper, text) => {
    await field(wrapper, "Cari produk").setValue(text);
    vi.advanceTimersByTime(400);
    await flushPromises();
  };

  it("opens the search, order and page that are in the address", async () => {
    const { wrapper } = await openList("/explore?q=sepatu&sort=desc&page=2");

    expect(params()).toEqual({ page: 1, size: 20, name: "sepatu", sortByPrice: "desc" });
    expect(field(wrapper, "Cari produk").element.value).toBe("sepatu");
  });

  it.each(["page=-3", "page=abc&sort=murah", "q=a&q=b"])("ignores the wrong address ?%s", async (query) => {
    await openList(`/explore?${query}`);

    expect(params()).toEqual({ page: 0, size: 20, name: undefined, sortByPrice: undefined });
  });

  it("writes a search to the address and starts at the first page", async () => {
    const { router, wrapper } = await openList("/explore?page=3");

    await type(wrapper, "topi");

    expect(router.currentRoute.value.fullPath).toBe("/explore?q=topi");
    expect(params()).toMatchObject({ page: 0, name: "topi" });
    expect(api.get).toHaveBeenCalledTimes(2);
  });

  it("goes back to the previous page of the list", async () => {
    const { router, wrapper } = await openList("/explore");
    await click(wrapper, "Halaman berikutnya");
    expect(params().page).toBe(1);

    router.back();
    await flushPromises();
    await vi.waitFor(() => expect(params().page).toBe(0));
  });

  it("empties the search when the menu opens the same page again", async () => {
    const { router, wrapper } = await openList("/explore?q=sepatu");

    await router.push("/explore");
    await flushPromises();

    expect(field(wrapper, "Cari produk").element.value).toBe("");
    expect(params().name).toBeUndefined();
  });

  it("ignores a slow answer to an older search", async () => {
    const { wrapper } = await openList("/explore");
    let answerOld;
    api.get.mockReturnValueOnce(new Promise((resolve) => { answerOld = resolve; }));
    await type(wrapper, "se");
    api.get.mockResolvedValueOnce(ok(pageOf([product("Topi")])));
    await type(wrapper, "topi");

    answerOld(ok(pageOf([product("Sendal")])));
    await flushPromises();

    expect(wrapper.text()).toContain("Topi");
    expect(wrapper.text()).not.toContain("Sendal");
  });

  it("shows the first page when the page in an old link no longer exists", async () => {
    api.get.mockResolvedValueOnce(ok(pageOf([], 60)));
    const { router, wrapper } = await openList("/explore?page=9");

    expect(router.currentRoute.value.fullPath).toBe("/explore");
    expect(wrapper.text()).toContain("Sepatu");
  });

  it("does not search or change the address after the user has left", async () => {
    const { router, wrapper } = await openList("/explore");
    await field(wrapper, "Cari produk").setValue("topi");
    const replace = vi.spyOn(router, "replace");
    wrapper.unmount();

    vi.advanceTimersByTime(400);
    await flushPromises();

    expect(replace).not.toHaveBeenCalled();
    expect(api.get).toHaveBeenCalledTimes(1);
  });

  it("shows how many are left only when there are few", async () => {
    api.get.mockResolvedValue(ok(pageOf([product("Sedikit", 3), product("Banyak", 20), product("Habis", 0)])));
    const { wrapper } = await openList("/explore");
    const [few, many, none] = wrapper.findAll("article").map((card) => card.text());

    expect(few).toContain("Sisa 3");
    expect(many).not.toContain("Sisa");
    expect(none).toContain("Stok habis");
  });
});

describe("ProductDetailPage, other products", () => {
  const names = ["A", "B", "C", "D", "E"];
  const answer = (list) => api.get.mockImplementation(async (url) => {
    if (url === "/api/v1/stores/toko-a") return ok(store);
    if (url === "/api/v1/stores/s1/products") return list();
    return ok(product(url.split("/").at(-1)));
  });
  const cards = (wrapper) => wrapper.findAll("article h2").map((name) => name.text());

  it("shows four others and opens one on the same page", async () => {
    answer(() => ok(pageOf(names.map((name) => product(name)))));
    const { router, wrapper } = await mountAt("/stores/toko-a/products/B", ProductDetailPage);
    expect(wrapper.find("h1").text()).toBe("B");
    expect(cards(wrapper)).toEqual(["A", "C", "D", "E"]);

    await router.push("/stores/toko-a/products/C");
    await flushPromises();

    expect(wrapper.find("h1").text()).toBe("C");
    expect(cards(wrapper)).toEqual(["A", "B", "D", "E"]);
  });

  it.each([
    ["there are none", () => ok(pageOf([product("B")]))],
    ["they cannot be loaded", () => { throw new Error("down"); }],
  ])("hides the section when %s", async (_, list) => {
    answer(list);
    const { wrapper } = await mountAt("/stores/toko-a/products/B", ProductDetailPage);

    expect(wrapper.find("h1").text()).toBe("B");
    expect(wrapper.find("section").exists()).toBe(false);
  });
});

describe("CartControl", () => {
  const open = async (stock) => (await mountAt("/explore", CartControl, { product: product("Sepatu", stock), store })).wrapper;
  const quantity = () => useCartStore().getQuantity("Sepatu", "s1");

  it("adds up to the stock and removes again", async () => {
    const wrapper = await open(2);

    await click(wrapper, "Tambah");
    await click(wrapper, "Tambah satu");
    expect(quantity()).toBe(2);
    expect(findButtons(wrapper, "Tambah satu")[0].element.disabled).toBe(true);

    await click(wrapper, "Kurangi satu");
    await click(wrapper, "Kurangi satu");
    expect(quantity()).toBe(0);
    expect(findButtons(wrapper, "Tambah")).toHaveLength(1);
  });

  it("cannot add a product without stock", async () => {
    expect(findButtons(await open(0), "Stok habis")[0].element.disabled).toBe(true);
  });

  it.each(["OWNER", "STAFF", "SUPER_ADMIN"])("offers nothing to %s, who cannot order", async (role) => {
    loginAs(role);

    expect((await open(5)).findAll("button")).toHaveLength(0);
  });
});

describe("ProductPhoto", () => {
  it("shows the photo, and an icon when it is missing or broken", async () => {
    const wrapper = mount(ProductPhoto, { props: { src: "https://cdn.test/a.png" } });
    expect(wrapper.find("img").exists()).toBe(true);

    await wrapper.find("img").trigger("error");
    expect(wrapper.find("img").exists()).toBe(false);

    await wrapper.setProps({ src: "https://cdn.test/b.png" });
    expect(wrapper.find("img").attributes("src")).toBe("https://cdn.test/b.png");
    expect(mount(ProductPhoto).find("img").exists()).toBe(false);
  });
});
