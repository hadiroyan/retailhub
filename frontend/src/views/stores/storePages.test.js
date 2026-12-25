import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { flushPromises, RouterLinkStub } from "@vue/test-utils";
import { setLocale } from "../../i18n";
import { api, route, router } from "../../test/mocks";
import {
  answerGet, click, field, findButtons, mountPage, ok, pageOf, rejection,
  resetPage, submit, textOf,
} from "../../test/page";
import { useOrderStore } from "../../stores/orderStore";
import { useStoreStore } from "../../stores/storeStore";
import { useSupplierStore } from "../../stores/supplierStore";
import CategoryListPage from "./CategoryListPage.vue";
import CreateStorePage from "./CreateStorePage.vue";
import EditStorePage from "./EditStorePage.vue";
import EmployeeListPage from "./EmployeeListPage.vue";
import ProductListPage from "./ProductListPage.vue";
import PurchaseOrderListPage from "./PurchaseOrderListPage.vue";
import StoreDashboardPage from "./StoreDashboardPage.vue";
import StoreOrderListPage from "./StoreOrderListPage.vue";
import StoreSettingPage from "./StoreSettingPage.vue";
import SupplierListPage from "./SupplierListPage.vue";

vi.mock("../../services/api", async () => (await import("../../test/mocks")).apiModule);
vi.mock("vue-router", async () => (await import("../../test/mocks")).vueRouterModule);

const S = "/api/v1/stores/s1";
const createdAt = "2026-08-17T10:00:00";
const store = { id: "s1", name: "Toko A", slug: "toko-a", status: "ACTIVE", address: "Jakarta", phone: "0812", email: "a@mail.com" };
const supplier = { id: "x1", name: "PT Maju", contactPerson: "Sari", phone: "0812", email: null, address: null, notes: null };
const category = { id: "c1", name: "Sepatu", slug: "sepatu", productCount: 2, children: [{ id: "c2", name: "Sandal", slug: "sandal", description: "Santai" }] };
const employee = { id: "u1", fullName: "Rina", email: "rina@mail.com", role: "STAFF" };
const product = {
  id: "p1", sku: "SHOE", name: "Boots", price: 10000, stockQuantity: 5, minStockLevel: 2, status: "ACTIVE",
  category: { id: "c1", name: "Sepatu" }, imageUrls: [{ publicId: "products/a", url: "https://cdn.test/a.png" }],
};
const order = { id: "o1", orderNumber: "ORD-1", createdAt, status: "PENDING", totalAmount: 10000, recipientName: "Budi", items: [] };
const purchaseOrder = { id: "po1", orderNumber: "PO-1", createdAt, status: "PENDING", totalAmount: 5000, supplier, items: [] };

const urls = {
  suppliers: `${S}/suppliers`,
  categories: `${S}/categories`,
  employees: `${S}/employees`,
  products: `${S}/products/internal`,
  orders: `${S}/orders`,
  purchaseOrders: `${S}/purchase-orders`,
};
const answers = (changes = {}) => ({
  [urls.suppliers]: pageOf([supplier]),
  [urls.categories]: pageOf([category]),
  [urls.employees]: pageOf([employee]),
  [urls.products]: pageOf([product]),
  [urls.orders]: pageOf([order]),
  [urls.purchaseOrders]: pageOf([purchaseOrder]),
  ...changes,
});

const start = (role = "OWNER", params = { storeId: "s1" }) => {
  resetPage(role, params);
  answerGet(answers());
};

beforeEach(() => {
  setLocale("en");
  start();
});

describe.each([
  // name, page, list URL, visible text, a role without write access, write buttons
  ["SupplierListPage", SupplierListPage, urls.suppliers, "PT Maju", "MANAGER", ["Add Supplier", "Edit", "Delete"]],
  ["CategoryListPage", CategoryListPage, urls.categories, "Sandal", "STAFF", ["Add Category", "Add subcategory", "Edit", "Delete"]],
  ["EmployeeListPage", EmployeeListPage, urls.employees, "Rina", "MANAGER", ["Add Employee", "Edit role", "Remove employee"]],
  ["ProductListPage", ProductListPage, urls.products, "Boots", "CUSTOMER", ["Add Product", "Manage Images", "Edit", "Delete"]],
  ["StoreOrderListPage", StoreOrderListPage, urls.orders, "ORD-1", "STAFF", ["Update status"]],
  ["PurchaseOrderListPage", PurchaseOrderListPage, urls.purchaseOrders, "PO-1", "STAFF", ["Create PO", "Update status"]],
])("%s list", (_, page, url, text, readOnlyRole, writeButtons) => {
  const pageNumbers = () => api.get.mock.calls.filter(([u]) => u === url).map(([, config]) => config.params.page);

  it("shows the data and the write buttons to an owner", async () => {
    const wrapper = await mountPage(page);

    expect(wrapper.text()).toContain(text);
    for (const label of writeButtons) expect(findButtons(wrapper, label), label).not.toHaveLength(0);
  });

  it(`hides the write buttons from ${readOnlyRole}`, async () => {
    start(readOnlyRole);
    const wrapper = await mountPage(page);

    expect(wrapper.text()).toContain(text);
    for (const label of writeButtons) expect(findButtons(wrapper, label), label).toHaveLength(0);
  });

  it("opens the next page and cannot go past the last page", async () => {
    const [item] = answers()[url].content;
    answerGet(answers({ [url]: pageOf([item], 20) }));
    const wrapper = await mountPage(page);
    const [previous, next] = wrapper.findAll("button").slice(-2);
    expect(previous.element.disabled).toBe(true);

    await next.trigger("click");
    await flushPromises();

    expect(pageNumbers()).toEqual([0, 1]);
    expect(wrapper.findAll("button").at(-1).element.disabled).toBe(true);
  });

  it("shows the error in place of the list when loading fails", async () => {
    api.get.mockRejectedValue(rejection("Access denied", 403));
    const wrapper = await mountPage(page);

    expect(wrapper.text()).toContain("Access denied");
    expect(wrapper.text()).not.toContain(text);
  });
});

