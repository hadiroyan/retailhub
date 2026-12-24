import { beforeEach, describe, expect, it, vi } from "vitest";
import { createPinia, setActivePinia } from "pinia";
import { orderService } from "../services/orderService";
import { storeService } from "../services/storeService";
import { supplierService } from "../services/supplierService";
import { useOrderStore } from "./orderStore";
import { useStoreStore } from "./storeStore";
import { useSupplierStore } from "./supplierStore";

vi.mock("../services/orderService");
vi.mock("../services/storeService");
vi.mock("../services/supplierService");

const old = () => ({ id: "1", name: "old" });
const other = () => ({ id: "2", name: "other" });
const saved = { id: "1", name: "saved" };
const failure = { response: { data: { message: "Rejected by server" } } };

// Each row: [action, service function, arguments, list state, total state]
const stores = {
  orderStore: {
    use: useOrderStore,
    service: orderService,
    list: [
      ["fetchOrders", "listOrders", [0, 10], "orders", "totalOrders"],
      ["fetchStoreOrders", "listStoreOrders", ["s1", {}], "storeOrders", "totalStoreOrders"],
    ],
    create: [["createOrder", "createOrder", [{}], "orders", "totalOrders"]],
    update: [
      ["cancelOrder", "cancelOrder", ["1"], "orders", "totalOrders"],
      ["updateOrderStatus", "updateOrderStatus", ["s1", "1", {}], "storeOrders", "totalStoreOrders"],
    ],
    remove: [],
  },
  storeStore: {
    use: useStoreStore,
    service: storeService,
    list: [
      ["fetchStores", "listStores", [0, 10], "stores", "totalStores"],
      ["fetchEmployees", "listEmployees", ["s1"], "employees", "totalEmployees"],
      ["fetchCategories", "listCategories", ["s1"], "categories", "totalCategories"],
      ["fetchProducts", "listProducts", ["s1"], "products", "totalProducts"],
      ["fetchInternalProducts", "getInternalProducts", ["s1"], "products", "totalProducts"],
    ],
    create: [
      ["createStore", "createStore", [{}], "stores", "totalStores"],
      ["createEmployee", "createEmployee", ["s1", {}], "employees", "totalEmployees"],
      ["createCategory", "createCategory", ["s1", {}], "categories", "totalCategories"],
      ["createProduct", "createProduct", ["s1", {}], "products", "totalProducts"],
    ],
    update: [
      ["updateStore", "updateStore", ["1", {}], "stores", "totalStores"],
      ["updateStoreStatus", "updateStoreStatus", ["1", "CLOSED"], "stores", "totalStores"],
      ["updateEmployeeRole", "updateEmployeeRole", ["s1", "1", {}], "employees", "totalEmployees"],
      ["updateCategory", "updateCategory", ["s1", "1", {}], "categories", "totalCategories"],
      ["updateProduct", "updateProduct", ["s1", "1", {}], "products", "totalProducts"],
      ["uploadProductImage", "uploadProductImage", ["s1", "1", {}], "products", "totalProducts"],
      ["deleteProductImage", "deleteProductImage", ["s1", "1", "products/a"], "products", "totalProducts"],
    ],
    remove: [
      ["deleteStore", "deleteStore", ["1"], "stores", "totalStores"],
      ["removeEmployee", "removeEmployee", ["s1", "1"], "employees", "totalEmployees"],
      ["deleteCategory", "deleteCategory", ["s1", "1"], "categories", "totalCategories"],
      ["deleteProduct", "deleteProduct", ["s1", "1"], "products", "totalProducts"],
    ],
  },
  supplierStore: {
    use: useSupplierStore,
    service: supplierService,
    list: [
      ["fetchSuppliers", "listSuppliers", ["s1"], "suppliers", "totalSuppliers"],
      ["fetchPurchaseOrders", "listPurchaseOrders", ["s1"], "purchaseOrders", "totalPurchaseOrders"],
    ],
    create: [
      ["createSupplier", "createSupplier", ["s1", {}], "suppliers", "totalSuppliers"],
      ["createPurchaseOrder", "createPurchaseOrder", ["s1", {}], "purchaseOrders", "totalPurchaseOrders"],
    ],
    update: [
      ["updateSupplier", "updateSupplier", ["s1", "1", {}], "suppliers", "totalSuppliers"],
      ["updatePurchaseOrderStatus", "updatePurchaseOrderStatus", ["s1", "1", {}],
        "purchaseOrders", "totalPurchaseOrders"],
    ],
    remove: [["deleteSupplier", "deleteSupplier", ["s1", "1"], "suppliers", "totalSuppliers"]],
  },
};

