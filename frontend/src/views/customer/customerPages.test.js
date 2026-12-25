import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { flushPromises } from "@vue/test-utils";
import { setLocale } from "../../i18n";
import { api, route, router } from "../../test/mocks";
import {
  answerGet, click, field, findButtons, loginAs, mountPage, ok, pageOf, rejection,
  resetPage, textOf,
} from "../../test/page";
import { useCartStore } from "../../stores/cartStore";
import CartPage from "./CartPage.vue";
import CheckoutPage from "./CheckoutPage.vue";
import ExplorePage from "./ExplorePage.vue";
import OrderHistoryPage from "./OrderHistoryPage.vue";
import ProductDetailPage from "./ProductDetailPage.vue";
import StoreDetailPage from "./StoreDetailPage.vue";

vi.mock("../../services/api", async () => (await import("../../test/mocks")).apiModule);
vi.mock("vue-router", async () => (await import("../../test/mocks")).vueRouterModule);

const storeA = { id: "s1", name: "Toko A", slug: "toko-a", status: "ACTIVE" };
const storeB = { id: "s2", name: "Toko B", slug: "toko-b" };
const shoes = { id: "p1", sku: "SHOE", name: "Sepatu", price: 10000, stockQuantity: 5, imageUrls: [], store: storeA };
const hat = { id: "p2", sku: "HAT", name: "Topi", price: 5000, store: storeB };

beforeEach(() => {
  vi.useFakeTimers({ toFake: ["setTimeout", "clearTimeout"] });
  setLocale("en");
  resetPage("CUSTOMER");
});
afterEach(() => vi.useRealTimers());

const search = async (wrapper, text) => {
  await field(wrapper, "Search products...").setValue(text);
  vi.advanceTimersByTime(400);
  await flushPromises();
};

describe("CartPage", () => {
  it("shows both stores and opens checkout", async () => {
    useCartStore().addItem(shoes, storeA);
    useCartStore().addItem(hat, storeB);
    const wrapper = await mountPage(CartPage);
    expect(textOf(wrapper)).toContain("Rp 15.000");

    await click(wrapper, "Proceed to Checkout");

    expect(router.push).toHaveBeenCalledWith({ name: "checkout" });
  });

  it("removes one item and leaves the other store", async () => {
    const cart = useCartStore();
    cart.addItem(shoes, storeA);
    cart.addItem(hat, storeB);
    const wrapper = await mountPage(CartPage);

    await wrapper.find('[aria-label="Remove Topi"]').trigger("click");

    expect(cart.items.map((i) => i.name)).toEqual(["Sepatu"]);
  });

  it("asks before it removes the products of a store or the whole cart", async () => {
    const cart = useCartStore();
    cart.addItem(shoes, storeA);
    cart.addItem(hat, storeB);
    const wrapper = await mountPage(CartPage);

    await click(wrapper, "Clear Cart");
    await click(wrapper, "Cancel");
    expect(cart.items).toHaveLength(2);

    await click(wrapper, "Remove all");
    await click(wrapper, "Delete");
    expect(cart.items.map((i) => i.name)).toEqual(["Sepatu"]);
  });

  it("shows the price and stock of now, and stops a checkout that would fail", async () => {
    const cart = useCartStore();
    cart.addItem(shoes, storeA);
    cart.updateQuantity("p1", "s1", 3);
    answerGet({ "/api/v1/stores/s1/products/SHOE": { ...shoes, price: 12000, stockQuantity: 2 } });
    const wrapper = await mountPage(CartPage);

    expect(wrapper.text()).toContain("Only 2 left");
    expect(textOf(wrapper)).toContain("Rp 36.000");
    expect(findButtons(wrapper, "Proceed to Checkout")[0].element.disabled).toBe(true);

    await click(wrapper, "Remove one");
    expect(findButtons(wrapper, "Proceed to Checkout")[0].element.disabled).toBe(false);
    expect(textOf(wrapper)).toMatch(/it was Rp\s10\.000/);
  });

  it("sends a guest to login, not to checkout", async () => {
    loginAs(null);
    const wrapper = await mountPage(CartPage);
    expect(findButtons(wrapper, "Proceed to Checkout")).toHaveLength(0);

    await click(wrapper, "Log in");

    expect(router.push).toHaveBeenCalledExactlyOnceWith({ name: "login" });
  });

  it("offers no checkout for an empty cart", async () => {
    const wrapper = await mountPage(CartPage);

    expect(wrapper.text()).toContain("Your cart is empty");
    expect(findButtons(wrapper, "Proceed to Checkout")).toHaveLength(0);
  });
});

