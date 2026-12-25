import { defineStore } from "pinia";
import { ref, computed, watch } from "vue";
import api from "../services/api";
import { API_ENDPOINTS } from "../utils/constants";
import { useAuthStore } from "./auth";

const storageKey = (userId) => `retailhub.cart.${userId}`;

const readCart = (userId) => {
  if (!userId) return [];
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey(userId)));
    return Array.isArray(saved) ? saved : [];
  } catch {
    return []; // blocked storage or broken content
  }
};

/** Why this cart item cannot be ordered: "gone", "soldOut", "tooMany" or null. */
export const problemOf = (item) => {
  if (item.available === false) return "gone";
  if (item.stock === 0) return "soldOut";
  return item.quantity > item.stock ? "tooMany" : null;
};

export const useCartStore = defineStore("cart", () => {
  // =========================================================================
  // State
  // =========================================================================

  // Cart items
  const items = ref([]);

  // Kept in the browser per account, so it survives a refresh, an ended session and a logout,
  // and the next account on this computer does not get it
  const authStore = useAuthStore();
  const userId = computed(() => authStore.user?.id);
  watch(userId, (id) => { items.value = readCart(id); }, { immediate: true, flush: "sync" });
  watch(items, (list) => {
    if (!userId.value) return;
    try {
      localStorage.setItem(storageKey(userId.value), JSON.stringify(list));
    } catch {
      // Blocked or full storage: the cart still works until the page closes
    }
  }, { deep: true, flush: "sync" });
  // Changed in another tab, so this tab does not order or save an old cart
  window.addEventListener("storage", (event) => {
    if (userId.value && event.key === storageKey(userId.value)) items.value = readCart(userId.value);
  });

  // =========================================================================
  // Getters
  // =========================================================================

  // Total item count
  const totalItems = computed(() =>
    items.value.reduce((sum, item) => sum + item.quantity, 0)
  );

  // Total price
  const totalPrice = computed(() =>
    items.value.reduce((sum, item) => sum + item.price * item.quantity, 0)
  );

  // Is the cart empty or not?
  const isEmpty = computed(() => items.value.length === 0);

  const hasProblem = computed(() => items.value.some(problemOf));

  // Group items by store — for display and checkout
  const cartByStore = computed(() => {
    const grouped = {};
    items.value.forEach((item) => {
      if (!grouped[item.storeId]) {
        grouped[item.storeId] = {
          storeId: item.storeId,
          storeName: item.storeName,
          storeSlug: item.storeSlug,
          items: [],
          subtotal: 0,
        };
      }
      grouped[item.storeId].items.push(item);
      grouped[item.storeId].subtotal += item.price * item.quantity;
    });
    return grouped;
  });

  // List store groups sebagai array
  const cartStores = computed(() => Object.values(cartByStore.value));

  // =========================================================================
  // Actions
  // =========================================================================

  // Add item to cart
  function addItem(product, store) {
    const existing = items.value.find(
      (i) => i.productId === product.id && i.storeId === store.id
    );

    if (existing) {
      existing.quantity += 1;
    } else {
      items.value.push({
        productId: product.id,
        sku: product.sku,
        name: product.name,
        price: product.price,
        stock: product.stockQuantity,
        quantity: 1,
        storeId: store.id,
        storeName: store.name,
        storeSlug: store.slug,
        imageUrl: product.imageUrls?.[0] || null,
      });
    }
  }

  // Update quantity item
  function updateQuantity(productId, storeId, quantity) {
    const item = items.value.find(
      (i) => i.productId === productId && i.storeId === storeId
    );
    if (!item) return;

    if (quantity <= 0) {
      removeItem(productId, storeId);
    } else {
      item.quantity = quantity;
    }
  }

  // Get the price and stock of now. Returns true when the customer has to look again.
  // shortcut: one request per product, needs an endpoint for many products when carts get large
  async function refresh() {
    const changes = await Promise.all(items.value.map(async (item) => {
      let product = null;
      try {
        product = (await api.get(API_ENDPOINTS.PRODUCTS.BY_SKU(item.storeId, item.sku))).data.data;
      } catch (err) {
        if (err.response?.status !== 404) return false; // not known now, the server checks the order again
      }
      const oldProblem = problemOf(item);
      const oldPrice = item.price;
      item.available = product?.id === item.productId;
      if (item.available) {
        item.name = product.name;
        item.price = product.price;
        item.stock = product.stockQuantity;
        item.imageUrl = product.imageUrls?.[0] || null;
      }
      const priceChanged = item.price !== oldPrice;
      item.oldPrice = priceChanged ? oldPrice : null;
      const problem = problemOf(item);
      return priceChanged || (!!problem && problem !== oldProblem);
    }));
    return changes.some(Boolean);
  }

  // Remove an item from the cart
  function removeItem(productId, storeId) {
    items.value = items.value.filter(
      (i) => !(i.productId === productId && i.storeId === storeId)
    );
  }

  // Remove all items from a specific store
  function removeStoreItems(storeId) {
    items.value = items.value.filter((i) => i.storeId !== storeId);
  }

  // Clear cart
  function clearCart() {
    items.value = [];
  }

  // Check if the product is already in the cart
  function isInCart(productId, storeId) {
    return items.value.some(
      (i) => i.productId === productId && i.storeId === storeId
    );
  }

  // Select the product quantity in the cart
  function getQuantity(productId, storeId) {
    const item = items.value.find(
      (i) => i.productId === productId && i.storeId === storeId
    );
    return item?.quantity || 0;
  }

  return {
    // State
    items,

    // Getters
    totalItems,
    totalPrice,
    isEmpty,
    hasProblem,
    cartByStore,
    cartStores,

    // Actions
    addItem,
    updateQuantity,
    refresh,
    removeItem,
    removeStoreItems,
    clearCart,
    isInCart,
    getQuantity,
  };
});