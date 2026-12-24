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
});