describe("CheckoutPage", () => {
  beforeEach(() => {
    loginAs("CUSTOMER", { phone: "0812", address: "Jakarta" });
    useCartStore().addItem(shoes, storeA);
  });

  it("creates one order per store, empties the cart and opens the orders", async () => {
    useCartStore().addItem(hat, storeB);
    api.post.mockResolvedValue(ok({ id: "o1" }));
    const wrapper = await mountPage(CheckoutPage);

    await click(wrapper, "Place Order");
    expect(wrapper.text()).toContain("Your order has been placed");
    expect(wrapper.text()).not.toContain("Your cart is empty");
    await click(wrapper, "View orders");

    const recipient = {
      recipientName: "Budi", phone: "0812", shippingAddress: "Jakarta", notes: undefined,
      idempotencyKey: expect.any(String),
    };
    expect(api.post.mock.calls).toEqual([
      ["/api/v1/orders", { ...recipient, storeId: "s1", items: [{ productId: "p1", quantity: 1 }] }],
      ["/api/v1/orders", { ...recipient, storeId: "s2", items: [{ productId: "p2", quantity: 1 }] }],
    ]);
    expect(useCartStore().isEmpty).toBe(true);
    expect(router.replace).toHaveBeenCalledExactlyOnceWith({ name: "order-history" });
  });

  it("does not order at a price the customer has not seen", async () => {
    const wrapper = await mountPage(CheckoutPage);
    answerGet({ "/api/v1/stores/s1/products/SHOE": { ...shoes, price: 90000 } });
    api.post.mockResolvedValue(ok({ id: "o1" }));

    await click(wrapper, "Place Order");
    expect(api.post).not.toHaveBeenCalled();
    expect(wrapper.text()).toContain("The price or stock has just changed");
    expect(textOf(wrapper)).toMatch(/Rp\s90\.000/);

    await click(wrapper, "Place Order");
    expect(api.post).toHaveBeenCalledTimes(1);
  });

  it("does not order a product that is no longer sold", async () => {
    api.get.mockRejectedValue(rejection("Product not found", 404));
    const wrapper = await mountPage(CheckoutPage);

    expect(wrapper.text()).toContain("no longer sold");
    expect(findButtons(wrapper, "Place Order")[0].element.disabled).toBe(true);
  });

  it("keeps the cart and shows the message when the order is rejected", async () => {
    api.post.mockRejectedValue(rejection("Insufficient stock"));
    const wrapper = await mountPage(CheckoutPage);

    await click(wrapper, "Place Order");

    expect(wrapper.text()).toContain("Insufficient stock");
    expect(wrapper.text()).not.toContain("Your order has been placed");
    expect(useCartStore().totalItems).toBe(1);
  });

  it("does not repeat a placed order when another store fails and the customer retries", async () => {
    useCartStore().addItem(hat, storeB);
    api.post.mockResolvedValueOnce(ok({ id: "o1" })).mockRejectedValueOnce(rejection("Insufficient stock"));
    const wrapper = await mountPage(CheckoutPage);

    await click(wrapper, "Place Order");

    expect(wrapper.text()).toContain("Order placed for Toko A");
    expect(wrapper.text()).toContain("Insufficient stock");
    expect(useCartStore().items.map((item) => item.productId)).toEqual(["p2"]);

    api.post.mockResolvedValue(ok({ id: "o2" }));
    await click(wrapper, "Place Order");

    expect(api.post.mock.calls.map(([, order]) => order.storeId)).toEqual(["s1", "s2", "s2"]);
    expect(useCartStore().isEmpty).toBe(true);
    expect(wrapper.text()).toContain("Your order has been placed");
  });

  it("does not send an order without a phone number", async () => {
    const wrapper = await mountPage(CheckoutPage);

    await field(wrapper, "e.g. 08123456789").setValue(" ");
    await click(wrapper, "Place Order");

    expect(wrapper.text()).toContain("Enter a phone number.");
    expect(document.activeElement).toBe(field(wrapper, "e.g. 08123456789").element);
    expect(api.post).not.toHaveBeenCalled();
  });

  it("does not allow an order with an incomplete profile", async () => {
    loginAs("CUSTOMER", { phone: null, address: null });
    const wrapper = await mountPage(CheckoutPage);

    expect(findButtons(wrapper, "Place Order")[0].element.disabled).toBe(true);
    await click(wrapper, "Update Profile");

    expect(router.push).toHaveBeenCalledWith({ name: "profile" });
  });
});