describe.each([
  ["SupplierListPage", SupplierListPage, "Delete", `${S}/suppliers/x1`, "PT Maju", "Delete"],
  ["CategoryListPage", CategoryListPage, "Delete", `${S}/categories/c2`, "Sepatu", "Delete"],
  ["EmployeeListPage", EmployeeListPage, "Remove employee", `${S}/employees/u1`, "Rina", "Remove"],
  ["ProductListPage", ProductListPage, "Delete", `${S}/products/p1`, "Boots", "Delete"],
])("%s delete", (_, page, label, url, text, confirm) => {
  it("deletes only after confirmation", async () => {
    api.delete.mockResolvedValue(ok(null));
    const wrapper = await mountPage(page);

    await click(wrapper, label);
    expect(api.delete).not.toHaveBeenCalled();
    await click(wrapper, confirm);

    expect(api.delete).toHaveBeenCalledExactlyOnceWith(url);
  });

  it("keeps the data when the user cancels", async () => {
    const wrapper = await mountPage(page);

    await click(wrapper, label);
    await click(wrapper, "Cancel");

    expect(api.delete).not.toHaveBeenCalled();
    expect(wrapper.text()).toContain(text);
  });

  it("shows the message when the server refuses", async () => {
    api.delete.mockRejectedValue(rejection("Still in use"));
    const wrapper = await mountPage(page);

    await click(wrapper, label);
    await click(wrapper, confirm);

    expect(wrapper.text()).toContain("Still in use");
    expect(wrapper.text()).toContain(text);

    // The message belongs to that attempt only
    await click(wrapper, "Cancel");
    await click(wrapper, label);
    expect(wrapper.text()).not.toContain("Still in use");
  });
});

it.each([
  ["SupplierListPage", SupplierListPage, "Delete", urls.suppliers, "Delete"],
  ["EmployeeListPage", EmployeeListPage, "Remove employee", urls.employees, "Remove"],
])("%s shows the page before it when the last item of a page is deleted", async (_, page, label, url, confirm) => {
  const [item] = answers()[url].content;
  answerGet(answers({ [url]: pageOf([item], 11) }));
  api.delete.mockResolvedValue(ok(null));
  const wrapper = await mountPage(page);
  await wrapper.findAll("button").at(-1).trigger("click");
  await flushPromises();
  expect(api.get.mock.lastCall[1].params.page).toBe(1);

  await click(wrapper, label);
  await click(wrapper, confirm);

  expect(api.get.mock.lastCall).toEqual([url, { params: { page: 0, size: 10 } }]);
});

describe("SupplierListPage form", () => {
  const name = "e.g. PT Supplier ABC";

  it("creates a supplier without the empty fields", async () => {
    api.post.mockResolvedValue(ok(supplier));
    const wrapper = await mountPage(SupplierListPage);

    await click(wrapper, "Add Supplier");
    await field(wrapper, name).setValue("PT Maju");
    await field(wrapper, "08123456789").setValue("0812");
    await click(wrapper, "Add Supplier");

    expect(api.post).toHaveBeenCalledExactlyOnceWith(urls.suppliers, { name: "PT Maju", phone: "0812" });
    expect(field(wrapper, name).exists()).toBe(false);
  });

  it("updates the chosen supplier", async () => {
    api.put.mockResolvedValue(ok(supplier));
    const wrapper = await mountPage(SupplierListPage);

    await click(wrapper, "Edit");
    await field(wrapper, name).setValue("PT Jaya");
    await click(wrapper, "Save Changes");

    expect(api.put).toHaveBeenCalledExactlyOnceWith(`${S}/suppliers/x1`, {
      name: "PT Jaya",
      contactPerson: "Sari",
      phone: "0812",
    });
  });

  it("does not send an empty name", async () => {
    const wrapper = await mountPage(SupplierListPage);

    await click(wrapper, "Add Supplier");
    await click(wrapper, "Add Supplier");

    expect(wrapper.text()).toContain("Supplier name is required");
    expect(api.post).not.toHaveBeenCalled();
  });

  it("keeps the form open when the server rejects it", async () => {
    api.post.mockRejectedValue(rejection("Supplier already exists", 409));
    const wrapper = await mountPage(SupplierListPage);

    await click(wrapper, "Add Supplier");
    await field(wrapper, name).setValue("PT Maju");
    await click(wrapper, "Add Supplier");

    expect(wrapper.text()).toContain("Supplier already exists");
    expect(field(wrapper, name).element.value).toBe("PT Maju");
  });
});

describe("CategoryListPage form", () => {
  const name = "e.g. Electronics";

  it("creates a subcategory under its parent", async () => {
    api.post.mockResolvedValue(ok({ id: "c3", name: "Kets", slug: "kets" }));
    const wrapper = await mountPage(CategoryListPage);

    await click(wrapper, "Add subcategory");
    await field(wrapper, name).setValue("Kets");
    await click(wrapper, "Add Category");

    expect(api.post).toHaveBeenCalledExactlyOnceWith(urls.categories, { name: "Kets", description: "", parentId: "c1" });
  });

  it("keeps the parent and the description when a subcategory is renamed", async () => {
    api.put.mockResolvedValue(ok(category));
    const wrapper = await mountPage(CategoryListPage);

    await click(wrapper, "Edit");
    await field(wrapper, name).setValue("Sandal Pria");
    await click(wrapper, "Save Changes");

    expect(api.put).toHaveBeenCalledExactlyOnceWith(`${S}/categories/c2`, {
      name: "Sandal Pria",
      description: "Santai",
      parentId: "c1",
    });
  });

  it("does not send an empty name", async () => {
    const wrapper = await mountPage(CategoryListPage);

    await click(wrapper, "Add Category");
    await click(wrapper, "Add Category");

    expect(wrapper.text()).toContain("Category name is required");
    expect(api.post).not.toHaveBeenCalled();
  });

  it("keeps the form open when the server rejects it", async () => {
    api.post.mockRejectedValue(rejection("Category already exists", 409));
    const wrapper = await mountPage(CategoryListPage);

    await click(wrapper, "Add Category");
    await field(wrapper, name).setValue("Sepatu");
    await click(wrapper, "Add Category");

    expect(wrapper.text()).toContain("Category already exists");
    expect(field(wrapper, name).exists()).toBe(true);
  });
});

