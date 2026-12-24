import { beforeEach, describe, expect, it } from "vitest";
import { createPinia, setActivePinia } from "pinia";
import { useCartStore } from "./cartStore";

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
