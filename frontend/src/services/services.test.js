import { beforeEach, describe, expect, it, vi } from "vitest";
import api from "./api";
import authService from "./authService";
import orderService from "./orderService";
import storeService from "./storeService";
import supplierService from "./supplierService";

vi.mock("./api", () => ({
  default: { get: vi.fn(), post: vi.fn(), put: vi.fn(), patch: vi.fn(), delete: vi.fn() },
}));

const body = { name: "value" };
const params = { page: 1, size: 5 };
const formData = new FormData();
const S = "/api/v1/stores/s1";

// [function, arguments, HTTP method, expected axios arguments]
const cases = {
  authService: [authService, [
    ["login", [body], "post", ["/api/auth/login", body]],
    ["registerCustomer", [body], "post", ["/api/auth/register-customer", body]],
    ["registerOwner", [body], "post", ["/api/auth/register-owner", body]],
    ["getCurrentUser", [], "get", ["/api/auth/me"]],
    ["logout", [], "post", ["/api/auth/logout"]],
    ["updateProfile", [body], "put", ["/api/auth/me", body]],
    ["changePassword", [body], "post", ["/api/auth/change-password", body]],
    ["deleteAccount", ["secret123"], "delete", ["/api/auth/me", { data: { password: "secret123" } }]],
    ["verifyEmail", ["123456"], "post", ["/api/auth/verify-email", { otp: "123456" }]],
    ["resendOtp", [], "post", ["/api/auth/resend-otp"]],
  ]],
  orderService: [orderService, [
    ["createOrder", [body], "post", ["/api/v1/orders", body]],
    ["listOrders", [params], "get", ["/api/v1/orders", { params }]],
    ["getOrder", ["o1"], "get", ["/api/v1/orders/o1"]],
    ["cancelOrder", ["o1"], "delete", ["/api/v1/orders/o1"]],
    ["listStoreOrders", ["s1", params], "get", [`${S}/orders`, { params }]],
    ["getStoreOrder", ["s1", "o1"], "get", [`${S}/orders/o1`]],
    ["updateOrderStatus", ["s1", "o1", body], "patch", [`${S}/orders/o1/status`, body]],
  ]],
  storeService: [storeService, [
    ["listStores", [params], "get", ["/api/v1/stores", { params }]],
    ["getStoreBySlug", ["toko"], "get", ["/api/v1/stores/toko"]],
    ["createStore", [body], "post", ["/api/v1/stores", body]],
    ["updateStore", ["s1", body], "put", [S, body]],
    ["deleteStore", ["s1"], "delete", [S]],
    ["updateStoreStatus", ["s1", "CLOSED"], "patch", [`${S}/status`, { status: "CLOSED" }]],
    ["listEmployees", ["s1", params], "get", [`${S}/employees`, { params }]],
    ["createEmployee", ["s1", body], "post", [`${S}/employees`, body]],
    ["updateEmployeeRole", ["s1", "u1", body], "put", [`${S}/employees/u1`, body]],
    ["removeEmployee", ["s1", "u1"], "delete", [`${S}/employees/u1`]],
    ["listCategories", ["s1", params], "get", [`${S}/categories`, { params }]],
    ["getCategoryBySlug", ["s1", "phones"], "get", [`${S}/categories/phones`]],
    ["createCategory", ["s1", body], "post", [`${S}/categories`, body]],
    ["updateCategory", ["s1", "c1", body], "put", [`${S}/categories/c1`, body]],
    ["deleteCategory", ["s1", "c1"], "delete", [`${S}/categories/c1`]],
    ["listProducts", ["s1", params], "get", [`${S}/products`, { params }]],
    ["getInternalProducts", ["s1", params], "get", [`${S}/products/internal`, { params }]],
    ["getLowStockCount", ["s1"], "get", [`${S}/products/internal/low-stock-count`]],
    ["getProductBySku", ["s1", "SKU"], "get", [`${S}/products/SKU`]],
    ["getProductDetail", ["s1", "SKU"], "get", [`${S}/products/SKU/detail`]],
    ["createProduct", ["s1", body], "post", [`${S}/products`, body]],
    ["updateProduct", ["s1", "p1", body], "put", [`${S}/products/p1`, body]],
    ["deleteProduct", ["s1", "p1"], "delete", [`${S}/products/p1`]],
    ["uploadProductImage", ["s1", "p1", formData], "post",
      [`${S}/products/p1/images`, formData, { headers: { "Content-Type": "multipart/form-data" } }]],
    ["deleteProductImage", ["s1", "p1", "products/a"], "delete",
      [`${S}/products/p1/images`, { params: { publicId: "products/a" } }]],
  ]],
  supplierService: [supplierService, [
    ["createSupplier", ["s1", body], "post", [`${S}/suppliers`, body]],
    ["listSuppliers", ["s1", params], "get", [`${S}/suppliers`, { params }]],
    ["getSupplier", ["s1", "x1"], "get", [`${S}/suppliers/x1`]],
    ["updateSupplier", ["s1", "x1", body], "put", [`${S}/suppliers/x1`, body]],
    ["deleteSupplier", ["s1", "x1"], "delete", [`${S}/suppliers/x1`]],
    ["createPurchaseOrder", ["s1", body], "post", [`${S}/purchase-orders`, body]],
    ["listPurchaseOrders", ["s1", params], "get", [`${S}/purchase-orders`, { params }]],
    ["getPurchaseOrder", ["s1", "o1"], "get", [`${S}/purchase-orders/o1`]],
    ["updatePurchaseOrderStatus", ["s1", "o1", body], "patch", [`${S}/purchase-orders/o1/status`, body]],
  ]],
};

describe.each(Object.entries(cases))("%s", (_, [service, functions]) => {
  beforeEach(() => vi.resetAllMocks());

  it("has a test case for every function", () => {
    expect(functions.map(([name]) => name).sort()).toEqual(Object.keys(service).sort());
  });

  it.each(functions)("%s sends the request and returns the response body", async (name, args, method, expected) => {
    api[method].mockResolvedValue({ data: { status: 200 } });

    await expect(service[name](...args)).resolves.toEqual({ status: 200 });

    expect(api[method]).toHaveBeenCalledExactlyOnceWith(...expected);
  });

  it.each(functions)("%s passes a request error to the caller", async (name, args, method) => {
    const error = new Error("Request failed");
    api[method].mockRejectedValue(error);

    await expect(service[name](...args)).rejects.toBe(error);
  });
});