describe("CategoryListPage delete text", () => {
  it("says what happens to the subcategories, only when there are any", async () => {
    const wrapper = await mountPage(CategoryListPage);

    await findButtons(wrapper, "Delete")[0].trigger("click");
    expect(wrapper.text()).toContain("Its subcategories become main categories.");
    await click(wrapper, "Cancel");

    await findButtons(wrapper, "Delete")[1].trigger("click");
    expect(wrapper.text()).not.toContain("Its subcategories become main categories.");
  });
});

describe("CategoryListPage delete on the second page", () => {
  const deleteFrom = async (children) => {
    answerGet(answers({ [urls.categories]: pageOf([{ ...category, children }], 11) }));
    api.delete.mockResolvedValue(ok(null));
    const wrapper = await mountPage(CategoryListPage);
    await wrapper.findAll("button").at(-1).trigger("click");
    await flushPromises();

    await click(wrapper, "Delete");
    await click(wrapper, "Delete");
    return api.get.mock.lastCall[1].params.page;
  };

  it("goes back a page when its last category is deleted", async () => {
    expect(await deleteFrom([])).toBe(0);
  });

  it("stays on the page when only a subcategory is deleted", async () => {
    expect(await deleteFrom(category.children)).toBe(1);
  });
});

describe("EmployeeListPage form", () => {
  const fill = async (wrapper, role) => {
    await click(wrapper, "Add Employee");
    await field(wrapper, "John Doe").setValue("Dodi");
    await field(wrapper, "employee@example.com").setValue("dodi@mail.com");
    await field(wrapper, "Min 8 characters").setValue("password123");
    if (role) await wrapper.find("select").setValue(role);
    await click(wrapper, "Add Employee");
  };

  it("creates an employee", async () => {
    api.post.mockResolvedValue(ok({ ...employee, id: "u2", fullName: "Dodi" }));
    const wrapper = await mountPage(EmployeeListPage);

    await fill(wrapper, "MANAGER");

    expect(api.post).toHaveBeenCalledExactlyOnceWith(urls.employees, {
      fullName: "Dodi",
      email: "dodi@mail.com",
      password: "password123",
      role: "MANAGER",
    });
    expect(wrapper.text()).toContain("Dodi");
  });

  it("does not send an employee without a role", async () => {
    const wrapper = await mountPage(EmployeeListPage);

    await fill(wrapper, null);

    expect(wrapper.text()).toContain("All fields are required");
    expect(api.post).not.toHaveBeenCalled();
  });

  it.each([
    ["OWNER", 2],
    ["ADMIN", 1],
  ])("%s can manage %i of a staff member and an admin", async (role, count) => {
    start(role);
    answerGet(answers({ [urls.employees]: pageOf([employee, { ...employee, id: "u2", role: "ADMIN" }]) }));
    const wrapper = await mountPage(EmployeeListPage);

    expect(findButtons(wrapper, "Edit role")).toHaveLength(count);
    expect(findButtons(wrapper, "Remove employee")).toHaveLength(count);
  });

  it("does not let an admin choose the admin role", async () => {
    start("ADMIN");
    const wrapper = await mountPage(EmployeeListPage);

    await click(wrapper, "Edit role");

    expect(wrapper.findAll("option").map((o) => o.element.value)).toEqual(["MANAGER", "STAFF"]);
  });

  it("changes the role", async () => {
    api.put.mockResolvedValue(ok({ ...employee, role: "MANAGER" }));
    const wrapper = await mountPage(EmployeeListPage);

    await click(wrapper, "Edit role");
    await wrapper.find("select").setValue("MANAGER");
    await click(wrapper, "Save");

    expect(api.put).toHaveBeenCalledExactlyOnceWith(`${S}/employees/u1`, { role: "MANAGER" });
  });

  it("keeps the old role when the server rejects the change", async () => {
    api.put.mockRejectedValue(rejection("Role change not allowed", 403));
    const wrapper = await mountPage(EmployeeListPage);

    await click(wrapper, "Edit role");
    await click(wrapper, "Save");

    expect(wrapper.text()).toContain("Role change not allowed");
    expect(useStoreStore().employees).toEqual([employee]);
  });
});

