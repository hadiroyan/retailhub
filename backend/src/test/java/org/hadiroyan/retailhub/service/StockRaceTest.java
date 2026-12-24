package org.hadiroyan.retailhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.hadiroyan.retailhub.dto.request.CreateOrderItemRequest;
import org.hadiroyan.retailhub.dto.request.CreateOrderRequest;
import org.hadiroyan.retailhub.dto.request.UpdateOrderStatusRequest;
import org.hadiroyan.retailhub.dto.request.UpdatePurchaseOrderStatusRequest;
import org.hadiroyan.retailhub.exception.BadRequestException;
import org.hadiroyan.retailhub.model.Product;
import org.hadiroyan.retailhub.model.PurchaseOrder;
import org.hadiroyan.retailhub.model.PurchaseOrderItem;
import org.hadiroyan.retailhub.model.Role;
import org.hadiroyan.retailhub.model.SalesOrder;
import org.hadiroyan.retailhub.model.SalesOrderItem;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.model.Supplier;
import org.hadiroyan.retailhub.model.User;
import org.hadiroyan.retailhub.model.UserRole;
import org.hadiroyan.retailhub.util.TestConstanst;
import org.hadiroyan.retailhub.util.TestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

/** Repeated requests, or requests that change the same data at the same time, with the real database. */
@QuarkusTest
class StockRaceTest {

    @Inject
    OrderService orderService;

    @Inject
    PurchaseOrderService purchaseOrderService;

    UUID storeId;
    UUID supplierId;
    UUID productId;

    @BeforeEach
    void setUp() {
        QuarkusTransaction.requiringNew().run(() -> {
            Store store = TestData.store("ACTIVE");
            new UserRole(User.findById(TestConstanst.OWNER_ID), Role.find("name", "OWNER").firstResult(), store.id)
                    .persist();
            Product product = TestData.product(store, null, "Race", 100, "ACTIVE");
            product.stockQuantity = 1;
            storeId = store.id;
            productId = product.id;
            supplierId = TestData.supplier(store, "Supplier").id;
        });
    }

    @AfterEach
    void cleanUp() {
        QuarkusTransaction.requiringNew().run(() -> {
            SalesOrder.delete("store.id", storeId);
            PurchaseOrder.delete("store.id", storeId);
            UserRole.delete("storeId", storeId);
            Store.deleteById(storeId);
        });
    }

    @RepeatedTest(3)
    void should_sell_the_last_item_only_once() throws Exception {
        UUID first = salesOrder("PENDING");
        UUID second = salesOrder("PENDING");

        int succeeded = runTogether(() -> updateOrder(first, "PROCESSING"), () -> updateOrder(second, "PROCESSING"));

        assertEquals(1, succeeded);
        assertEquals(0, stock());
    }

    @RepeatedTest(3)
    void should_not_ship_and_cancel_the_same_order() throws Exception {
        UUID order = salesOrder("PROCESSING");

        int succeeded = runTogether(() -> updateOrder(order, "SHIPPED"),
                () -> orderService.cancelOrder(order, TestConstanst.CUSTOMER_ID));

        assertEquals(1, succeeded);
    }

    @RepeatedTest(3)
    void should_receive_the_same_purchase_order_only_once() throws Exception {
        UUID order = purchaseOrder();

        int succeeded = runTogether(() -> receive(order), () -> receive(order));

        assertEquals(1, succeeded);
        assertEquals(11, stock());
    }

    @RepeatedTest(3)
    void should_keep_both_changes_when_stock_is_received_and_restored_together() throws Exception {
        UUID received = purchaseOrder();
        UUID cancelled = salesOrder("PROCESSING");

        int succeeded = runTogether(() -> receive(received),
                () -> orderService.cancelOrder(cancelled, TestConstanst.CUSTOMER_ID));

        assertEquals(2, succeeded);
        assertEquals(12, stock());
    }

    @Test
    void should_not_overwrite_stock_when_only_other_product_fields_change() {
        QuarkusTransaction.requiringNew().run(() -> {
            Product product = Product.findById(productId);
            QuarkusTransaction.requiringNew()
                    .run(() -> Product.update("stockQuantity = 7 WHERE id = ?1", productId));
            product.name = "Renamed";
        });

        assertEquals(7, stock());
    }

    @RepeatedTest(3)
    void should_create_one_order_when_the_same_request_arrives_twice_together() throws Exception {
        UUID key = UUID.randomUUID();

        int succeeded = runTogether(() -> createOrder(TestConstanst.CUSTOMER_EMAIL, key),
                () -> createOrder(TestConstanst.CUSTOMER_EMAIL, key));

        assertEquals(2, succeeded);
        assertEquals(1, orderCount());
    }