describe("ExplorePage", () => {
  const url = "/api/v1/products";

  it("shows, searches and adds products to the cart", async () => {
    answerGet({ [url]: pageOf([shoes]) });
    const wrapper = await mountPage(ExplorePage);
    expect(wrapper.text()).toContain("Sepatu");

    await search(wrapper, "sepatu");
    expect(api.get).toHaveBeenLastCalledWith(url, {
      params: { page: 0, size: 20, name: "sepatu", sortByPrice: undefined },
    });
    await click(wrapper, "Add");

    expect(useCartStore().getQuantity("p1", "s1")).toBe(1);
  });

  it("sorts by price from the first page", async () => {
    answerGet({ [url]: pageOf([shoes]) });
    const wrapper = await mountPage(ExplorePage);

    await wrapper.find("select").setValue("asc");
    await flushPromises();

    expect(api.get.mock.lastCall[1].params).toMatchObject({ page: 0, sortByPrice: "asc" });
  });

  it("opens the next page and stops at the last page", async () => {
    answerGet({ [url]: pageOf([shoes], 40) });
    const wrapper = await mountPage(ExplorePage);
    const [previous, next] = wrapper.findAll("button").slice(-2);
    expect(previous.element.disabled).toBe(true);

    await next.trigger("click");
    await flushPromises();

    expect(api.get.mock.lastCall[1].params.page).toBe(1);
    expect(wrapper.findAll("button").at(-1).element.disabled).toBe(true);
  });

  it("shows the error when loading fails", async () => {
    api.get.mockRejectedValue(rejection("Server error", 500));

    expect((await mountPage(ExplorePage)).text()).toContain("Server error");
  });

  it("does not let a guest add to the cart", async () => {
    loginAs(null);
    answerGet({ [url]: pageOf([shoes]) });
    const wrapper = await mountPage(ExplorePage);

    expect(findButtons(wrapper, "Add")).toHaveLength(0);
    await click(wrapper, "Log in to buy");

    expect(router.push).toHaveBeenCalledExactlyOnceWith({ name: "login" });
    expect(useCartStore().items).toEqual([]);
  });
});