describe("ProductListPage form and images", () => {
  it("creates a product", async () => {
    api.post.mockResolvedValue(ok(product));
    const wrapper = await mountPage(ProductListPage);

    await click(wrapper, "Add Product");
    await field(wrapper, "e.g. PROD-001").setValue("SHOE");
    await field(wrapper, "Product name").setValue("Boots");
    await field(wrapper, "0").setValue("10000");
    await click(wrapper, "Add Product");

    expect(api.post).toHaveBeenCalledExactlyOnceWith(`${S}/products`, {
      sku: "SHOE", name: "Boots", description: "", price: 10000, stockQuantity: 0, minStockLevel: 10, status: "ACTIVE",
    });
  });

  it.each([
    ["", "Boots", "10000", "SKU is required"],
    ["SHOE", " ", "10000", "Name and price are required"],
    ["SHOE", "Boots", "", "Name and price are required"],
  ])("does not send sku '%s', name '%s', price '%s'", async (sku, name, price, message) => {
    const wrapper = await mountPage(ProductListPage);

    await click(wrapper, "Add Product");
    await field(wrapper, "e.g. PROD-001").setValue(sku);
    await field(wrapper, "Product name").setValue(name);
    await field(wrapper, "0").setValue(price);
    await click(wrapper, "Add Product");

    expect(wrapper.text()).toContain(message);
    expect(api.post).not.toHaveBeenCalled();
  });

  it("sends the stock of an edited product only when it was changed", async () => {
    api.put.mockResolvedValue(ok(product));
    const wrapper = await mountPage(ProductListPage);
    const stockInput = () => wrapper.findAll('[placeholder="0"]').at(-1);

    await click(wrapper, "Edit");
    await field(wrapper, "Product name").setValue("Boots 2");
    await click(wrapper, "Save Changes");

    expect(api.put.mock.lastCall[1]).toEqual({
      name: "Boots 2", description: "", price: 10000, minStockLevel: 2, categoryId: "c1", status: "ACTIVE",
    });

    await click(wrapper, "Edit");
    await stockInput().setValue("0");
    await click(wrapper, "Save Changes");

    expect(api.put.mock.lastCall[1].stockQuantity).toBe(0);
  });

  it("gives STAFF only the image button", async () => {
    start("STAFF");
    const wrapper = await mountPage(ProductListPage);

    expect(findButtons(wrapper, "Manage Images")).toHaveLength(1);
    for (const label of ["Add Product", "Edit", "Delete"]) expect(findButtons(wrapper, label), label).toHaveLength(0);
  });

  it("keeps the form open when the server rejects an update", async () => {
    api.put.mockRejectedValue(rejection("Category not found", 404));
    const wrapper = await mountPage(ProductListPage);

    await click(wrapper, "Edit");
    await click(wrapper, "Save Changes");

    expect(api.put.mock.lastCall[0]).toBe(`${S}/products/p1`);
    expect(wrapper.text()).toContain("Category not found");
    expect(useStoreStore().products).toEqual([product]);
  });

  it("uploads the chosen image", async () => {
    api.post.mockResolvedValue(ok(product));
    const wrapper = await mountPage(ProductListPage);
    const file = new File(["image"], "a.png", { type: "image/png" });

    await click(wrapper, "Manage Images");
    const input = wrapper.find('input[type="file"]');
    Object.defineProperty(input.element, "files", { value: [file] });
    await input.trigger("change");
    await click(wrapper, "Upload");

    const [url, formData] = api.post.mock.lastCall;
    expect(url).toBe(`${S}/products/p1/images`);
    expect(formData.get("image").name).toBe("a.png");
  });

  it("cannot upload without a file", async () => {
    const wrapper = await mountPage(ProductListPage);

    await click(wrapper, "Manage Images");

    expect(findButtons(wrapper, "Upload")[0].element.disabled).toBe(true);
    expect(wrapper.find("#product-image-hint").text()).toContain("1:1");
  });

  it("keeps the image when the server refuses to delete it", async () => {
    api.delete.mockRejectedValue(rejection("Image not found", 404));
    const wrapper = await mountPage(ProductListPage);

    await click(wrapper, "Manage Images");
    const buttons = wrapper.findAll("button");
    await buttons[buttons.findIndex((b) => b.text() === "Upload") - 1].trigger("click");
    await flushPromises();

    expect(api.delete).toHaveBeenCalledWith(`${S}/products/p1/images`, { params: { publicId: "products/a" } });
    expect(wrapper.text()).toContain("Image not found");
    expect(textOf(wrapper)).toContain("1/5 images");
  });
});

describe("ProductListPage search", () => {
  beforeEach(() => vi.useFakeTimers({ toFake: ["setTimeout", "clearTimeout"] }));
  afterEach(() => vi.useRealTimers());

  it("searches once, after the user stops typing", async () => {
    const wrapper = await mountPage(ProductListPage);
    api.get.mockClear();

    await field(wrapper, "Search by name...").setValue("bo");
    vi.advanceTimersByTime(399);
    expect(api.get).not.toHaveBeenCalled();
    await field(wrapper, "Search by name...").setValue("boots");
    vi.advanceTimersByTime(400);

    expect(api.get).toHaveBeenCalledTimes(1);
    expect(api.get.mock.lastCall[1].params).toMatchObject({ name: "boots", page: 0 });
  });
});

describe("StoreOrderListPage status", () => {
  const openWith = async (status) => {
    answerGet(answers({ [urls.orders]: pageOf([{ ...order, status }]) }));
    return mountPage(StoreOrderListPage);
  };

  it("ships an order with its tracking number", async () => {
    api.patch.mockResolvedValue(ok({ ...order, status: "SHIPPED" }));
    const wrapper = await openWith("PROCESSING");

    await click(wrapper, "Update status");
    await field(wrapper, "e.g. JNE-12345").setValue("JNE-1");
    await click(wrapper, "Update");

    expect(api.patch).toHaveBeenCalledExactlyOnceWith(`${S}/orders/o1/status`, {
      status: "SHIPPED",
      trackingNumber: "JNE-1",
    });
  });

  it.each(["DELIVERED", "CANCELLED"])("offers no change for a %s order", async (status) => {
    expect(findButtons(await openWith(status), "Update status")).toHaveLength(0);
  });

  it("keeps the status when the server rejects the change", async () => {
    api.patch.mockRejectedValue(rejection("Invalid status transition"));
    const wrapper = await openWith("PENDING");

    await click(wrapper, "Update status");
    await click(wrapper, "Update");

    expect(wrapper.text()).toContain("Invalid status transition");
    expect(findButtons(wrapper, "Update")).toHaveLength(1);
  });
});