    @Test
    void should_return_the_existing_order_on_retry_even_after_the_store_closed() {
        UUID key = UUID.randomUUID();
        UUID first = createOrder(TestConstanst.CUSTOMER_EMAIL, key);
        QuarkusTransaction.requiringNew().run(() -> Store.update("status = 'CLOSED' WHERE id = ?1", storeId));

        assertEquals(first, createOrder(TestConstanst.CUSTOMER_EMAIL, key));
        assertEquals(1, orderCount());
    }

    @Test
    void should_not_save_an_order_above_the_stock() {
        QuarkusTransaction.requiringNew().run(() -> Product.update("stockQuantity = 0 WHERE id = ?1", productId));

        assertThrows(BadRequestException.class, () -> createOrder(TestConstanst.CUSTOMER_EMAIL, UUID.randomUUID()));

        assertEquals(0, orderCount());
    }

    @Test
    void should_create_separate_orders_for_another_key_another_customer_or_no_key() {
        UUID key = UUID.randomUUID();
        createOrder(TestConstanst.CUSTOMER_EMAIL, key);
        createOrder(TestConstanst.CUSTOMER_EMAIL, UUID.randomUUID());
        createOrder(TestConstanst.OWNER_EMAIL, key);
        createOrder(TestConstanst.CUSTOMER_EMAIL, null);
        createOrder(TestConstanst.CUSTOMER_EMAIL, null);

        assertEquals(5, orderCount());
    }

    private UUID createOrder(String email, UUID key) {
        CreateOrderItemRequest item = new CreateOrderItemRequest();
        item.productId = productId;
        item.quantity = 1;
        CreateOrderRequest request = new CreateOrderRequest();
        request.storeId = storeId;
        request.recipientName = "Budi";
        request.phone = "0812";
        request.shippingAddress = "Jakarta";
        request.items = List.of(item);
        request.idempotencyKey = key;
        return orderService.createOrder(email, request).id;
    }

    private long orderCount() {
        return QuarkusTransaction.requiringNew().call(() -> SalesOrder.count("store.id", storeId));
    }

    /** Starts both actions together and returns how many succeeded. */
    private int runTogether(Runnable first, Runnable second) throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<?>> results = new ArrayList<>();
            for (Runnable action : List.of(first, second)) {
                results.add(pool.submit(() -> {
                    start.await();
                    action.run();
                    return null;
                }));
            }
            int succeeded = 0;
            for (Future<?> result : results) {
                try {
                    result.get(20, TimeUnit.SECONDS);
                    succeeded++;
                } catch (ExecutionException e) {
                    assertInstanceOf(BadRequestException.class, e.getCause());
                }
            }
            return succeeded;
        } finally {
            pool.shutdownNow();
        }
    }

    private void updateOrder(UUID orderId, String status) {
        UpdateOrderStatusRequest request = new UpdateOrderStatusRequest();
        request.status = status;
        orderService.updateOrderStatus(orderId, TestConstanst.OWNER_ID, request);
    }

    private void receive(UUID orderId) {
        UpdatePurchaseOrderStatusRequest request = new UpdatePurchaseOrderStatusRequest();
        request.status = "RECEIVED";
        purchaseOrderService.updateStatus(storeId, orderId, TestConstanst.OWNER_ID, request);
    }

    private int stock() {
        return QuarkusTransaction.requiringNew().call(() -> Product.<Product>findById(productId).stockQuantity);
    }

    private UUID salesOrder(String status) {
        return QuarkusTransaction.requiringNew().call(() -> {
            SalesOrderItem item = new SalesOrderItem();
            item.salesOrder = TestData.order(Store.findById(storeId), TestConstanst.CUSTOMER_ID, status);
            item.product = Product.findById(productId);
            item.quantity = 1;
            item.unitPrice = item.product.price;
            item.subtotal = item.product.price;
            item.persist();
            return item.salesOrder.id;
        });
    }

    private UUID purchaseOrder() {
        return QuarkusTransaction.requiringNew().call(() -> {
            PurchaseOrderItem item = new PurchaseOrderItem();
            item.purchaseOrder = TestData.purchaseOrder(Store.findById(storeId), Supplier.findById(supplierId),
                    "CONFIRMED");
            item.product = Product.findById(productId);
            item.quantity = 10;
            item.unitPrice = item.product.price;
            item.subtotal = item.product.price;
            item.persist();
            return item.purchaseOrder.id;
        });
    }
}