describe("StoreDetailPage", () => {
  const storeUrl = "/api/v1/stores/toko-a";
  const productsUrl = "/api/v1/stores/s1/products";

  beforeEach(() => {
    resetPage("CUSTOMER", { slug: "toko-a" });
  });

  it("shows the store, searches its products and adds one to the cart", async () => {
    answerGet({ [storeUrl]: storeA, [productsUrl]: pageOf([{ ...shoes, store: undefined }]) });
    const wrapper = await mountPage(StoreDetailPage);
    expect(wrapper.text()).toContain("Toko A");
    expect(wrapper.text()).not.toContain("html");

    await search(wrapper, "sepatu");
    expect(api.get).toHaveBeenLastCalledWith(productsUrl, { params: { page: 0, size: 20, name: "sepatu" } });
    await click(wrapper, "Add");

    expect(useCartStore().items[0]).toMatchObject({ productId: "p1", storeId: "s1", quantity: 1 });
  });

  it("does not ask for products when the store does not exist", async () => {
    api.get.mockRejectedValue(rejection("Store not found", 404));
    const wrapper = await mountPage(StoreDetailPage);

    expect(wrapper.text()).toContain("Store not found");
    expect(api.get).toHaveBeenCalledTimes(1);
    await click(wrapper, "Back to Explore");

    expect(router.push).toHaveBeenCalledWith({ name: "explore" });
  });
});

describe("ProductDetailPage", () => {
  const storeUrl = "/api/v1/stores/toko-a";
  const productUrl = "/api/v1/stores/s1/products/SHOE";

  beforeEach(() => resetPage("CUSTOMER", { storeSlug: "toko-a", sku: "SHOE" }));

  const addButton = (wrapper) => wrapper.findAll("button").find((b) => /add to cart/i.test(b.text()));

  it("shows the product and adds it to the cart", async () => {
    answerGet({ [storeUrl]: storeA, [productUrl]: shoes });
    const wrapper = await mountPage(ProductDetailPage);
    expect(textOf(wrapper)).toContain("5 available");

    await addButton(wrapper).trigger("click");

    expect(useCartStore().getQuantity("p1", "s1")).toBe(1);
  });

  it("cannot be added when out of stock", async () => {
    answerGet({ [storeUrl]: storeA, [productUrl]: { ...shoes, stockQuantity: 0 } });
    const wrapper = await mountPage(ProductDetailPage);

    expect(findButtons(wrapper, "Out of Stock")[0].element.disabled).toBe(true);
    expect(addButton(wrapper)).toBeUndefined();
  });

  it("says that a product does not exist, without a retry", async () => {
    api.get.mockResolvedValueOnce(ok(storeA)).mockRejectedValueOnce(rejection("Product not found", 404));
    const wrapper = await mountPage(ProductDetailPage);

    expect(wrapper.text()).toContain("Product not found");
    expect(wrapper.find('[role="alert"]').exists()).toBe(false);
  });

  it("does not say so when the server fails, and tries again", async () => {
    api.get.mockRejectedValueOnce(rejection("Server error", 500));
    const wrapper = await mountPage(ProductDetailPage);
    expect(wrapper.text()).not.toContain("Product not found");

    answerGet({ [storeUrl]: storeA, [productUrl]: shoes });
    await click(wrapper, "Try again");

    expect(wrapper.text()).toContain("Sepatu");
  });

  it("goes back in the app, or to Explore when the page was opened from a link", async () => {
    answerGet({ [storeUrl]: storeA, [productUrl]: shoes });
    const wrapper = await mountPage(ProductDetailPage);

    await click(wrapper, "Go back");
    expect(router.back).not.toHaveBeenCalled();
    expect(router.push).toHaveBeenCalledExactlyOnceWith({ name: "explore" });

    window.history.replaceState({ back: "/explore?q=sepatu" }, "");
    await click(wrapper, "Go back");
    window.history.replaceState(null, "");
    expect(router.back).toHaveBeenCalledTimes(1);
  });

  it("shows the photo that is chosen", async () => {
    const imageUrls = ["https://cdn.test/a.png", "https://cdn.test/b.png"];
    answerGet({ [storeUrl]: storeA, [productUrl]: { ...shoes, imageUrls } });
    const wrapper = await mountPage(ProductDetailPage);
    expect(wrapper.find("img").attributes("src")).toBe(imageUrls[0]);

    await wrapper.find('[aria-label="Image 2"]').trigger("click");

    expect(wrapper.find("img").attributes("src")).toBe(imageUrls[1]);
  });
});