describe("PurchaseOrderListPage form and status", () => {
  const fill = async (wrapper, { supplierId = "x1", price = "2500" } = {}) => {
    await click(wrapper, "Create PO");
    const [, supplierSelect, productSelect] = wrapper.findAll("select");
    await supplierSelect.setValue(supplierId);
    await productSelect.setValue("p1");
    await field(wrapper, "Qty").setValue("2");
    await field(wrapper, "Price").setValue(price);
  };

  it("creates a purchase order and shows the estimated total", async () => {
    api.post.mockResolvedValue(ok(purchaseOrder));
    const wrapper = await mountPage(PurchaseOrderListPage);

    await fill(wrapper);
    expect(textOf(wrapper)).toMatch(/Estimated Total ?Rp 5\.000/);
    await click(wrapper, "Create Purchase Order");

    expect(api.post).toHaveBeenCalledExactlyOnceWith(urls.purchaseOrders, {
      supplierId: "x1",
      expectedDeliveryDate: undefined,
      notes: undefined,
      items: [{ productId: "p1", quantity: 2, unitPrice: 2500 }],
    });
  });

  it.each([
    [{ supplierId: "" }, "Please select a supplier"],
    [{ price: "" }, "Please fill in all item fields"],
  ])("does not send an incomplete form %j", async (values, message) => {
    const wrapper = await mountPage(PurchaseOrderListPage);

    await fill(wrapper, values);
    await click(wrapper, "Create Purchase Order");

    expect(wrapper.text()).toContain(message);
    expect(api.post).not.toHaveBeenCalled();
  });

  it("offers the suppliers and products of every page", async () => {
    const manyPages = (item) => ({ page }) =>
      page === 0
        ? pageOf(Array.from({ length: 100 }, (_, i) => ({ ...item, id: `${item.id}-${i}` })), 101)
        : pageOf([{ ...item, id: "last" }], 101);
    const pages = { [urls.suppliers]: manyPages(supplier), [urls.products]: manyPages(product) };
    api.get.mockImplementation(async (url, { params }) =>
      ok(url in pages ? pages[url](params) : pageOf([purchaseOrder])));
    const wrapper = await mountPage(PurchaseOrderListPage);

    await click(wrapper, "Create PO");

    const [, suppliers, products] = wrapper.findAll("select");
    for (const select of [suppliers, products]) {
      expect(select.findAll("option")).toHaveLength(102); // 101 and the empty choice
      expect(select.find('option[value="last"]').exists()).toBe(true);
    }
  });

  it("shows in the form that the products could not be loaded", async () => {
    const { [urls.products]: _, ...others } = answers();
    answerGet(others);
    const wrapper = await mountPage(PurchaseOrderListPage);

    await click(wrapper, "Create PO");

    expect(wrapper.text()).toContain("Failed to load suppliers and products");
    expect(wrapper.text()).toContain("PO-1");
  });

  it("confirms a pending order", async () => {
    api.patch.mockResolvedValue(ok({ ...purchaseOrder, status: "CONFIRMED" }));
    const wrapper = await mountPage(PurchaseOrderListPage);

    await click(wrapper, "Update status");
    await click(wrapper, "Update");

    expect(api.patch).toHaveBeenCalledExactlyOnceWith(`${S}/purchase-orders/po1/status`, { status: "CONFIRMED" });
  });

  it("keeps the dialog open when the server rejects the status", async () => {
    api.patch.mockRejectedValue(rejection("Invalid status transition"));
    const wrapper = await mountPage(PurchaseOrderListPage);

    await click(wrapper, "Update status");
    await click(wrapper, "Update");

    expect(wrapper.text()).toContain("Invalid status transition");
    expect(findButtons(wrapper, "Update")).toHaveLength(1);
  });
});

describe.each([
  ["StoreOrderListPage", StoreOrderListPage, urls.orders, "No orders yet"],
  ["PurchaseOrderListPage", PurchaseOrderListPage, urls.purchaseOrders, "No purchase orders yet"],
])("%s without results", (_, page, url, empty) => {
  beforeEach(() => answerGet(answers({ [url]: pageOf([]) })));

  it("says that there is no data when no filter is active", async () => {
    const wrapper = await mountPage(page);

    expect(wrapper.text()).toContain(empty);
    expect(findButtons(wrapper, "Clear filters")).toHaveLength(0);
  });

  it("says that nothing matches the filter and clears it", async () => {
    const wrapper = await mountPage(page);

    await wrapper.find("select").setValue("CANCELLED");
    await flushPromises();
    expect(wrapper.text()).toContain("No matches");
    expect(wrapper.text()).not.toContain(empty);
    await click(wrapper, "Clear filters");

    expect(wrapper.find("select").element.value).toBe("");
    expect(api.get.mock.lastCall).toEqual([url, { params: { status: undefined, page: 0, size: 10 } }]);
  });
});

it("ProductListPage clears the search and the category together", async () => {
  answerGet(answers({ [urls.products]: pageOf([]) }));
  const wrapper = await mountPage(ProductListPage);

  await wrapper.find("select").setValue("c1");
  await flushPromises();
  expect(api.get.mock.lastCall[1].params.categoryId).toBe("c1");
  await click(wrapper, "Clear filters");

  expect(api.get.mock.lastCall[1].params).toMatchObject({ name: undefined, categoryId: undefined, page: 0 });
  expect(wrapper.text()).toContain("No products yet");
});

describe("CreateStorePage", () => {
  const name = "e.g. Shoes Store Jakarta";

  it("creates the store and returns to the list", async () => {
    api.post.mockResolvedValue(ok(store));
    const wrapper = await mountPage(CreateStorePage);

    await field(wrapper, name).setValue("Toko A");
    await submit(wrapper);

    expect(api.post.mock.lastCall).toEqual(["/api/v1/stores", expect.objectContaining({ name: "Toko A" })]);
    expect(router.push).toHaveBeenCalledWith({ name: "owner-stores" });
  });

  it("stays on the page when the server rejects the store", async () => {
    api.post.mockRejectedValue(rejection("Store name already used", 409));
    const wrapper = await mountPage(CreateStorePage);

    await field(wrapper, name).setValue("Toko A");
    await submit(wrapper);

    expect(wrapper.text()).toContain("Store name already used");
    expect(router.push).not.toHaveBeenCalled();
  });
});

