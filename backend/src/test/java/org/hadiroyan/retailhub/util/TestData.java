package org.hadiroyan.retailhub.util;

import java.math.BigDecimal;
import java.util.UUID;

import org.hadiroyan.retailhub.model.Category;
import org.hadiroyan.retailhub.model.Product;
import org.hadiroyan.retailhub.model.PurchaseOrder;
import org.hadiroyan.retailhub.model.SalesOrder;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.model.Supplier;
import org.hadiroyan.retailhub.model.User;

/** Persists rows for repository tests. Call it from a test with {@code @TestTransaction}. */
public class TestData {

    private TestData() {
    }

    public static Store store(String status) {
        Store store = new Store();
        store.owner = User.findById(TestConstanst.OWNER_ID);
        store.name = "Test Store";
        store.slug = "test-store-" + UUID.randomUUID();
        store.status = status;
        store.persist();
        return store;
    }

    public static Product product(Store store, Category category, String name, long price, String status) {
        Product product = new Product();
        product.store = store;
        product.category = category;
        product.sku = "SKU-" + UUID.randomUUID();
        product.name = name;
        product.price = BigDecimal.valueOf(price);
        product.status = status;
        product.persist();
        return product;
    }

    public static Supplier supplier(Store store, String name) {
        Supplier supplier = new Supplier();
        supplier.store = store;
        supplier.name = name;
        supplier.persist();
        return supplier;
    }

    public static SalesOrder order(Store store, UUID customerId, String status) {
        SalesOrder order = new SalesOrder();
        order.store = store;
        order.customer = User.findById(customerId);
        order.orderNumber = "TRX-" + UUID.randomUUID();
        order.status = status;
        order.persist();
        return order;
    }

    public static PurchaseOrder purchaseOrder(Store store, Supplier supplier, String status) {
        PurchaseOrder order = new PurchaseOrder();
        order.store = store;
        order.supplier = supplier;
        order.orderNumber = "PO-" + UUID.randomUUID();
        order.status = status;
        order.persist();
        return order;
    }
}
