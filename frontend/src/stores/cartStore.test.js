import { beforeEach, describe, expect, it, vi } from "vitest";
import { createPinia, setActivePinia } from "pinia";
import { api } from "../test/mocks";
import { useAuthStore } from "./auth";
import { problemOf, useCartStore } from "./cartStore";

vi.mock("../services/api", async () => (await import("../test/mocks")).apiModule);

const storeA = { id: "store-a", name: "Store A", slug: "store-a" };
const storeB = { id: "store-b", name: "Store B", slug: "store-b" };
const coffee = { id: "p1", sku: "COF", name: "Coffee", price: 10000 };
const tea = { id: "p2", sku: "TEA", name: "Tea", price: 5000 };

describe("cartStore", () => {
  let cart;

  beforeEach(() => {
    setActivePinia(createPinia());
    cart = useCartStore();
  });

  it("increases quantity when the same product is added again", () => {
    cart.addItem(coffee, storeA);
    cart.addItem(coffee, storeA);

    expect(cart.items).toHaveLength(1);
    expect(cart.getQuantity("p1", "store-a")).toBe(2);
    expect(cart.totalItems).toBe(2);
    expect(cart.totalPrice).toBe(20000);
  });

  it("groups items and subtotals per store", () => {
    cart.addItem(coffee, storeA);
    cart.addItem(tea, storeB);
    cart.updateQuantity("p2", "store-b", 3);

    expect(cart.cartStores).toHaveLength(2);
    expect(cart.cartByStore["store-a"].subtotal).toBe(10000);
    expect(cart.cartByStore["store-b"].subtotal).toBe(15000);
    expect(cart.totalPrice).toBe(25000);
  });

  it("removes the item when quantity drops to zero", () => {
    cart.addItem(coffee, storeA);
    cart.updateQuantity("p1", "store-a", 0);

    expect(cart.isEmpty).toBe(true);
  });

  it("removes only the items of the given store", () => {
    cart.addItem(coffee, storeA);
    cart.addItem(tea, storeB);
    cart.removeStoreItems("store-a");

    expect(cart.isInCart("p1", "store-a")).toBe(false);
    expect(cart.isInCart("p2", "store-b")).toBe(true);
  });

  it("copies the product data that checkout needs", () => {
    cart.addItem({ ...coffee, imageUrls: ["https://cdn.test/a.png"] }, storeA);

    expect(cart.items[0]).toEqual({
      productId: "p1",
      sku: "COF",
      name: "Coffee",
      price: 10000,
      quantity: 1,
      storeId: "store-a",
      storeName: "Store A",
      storeSlug: "store-a",
      imageUrl: "https://cdn.test/a.png",
    });
  });

  it("does not merge the same product from different stores", () => {
    cart.addItem(coffee, storeA);
    cart.addItem(coffee, storeB);

    expect(cart.items).toHaveLength(2);
    expect(cart.getQuantity("p1", "store-a")).toBe(1);
  });

  it("ignores a quantity change for a product that is not in the cart", () => {
    cart.addItem(coffee, storeA);
    cart.updateQuantity("p1", "store-b", 5);

    expect(cart.totalItems).toBe(1);
  });

  it("removes one item", () => {
    cart.addItem(coffee, storeA);
    cart.addItem(tea, storeA);
    cart.removeItem("p1", "store-a");

    expect(cart.items.map((i) => i.productId)).toEqual(["p2"]);
  });

  it("keeps the cart when the item or store to remove is unknown", () => {
    cart.addItem(coffee, storeA);
    cart.removeItem("p1", "store-b");
    cart.removeStoreItems("store-b");

    expect(cart.items).toHaveLength(1);
  });

  it("clears every store", () => {
    cart.addItem(coffee, storeA);
    cart.addItem(tea, storeB);
    cart.clearCart();

    expect(cart.isEmpty).toBe(true);
    expect(cart.totalPrice).toBe(0);
  });

  it("can clear an empty cart", () => {
    cart.clearCart();

    expect(cart.items).toEqual([]);
  });

  it("returns zero quantity for a product that is not in the cart", () => {
    expect(cart.getQuantity("p1", "store-a")).toBe(0);
  });
});