describe("EditStorePage", () => {
  beforeEach(() => {
    start("OWNER", { id: "s1" });
    answerGet({ "/api/v1/stores": pageOf([store]) });
  });

  it("loads the store and saves the change", async () => {
    api.put.mockResolvedValue(ok(store));
    const wrapper = await mountPage(EditStorePage);
    const name = field(wrapper, "e.g. Shoes Store Jakarta");
    expect(name.element.value).toBe("Toko A");

    await name.setValue("Toko B");
    await submit(wrapper);

    expect(api.put.mock.lastCall).toEqual([S, expect.objectContaining({ name: "Toko B" })]);
    expect(router.push).toHaveBeenCalledWith({ name: "owner-stores" });
  });

  it("stays on the page when the server rejects the change", async () => {
    api.put.mockRejectedValue(rejection("Access denied", 403));
    const wrapper = await mountPage(EditStorePage);

    await submit(wrapper);

    expect(wrapper.text()).toContain("Access denied");
    expect(router.push).not.toHaveBeenCalled();
  });

  it("loads the store when only another page of the list was loaded", async () => {
    useStoreStore().stores = [{ ...store, id: "other" }];
    const wrapper = await mountPage(EditStorePage);

    expect(field(wrapper, "e.g. Shoes Store Jakarta").element.value).toBe("Toko A");
    expect(api.get).toHaveBeenCalledWith("/api/v1/stores", { params: { page: 0, size: 100 } });
  });

  it("can try again when the stores could not be loaded", async () => {
    api.get.mockRejectedValue(rejection("Server error", 500));
    const wrapper = await mountPage(EditStorePage);
    expect(wrapper.text()).toContain("Server error");
    expect(wrapper.text()).not.toContain("Store not found");

    answerGet({ "/api/v1/stores": pageOf([store]) });
    await click(wrapper, "Try again");

    expect(field(wrapper, "e.g. Shoes Store Jakarta").element.value).toBe("Toko A");
  });

  it("shows no form for a store the owner does not have", async () => {
    answerGet({ "/api/v1/stores": pageOf([{ ...store, id: "other" }]) });
    const wrapper = await mountPage(EditStorePage);

    expect(wrapper.text()).toContain("Store not found");
    expect(wrapper.find("form").exists()).toBe(false);
  });
});

describe("StoreSettingPage", () => {
  beforeEach(() => {
    useStoreStore().setActiveStore(store);
    answerGet({ "/api/v1/stores/toko-a": store });
  });

  it("loads all fields before it shows the form", async () => {
    useStoreStore().setActiveStore({ id: "s1", name: "Toko A", slug: "toko-a" });
    api.put.mockResolvedValue(ok(store));
    const wrapper = await mountPage(StoreSettingPage);

    await submit(wrapper);

    expect(api.put.mock.lastCall).toEqual([S, expect.objectContaining({ address: "Jakarta", phone: "0812" })]);
  });

  it("shows the error in place of the form when the store cannot be loaded", async () => {
    api.get.mockRejectedValue(rejection("Store not found", 404));
    const wrapper = await mountPage(StoreSettingPage);

    expect(wrapper.text()).toContain("Store not found");
    expect(wrapper.find("form").exists()).toBe(false);
  });

  it("says that the change is saved until something is typed", async () => {
    api.put.mockResolvedValue(ok(store));
    const wrapper = await mountPage(StoreSettingPage);

    await submit(wrapper);
    expect(wrapper.text()).toContain("Changes saved.");
    await field(wrapper, "e.g. Shoes Store Jakarta").setValue("Toko B");

    expect(wrapper.text()).not.toContain("Changes saved.");
  });

  it("never shows another store that was open before", async () => {
    useStoreStore().setActiveStore({ ...store, id: "other", name: "Toko Lain" });
    const wrapper = await mountPage(StoreSettingPage);

    expect(wrapper.text()).toContain("Store not found");
    expect(wrapper.find("form").exists()).toBe(false);
  });

  it("closes the store after confirmation", async () => {
    api.patch.mockResolvedValue(ok({ ...store, status: "CLOSED" }));
    const wrapper = await mountPage(StoreSettingPage);

    await click(wrapper, "Close Store");
    expect(api.patch).not.toHaveBeenCalled();
    await click(wrapper, "Close Store");

    expect(api.patch).toHaveBeenCalledExactlyOnceWith(`${S}/status`, { status: "CLOSED" });
    expect(useStoreStore().activeStore.status).toBe("CLOSED");
  });

  it("deletes the store and returns to the list", async () => {
    api.delete.mockResolvedValue(ok(null));
    const wrapper = await mountPage(StoreSettingPage);

    await click(wrapper, "Delete Store");
    await click(wrapper, "Delete");

    expect(api.delete).toHaveBeenCalledExactlyOnceWith(S);
    expect(useStoreStore().activeStore).toBeNull();
    expect(router.push).toHaveBeenCalledWith({ name: "owner-stores" });
  });

  it("keeps the store when the server rejects the change", async () => {
    api.patch.mockRejectedValue(rejection("Status change not allowed"));
    api.delete.mockRejectedValue(rejection("Store still has orders"));
    const wrapper = await mountPage(StoreSettingPage);

    await click(wrapper, "Close Store");
    await click(wrapper, "Close Store");
    expect(wrapper.text()).toContain("Status change not allowed");
    await click(wrapper, "Cancel");
    await click(wrapper, "Delete Store");
    await click(wrapper, "Delete");

    expect(wrapper.text()).toContain("Store still has orders");
    expect(useStoreStore().activeStore).toEqual(store);
    expect(router.push).not.toHaveBeenCalled();
  });

  it("offers no status change or delete for a suspended store", async () => {
    answerGet({ "/api/v1/stores/toko-a": { ...store, status: "SUSPEND" } });
    const text = (await mountPage(StoreSettingPage)).text();

    expect(text).toContain("Suspended");
    expect(text).not.toMatch(/Reopen Store|Close Store|Delete Store/);
  });

  it("offers no action without an active store", async () => {
    useStoreStore().setActiveStore(null);

    const wrapper = await mountPage(StoreSettingPage);

    expect(wrapper.findAll("button")).toHaveLength(0);
    expect(wrapper.text()).toContain("Store not found");
  });
});