describe.each(Object.entries(stores))("%s", (_, { use, service, list, create, update, remove }) => {
  let store;

  beforeEach(() => {
    vi.resetAllMocks();
    setActivePinia(createPinia());
    store = use();
  });

  const fill = (listState, totalState) => {
    store[listState] = [old(), other()];
    store[totalState] = 2;
  };

  it.each(list)("%s loads the list and the total", async (action, fn, args, listState, totalState) => {
    service[fn].mockResolvedValue({ data: { content: [saved], totalElements: 7 } });

    await store[action](...args);

    expect(store[listState]).toEqual([saved]);
    expect(store[totalState]).toBe(7);
    expect(store.loading).toBe(false);
  });

  it.each(list)("%s keeps the old list and sets the error on failure", async (action, fn, args, listState, totalState) => {
    fill(listState, totalState);
    service[fn].mockRejectedValue(failure);

    await store[action](...args);

    expect(store[listState]).toEqual([old(), other()]);
    expect(store[totalState]).toBe(2);
    expect(store.error).toBe("Rejected by server");
    expect(store.loading).toBe(false);
  });

  it.each(create)("%s puts the new item first", async (action, fn, args, listState, totalState) => {
    fill(listState, totalState);
    const created = { id: "3", name: "new" };
    service[fn].mockResolvedValue({ data: created });

    await expect(store[action](...args)).resolves.toEqual(created);

    expect(store[listState]).toEqual([created, old(), other()]);
    expect(store[totalState]).toBe(3);
  });

  it.each(update)("%s replaces only the changed item", async (action, fn, args, listState, totalState) => {
    fill(listState, totalState);
    service[fn].mockResolvedValue({ data: saved });

    await expect(store[action](...args)).resolves.toEqual(saved);

    expect(service[fn]).toHaveBeenCalledExactlyOnceWith(...args);
    expect(store[listState]).toEqual([saved, other()]);
    expect(store[totalState]).toBe(2);
  });

  it.runIf(remove.length).each(remove)("%s removes only that item", async (action, fn, args, listState, totalState) => {
    fill(listState, totalState);
    service[fn].mockResolvedValue({});

    await store[action](...args);

    expect(store[listState]).toEqual([other()]);
    expect(store[totalState]).toBe(1);
  });

  it.each([...create, ...update, ...remove])(
    "%s throws and leaves the data unchanged on failure",
    async (action, fn, args, listState, totalState) => {
      fill(listState, totalState);
      service[fn].mockRejectedValue(failure);

      await expect(store[action](...args)).rejects.toBe(failure);

      expect(store[listState]).toEqual([old(), other()]);
      expect(store[totalState]).toBe(2);
      // `error` replaces the whole list on the page, so only a failed load may set it
      expect(store.error).toBeNull();
      expect(store.loading).toBe(false);
    },
  );

  it("clearError removes the error and keeps the data", () => {
    const [, , , listState, totalState] = list[0];
    fill(listState, totalState);
    store.error = "Failed";

    store.clearError();

    expect(store.error).toBeNull();
    expect(store[listState]).toHaveLength(2);
  });
});

describe("createOrder idempotency key", () => {
  const order = (quantity) => ({ storeId: "s1", items: [{ productId: "p1", quantity }] });
  const sentKeys = () => orderService.createOrder.mock.calls.map(([data]) => data.idempotencyKey);
  let store;

  beforeEach(() => {
    vi.resetAllMocks();
    setActivePinia(createPinia());
    store = useOrderStore();
  });

  it("is the same when the same order is retried after a failure", async () => {
    orderService.createOrder.mockRejectedValueOnce(failure).mockResolvedValue({ data: saved });

    await expect(store.createOrder(order(1))).rejects.toBe(failure);
    await store.createOrder(order(1));

    const [first, second] = sentKeys();
    expect(first).toMatch(/^[0-9a-f-]{36}$/);
    expect(second).toBe(first);
  });

  it("is new for a changed order and for the same order after a success", async () => {
    orderService.createOrder.mockRejectedValueOnce(failure).mockResolvedValue({ data: saved });

    await expect(store.createOrder(order(1))).rejects.toBe(failure);
    await store.createOrder(order(2));
    await store.createOrder(order(2));

    expect(new Set(sentKeys()).size).toBe(3);
  });
});