describe("cartStore, kept in the browser", () => {
  /** The same browser after a full page load. */
  const openAs = (id) => {
    setActivePinia(createPinia());
    useAuthStore().user = id && { id, roles: ["CUSTOMER"] };
    return useCartStore();
  };

  beforeEach(() => localStorage.clear());

  it("is still there after a refresh, also when the session ended", () => {
    const cart = openAs("budi");
    cart.addItem(coffee, storeA);
    cart.updateQuantity("p1", "store-a", 3);
    useAuthStore().resetAuth();
    expect(cart.isEmpty).toBe(true);

    expect(openAs("budi").getQuantity("p1", "store-a")).toBe(3);
  });

  it("is not shown to a guest or another account", () => {
    openAs("budi").addItem(coffee, storeA);

    expect(openAs(null).isEmpty).toBe(true);
    expect(openAs("sari").isEmpty).toBe(true);
  });

  it("comes back at login without a page load", () => {
    openAs("budi").addItem(coffee, storeA);
    const cart = openAs(null);

    useAuthStore().user = { id: "budi", roles: ["CUSTOMER"] };

    expect(cart.totalItems).toBe(1);
  });

  it("follows a change in another tab", () => {
    const cart = openAs("budi");
    cart.addItem(coffee, storeA);
    localStorage.setItem("retailhub.cart.budi", "[]");

    window.dispatchEvent(new StorageEvent("storage", { key: "retailhub.cart.budi" }));

    expect(cart.isEmpty).toBe(true);
  });

  it.each(["{broken", "null", '"text"'])("starts empty when the saved cart is %s", (saved) => {
    localStorage.setItem("retailhub.cart.budi", saved);

    expect(openAs("budi").items).toEqual([]);
  });
});

describe("cartStore.refresh", () => {
  let cart;
  const answer = (product) => api.get.mockResolvedValue({ data: { data: { ...coffee, stockQuantity: 5, ...product } } });

  beforeEach(() => {
    vi.resetAllMocks();
    setActivePinia(createPinia());
    cart = useCartStore();
    cart.addItem({ ...coffee, stockQuantity: 5 }, storeA);
  });

  it("does not ask the customer to look again when nothing changed", async () => {
    answer({});

    expect(await cart.refresh()).toBe(false);
    expect(api.get).toHaveBeenCalledExactlyOnceWith("/api/v1/stores/store-a/products/COF");
    expect(cart.hasProblem).toBe(false);
  });

  it("takes over a new price once", async () => {
    answer({ price: 12000 });

    expect(await cart.refresh()).toBe(true);
    expect(cart.items[0]).toMatchObject({ price: 12000, oldPrice: 10000 });
    expect(await cart.refresh()).toBe(false);
  });

  it.each([
    ["soldOut", { stockQuantity: 0 }],
    ["tooMany", { stockQuantity: 1 }],
    ["gone", { id: "other" }],
  ])("reports %s", async (problem, product) => {
    cart.updateQuantity("p1", "store-a", 2);
    answer(product);

    expect(await cart.refresh()).toBe(true);
    expect(problemOf(cart.items[0])).toBe(problem);
    expect(cart.hasProblem).toBe(true);
  });

  it("reports a product that no longer exists, but not a server failure", async () => {
    api.get.mockRejectedValue({ response: { status: 500 } });
    expect(await cart.refresh()).toBe(false);
    expect(cart.hasProblem).toBe(false);

    api.get.mockRejectedValue({ response: { status: 404 } });
    expect(await cart.refresh()).toBe(true);
    expect(problemOf(cart.items[0])).toBe("gone");
  });
});