describe("StoreDashboardPage", () => {
  const lowStock = `${urls.products}/low-stock-count`;
  /** Answers per url and order status. An Error fails. */
  const open = (changes = {}) => {
    const all = answers({ "/api/v1/stores/toko-a": store, [urls.products]: pageOf([], 41), [lowStock]: 44,
      [urls.categories]: pageOf([], 42), [urls.employees]: pageOf([], 43),
      PENDING: pageOf([order], 7), PROCESSING: pageOf([], 8), SHIPPED: pageOf([], 9), ...changes });
    api.get.mockImplementation(async (url, config) => {
      const answer = all[url === urls.orders ? config.params.status : url];
      if (!answer && answer !== 0) throw new Error(`Unexpected GET ${url}`);
      if (answer.response) throw answer;
      return ok(answer);
    });
    useStoreStore().setActiveStore(store);
    return mountPage(StoreDashboardPage);
  };

  it("shows the orders that need work, the low stock and what is in the store", async () => {
    const wrapper = await open();
    const text = textOf(wrapper);

    for (const shown of [/7 ?Pending/, /8 ?Processing/, /9 ?Shipped/, /44 ?Low stock/, /Products ?41/, /Categories ?42/, /Employees ?43/]) {
      expect(text).toMatch(shown);
    }
    expect(text).toContain("ORD-1");
    expect(wrapper.findAllComponents(RouterLinkStub).map((link) => link.props("to"))).toContainEqual(
      { name: "store-orders", params: { storeId: "s1" }, query: { status: "PENDING" } });
  });

  it("does not warn about a low stock of zero, and shows an unknown number as unknown", async () => {
    const wrapper = await open({ [lowStock]: 0, SHIPPED: rejection("down", 500) });

    expect(textOf(wrapper)).toMatch(/0 ?Low stock/);
    expect(textOf(wrapper)).toMatch(/- ?Shipped/);
    expect(wrapper.find(".text-danger").exists()).toBe(false);
  });

  it.each([404, 403])("says that the store is not found on a %s, without zeros", async (status) => {
    const wrapper = await open({ PENDING: rejection("Store not found", status) });

    expect(wrapper.text()).toContain("Store not found");
    expect(wrapper.text()).not.toContain("Low stock");
  });

  it("can try again after a server failure", async () => {
    const wrapper = await open({ PENDING: rejection("down", 500) });
    expect(wrapper.text()).toContain("down");

    answerGet(answers({ "/api/v1/stores/toko-a": store, [lowStock]: 1 }));
    await click(wrapper, "Try again");

    expect(textOf(wrapper)).toMatch(/1 ?Low stock/);
  });

  it("does not ask for the employees and categories as STAFF, who cannot open them", async () => {
    start("STAFF");
    const wrapper = await open();

    expect(api.get.mock.calls.map(([url]) => url)).not.toContain(urls.employees);
    expect(wrapper.text()).not.toContain("Categories");
  });

  it("tells the owner that a closed store is hidden", async () => {
    const wrapper = await open({ "/api/v1/stores/toko-a": { ...store, status: "CLOSED" } });

    expect(wrapper.text()).toContain("Customers cannot see this store.");
    expect(wrapper.text()).not.toContain("View store page");
  });
});

describe("StoreOrderListPage address", () => {
  it.each([["SHIPPED", "SHIPPED"], ["WRONG", undefined]])("opens ?status=%s", async (status, sent) => {
    route.query = { status };
    await mountPage(StoreOrderListPage);

    expect(api.get.mock.lastCall[1].params.status).toBe(sent);
  });
});

describe("ProductListPage list", () => {
  const second = async () => {
    answerGet(answers({ [urls.products]: pageOf([product], 11) }));
    const wrapper = await mountPage(ProductListPage);
    await click(wrapper, "Next page");
    return wrapper;
  };

  it("marks a product below its stock limit, and no other", async () => {
    answerGet(answers({ [urls.products]: pageOf([product, { ...product, id: "p2", stockQuantity: 1 }]) }));
    const rows = (await mountPage(ProductListPage)).findAll("tbody tr");

    expect(rows[0].text()).not.toContain("Low stock");
    expect(rows[1].text()).toContain("Low stock");
  });

  it("can filter on a subcategory", async () => {
    const wrapper = await mountPage(ProductListPage);

    await wrapper.find("select").setValue("c2");

    expect(api.get.mock.lastCall[1].params.categoryId).toBe("c2");
  });

  it("stays on the page after an edit, and goes back when its last product is deleted", async () => {
    api.put.mockResolvedValue(ok(product));
    api.delete.mockResolvedValue(ok(null));
    const wrapper = await second();

    await click(wrapper, "Edit");
    await click(wrapper, "Save Changes");
    expect(api.get.mock.lastCall[1].params.page).toBe(1);

    await click(wrapper, "Delete");
    await click(wrapper, "Delete");
    expect(api.get.mock.lastCall[1].params.page).toBe(0);
  });

  it("ignores a slow answer to an older search", async () => {
    const stores = useStoreStore();
    let answerOld;
    api.get.mockReturnValueOnce(new Promise((resolve) => { answerOld = resolve; }));
    const old = stores.fetchInternalProducts("s1", { name: "b" });
    await stores.fetchInternalProducts("s1", { name: "boots" });

    answerOld(ok(pageOf([])));
    await old;

    expect(stores.products).toEqual([product]);
    expect(stores.loading).toBe(false);
  });
});