describe("OrderHistoryPage", () => {
  const url = "/api/v1/orders";
  const order = (id, status) => ({
    id, status, orderNumber: `ORD-${id}`, createdAt: "2026-08-17T10:00:00", totalAmount: 10000, store: storeA, items: [],
  });

  it("shows the orders and cancels one", async () => {
    answerGet({ [url]: pageOf([order("1", "PENDING")]) });
    api.delete.mockResolvedValue(ok(order("1", "CANCELLED")));
    const wrapper = await mountPage(OrderHistoryPage);
    expect(wrapper.text()).toContain("ORD-1");

    await click(wrapper, "Cancel");
    await click(wrapper, "Cancel order");

    expect(api.delete).toHaveBeenCalledExactlyOnceWith("/api/v1/orders/1");
    expect(wrapper.text()).toContain("Cancelled");
  });

  it("does not offer cancel for a shipped or delivered order", async () => {
    answerGet({ [url]: pageOf([order("1", "SHIPPED"), order("2", "DELIVERED")]) });

    expect(findButtons(await mountPage(OrderHistoryPage), "Cancel")).toHaveLength(0);
  });

  it("shows the message when the server refuses to cancel", async () => {
    answerGet({ [url]: pageOf([order("1", "PENDING")]) });
    api.delete.mockRejectedValue(rejection("Order cannot be cancelled"));
    const wrapper = await mountPage(OrderHistoryPage);

    await click(wrapper, "Cancel");
    await click(wrapper, "Cancel order");

    expect(wrapper.text()).toContain("Order cannot be cancelled");
    expect(wrapper.text()).toContain("ORD-1");
    expect(wrapper.text()).not.toContain("Cancelled");
  });

  it("keeps the order when the customer changes their mind", async () => {
    answerGet({ [url]: pageOf([order("1", "PENDING")]) });
    const wrapper = await mountPage(OrderHistoryPage);

    await click(wrapper, "Cancel");
    await click(wrapper, "Keep order");

    expect(api.delete).not.toHaveBeenCalled();
    expect(wrapper.find("dialog").exists()).toBe(false);
  });

  it("shows the store and the tracking number in the detail, without a submit button", async () => {
    answerGet({ [url]: pageOf([{ ...order("1", "SHIPPED"), trackingNumber: "JNE-1", shippingAddress: "Bandung" }]) });
    const wrapper = await mountPage(OrderHistoryPage);

    await click(wrapper, "Detail");

    const dialog = wrapper.find("dialog");
    for (const text of ["ORD-1", "Toko A", "JNE-1", "Bandung", "Shipped"]) expect(dialog.text()).toContain(text);
    expect(dialog.findAll("button").map(textOf)).toEqual(["Close"]);
  });
});

describe("empty product lists", () => {
  const products = "/api/v1/products";

  it("ExplorePage tells no result apart from no products and clears the search", async () => {
    answerGet({ [products]: pageOf([]) });
    const wrapper = await mountPage(ExplorePage);
    expect(wrapper.text()).toContain("No products yet");

    await search(wrapper, "xyz");
    expect(wrapper.text()).toContain("No matches");
    await click(wrapper, "Clear filters");

    expect(api.get.mock.lastCall[1].params).toMatchObject({ page: 0, name: undefined });
    expect(wrapper.text()).toContain("No products yet");
  });

  it("StoreDetailPage does not say a store is empty when its products failed to load", async () => {
    route.params = { slug: "toko-a" };
    api.get.mockResolvedValueOnce(ok(storeA)).mockRejectedValueOnce(rejection("Server error", 500));
    const wrapper = await mountPage(StoreDetailPage);

    expect(wrapper.find('[role="alert"]').text()).toContain("Server error");
    expect(wrapper.text()).not.toContain("No products yet");

    api.get.mockResolvedValueOnce(ok(pageOf([shoes])));
    await click(wrapper, "Try again");
    expect(wrapper.text()).toContain("Sepatu");
  });
});