describe("single item actions", () => {
  // [use, service, action, service function, arguments, state that holds the item]
  const rows = [
    ["fetchOrder", useOrderStore, orderService, "getOrder", ["1"], "currentOrder"],
    ["fetchStoreBySlug", useStoreStore, storeService, "getStoreBySlug", ["toko"], "activeStore"],
    ["fetchSupplier", useSupplierStore, supplierService, "getSupplier", ["s1", "1"], "currentSupplier"],
    ["fetchPurchaseOrder", useSupplierStore, supplierService, "getPurchaseOrder", ["s1", "1"], "currentPurchaseOrder"],
  ];

  beforeEach(() => {
    vi.resetAllMocks();
    setActivePinia(createPinia());
  });

  it.each(rows)("%s stores the item", async (action, use, service, fn, args, state) => {
    const store = use();
    service[fn].mockResolvedValue({ data: saved });

    await store[action](...args);

    expect(store[state]).toEqual(saved);
  });

  it.each(rows)("%s sets the error and stores nothing on failure", async (action, use, service, fn, args, state) => {
    const store = use();
    service[fn].mockRejectedValue(failure);

    await store[action](...args);

    expect(store[state]).toBeNull();
    expect(store.error).toBe("Rejected by server");
  });

  // [action, use, service, arguments, state that holds the open item]
  const openItem = [
    ["cancelOrder", useOrderStore, orderService, ["1"], "currentOrder"],
    ["updateOrderStatus", useOrderStore, orderService, ["s1", "1", {}], "currentOrder"],
    ["updateStore", useStoreStore, storeService, ["1", {}], "activeStore"],
    ["updateStoreStatus", useStoreStore, storeService, ["1", "CLOSED"], "activeStore"],
    ["updatePurchaseOrderStatus", useSupplierStore, supplierService, ["s1", "1", {}], "currentPurchaseOrder"],
  ];

  it.each(openItem)("%s also refreshes the open item", async (action, use, service, args, state) => {
    const store = use();
    store[state] = old();
    service[action].mockResolvedValue({ data: saved });

    await store[action](...args);

    expect(store[state]).toEqual(saved);
  });

  it.each(openItem)("%s does not replace another open item", async (action, use, service, args, state) => {
    const store = use();
    store[state] = other();
    service[action].mockResolvedValue({ data: saved });

    await store[action](...args);

    expect(store[state]).toEqual(other());
  });

  it.each([
    ["clearCurrentOrder", useOrderStore, "currentOrder", "orders"],
    ["clearCurrentSupplier", useSupplierStore, "currentSupplier", "suppliers"],
    ["clearCurrentPurchaseOrder", useSupplierStore, "currentPurchaseOrder", "purchaseOrders"],
  ])("%s closes the item and keeps the list", (action, use, state, listState) => {
    const store = use();
    store[state] = old();
    store[listState] = [old()];

    store[action]();

    expect(store[state]).toBeNull();
    expect(store[listState]).toEqual([old()]);
  });
});

describe("storeStore, other actions", () => {
  let store;

  beforeEach(() => {
    vi.resetAllMocks();
    setActivePinia(createPinia());
    store = useStoreStore();
  });

  it("setActiveStore selects and clears the store", () => {
    store.setActiveStore(old());
    expect(store.activeStore).toEqual(old());

    store.setActiveStore(null);
    expect(store.activeStore).toBeNull();
  });

  it("fetchProductDetail returns the product", async () => {
    storeService.getProductDetail.mockResolvedValue({ data: saved });

    await expect(store.fetchProductDetail("s1", "SKU")).resolves.toEqual(saved);
  });

  it("fetchProductDetail throws and sets the error on failure", async () => {
    storeService.getProductDetail.mockRejectedValue(failure);

    await expect(store.fetchProductDetail("s1", "SKU")).rejects.toBe(failure);

    expect(store.error).toBe("Rejected by server");
  });

  it("fetchLowStockCount stores the count of the whole store", async () => {
    storeService.getLowStockCount.mockResolvedValue({ data: 12 });

    await store.fetchLowStockCount("s1");

    expect(store.lowStockProducts).toBe(12);
  });

  it("fetchLowStockCount sets the error on failure", async () => {
    storeService.getLowStockCount.mockRejectedValue(failure);

    await store.fetchLowStockCount("s1");

    expect(store.lowStockProducts).toBe(0);
    expect(store.error).toBe("Rejected by server");
  });
});