describe("StoreOrderListPage details", () => {
  it("lets STAFF read an order, without changing it", async () => {
    start("STAFF");
    const wrapper = await mountPage(StoreOrderListPage);

    await click(wrapper, "View detail");

    expect(wrapper.find("dialog").text()).toContain("ORD-1");
    expect(findButtons(wrapper, "Update status")).toHaveLength(0);
  });

  it("says what a status does to the stock", async () => {
    answerGet(answers({ [urls.orders]: pageOf([{ ...order, status: "PROCESSING" }]) }));
    const wrapper = await mountPage(StoreOrderListPage);
    await click(wrapper, "Update status");
    expect(wrapper.find("dialog").text()).not.toContain("is returned");

    await wrapper.find("dialog select").setValue("CANCELLED");

    expect(wrapper.find("dialog").text()).toContain("The stock of its products is returned.");
  });

  it("sends no empty tracking number", async () => {
    answerGet(answers({ [urls.orders]: pageOf([{ ...order, status: "PROCESSING" }]) }));
    api.patch.mockResolvedValue(ok({ ...order, status: "SHIPPED" }));
    const wrapper = await mountPage(StoreOrderListPage);

    await click(wrapper, "Update status");
    await field(wrapper, "e.g. JNE-12345").setValue("  ");
    await click(wrapper, "Update");

    expect(api.patch.mock.lastCall[1]).toEqual({ status: "SHIPPED", trackingNumber: undefined });
  });
});

describe.each([
  ["StoreOrderListPage", StoreOrderListPage, urls.orders, order, "fetchStoreOrders", "storeOrders"],
  ["PurchaseOrderListPage", PurchaseOrderListPage, urls.purchaseOrders, purchaseOrder, "fetchPurchaseOrders", "purchaseOrders"],
])("%s after a status change", (_, page, url, item, fetchName, listName) => {
  const changeOnSecondPage = async (filter) => {
    answerGet(answers({ [url]: pageOf([item], 11) }));
    api.patch.mockResolvedValue(ok(item));
    const wrapper = await mountPage(page);
    if (filter) await wrapper.find("select").setValue("PENDING");
    await flushPromises();
    await click(wrapper, "Next page");
    await click(wrapper, "Update status");
    await click(wrapper, "Update");
    return api.get.mock.lastCall[1].params.page;
  };

  it("stays on the page", async () => {
    expect(await changeOnSecondPage(false)).toBe(1);
  });

  it("goes back a page when the filter leaves this page empty", async () => {
    expect(await changeOnSecondPage(true)).toBe(0);
  });

  it("ignores a slow answer to an older filter", async () => {
    const store = page === StoreOrderListPage ? useOrderStore() : useSupplierStore();
    let answerOld;
    api.get.mockReturnValueOnce(new Promise((resolve) => { answerOld = resolve; }));
    const old = store[fetchName]("s1", { status: "PENDING" });
    await store[fetchName]("s1", {});

    answerOld(ok(pageOf([])));
    await old;

    expect(store[listName]).toEqual([item]);
    expect(store.loading).toBe(false);
  });
});

describe("PurchaseOrderListPage without suppliers", () => {
  const openForm = async (role) => {
    start(role);
    answerGet(answers({ [urls.suppliers]: pageOf([]) }));
    const wrapper = await mountPage(PurchaseOrderListPage);
    await click(wrapper, "Create PO");
    return wrapper;
  };

  it("sends the owner to the supplier page instead of an empty form", async () => {
    const wrapper = await openForm("OWNER");

    expect(wrapper.find("dialog").text()).toContain("This store has no suppliers yet.");
    expect(findButtons(wrapper, "Create Purchase Order")).toHaveLength(0);
    expect(wrapper.find("dialog").findComponent(RouterLinkStub).props("to")).toEqual(
      { name: "store-supplier", params: { storeId: "s1" } });
  });

  it("tells a manager, who cannot add one, whom to ask", async () => {
    const wrapper = await openForm("MANAGER");

    expect(wrapper.find("dialog").text()).toContain("Ask the store owner or an admin");
    expect(wrapper.find("dialog").findComponent(RouterLinkStub).exists()).toBe(false);
  });

  it.each([["-1", "100"], ["1.5", "100"], ["1", "-100"]])("does not send quantity %s at price %s", async (quantity, price) => {
    const wrapper = await mountPage(PurchaseOrderListPage);
    await click(wrapper, "Create PO");
    const [, supplierSelect, productSelect] = wrapper.findAll("select");
    await supplierSelect.setValue("x1");
    await productSelect.setValue("p1");
    await field(wrapper, "Qty").setValue(quantity);
    await field(wrapper, "Price").setValue(price);

    await click(wrapper, "Create Purchase Order");

    expect(wrapper.text()).toContain("Please fill in all item fields");
    expect(api.post).not.toHaveBeenCalled();
  });
});

describe("EmployeeListPage add form", () => {
  const fill = async (wrapper, password) => {
    await click(wrapper, "Add Employee");
    await field(wrapper, "John Doe").setValue("Dodi");
    await field(wrapper, "employee@example.com").setValue("dodi@mail.com");
    await field(wrapper, "Min 8 characters").setValue(password);
    await wrapper.find("select").setValue("STAFF");
  };

  it("explains the chosen role and forgets the password when it is cancelled", async () => {
    const wrapper = await mountPage(EmployeeListPage);
    await fill(wrapper, "password123");
    expect(wrapper.text()).toContain("manages product photos");

    await click(wrapper, "Cancel");
    await click(wrapper, "Add Employee");

    expect(field(wrapper, "Min 8 characters").element.value).toBe("");
  });

  it("does not send a short password", async () => {
    const wrapper = await mountPage(EmployeeListPage);
    await fill(wrapper, "short");
    await click(wrapper, "Add Employee");

    expect(api.post).not.toHaveBeenCalled();
    expect(wrapper.find('[role="alert"]').exists()).toBe(true);
  });

  it("does not tell the owner to log in when the email is taken", async () => {
    api.post.mockRejectedValue(rejection("Email 'dodi@mail.com' is already registered", 409));
    const wrapper = await mountPage(EmployeeListPage);
    await fill(wrapper, "password123");
    await click(wrapper, "Add Employee");

    expect(wrapper.text()).toContain("already used by another account");
  });
});
