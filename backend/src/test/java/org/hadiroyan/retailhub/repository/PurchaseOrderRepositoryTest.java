package org.hadiroyan.retailhub.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.hadiroyan.retailhub.model.PurchaseOrder;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.model.Supplier;
import org.hadiroyan.retailhub.util.TestData;
import org.junit.jupiter.api.Test;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

@QuarkusTest
class PurchaseOrderRepositoryTest {

    @Inject
    PurchaseOrderRepository purchaseOrderRepository;

    // findByStore()
    @Test
    @TestTransaction
    void should_find_purchase_orders_with_and_without_status_filter() {
        Store store = TestData.store("ACTIVE");
        Supplier supplier = TestData.supplier(store, "PT Sumber");
        PurchaseOrder pending = TestData.purchaseOrder(store, supplier, "PENDING");
        TestData.purchaseOrder(store, supplier, "RECEIVED");

        List<PurchaseOrder> filtered = purchaseOrderRepository.findByStore(store.id, "PENDING", 0, 10);

        assertEquals(List.of(pending.id), filtered.stream().map(o -> o.id).toList());
        assertEquals(2, purchaseOrderRepository.findByStore(store.id, null, 0, 10).size());
        assertEquals(1, purchaseOrderRepository.findByStore(store.id, null, 0, 1).size());
    }

    @Test
    @TestTransaction
    void should_not_find_purchase_orders_of_another_store() {
        Store store = TestData.store("ACTIVE");
        TestData.purchaseOrder(store, TestData.supplier(store, "PT Sumber"), "PENDING");
        Store emptyStore = TestData.store("ACTIVE");

        assertTrue(purchaseOrderRepository.findByStore(emptyStore.id, null, 0, 10).isEmpty());
    }

    // countByStore()
    @Test
    @TestTransaction
    void should_count_purchase_orders_with_and_without_status_filter() {
        Store store = TestData.store("ACTIVE");
        Supplier supplier = TestData.supplier(store, "PT Sumber");
        TestData.purchaseOrder(store, supplier, "PENDING");
        TestData.purchaseOrder(store, supplier, "RECEIVED");

        assertEquals(1, purchaseOrderRepository.countByStore(store.id, "PENDING"));
        assertEquals(2, purchaseOrderRepository.countByStore(store.id, null));
    }

    @Test
    void should_return_zero_for_unknown_store() {
        assertEquals(0, purchaseOrderRepository.countByStore(UUID.randomUUID(), null));
    }

    // findByIdAndStore()
    @Test
    @TestTransaction
    void should_find_purchase_order_in_its_store() {
        Store store = TestData.store("ACTIVE");
        PurchaseOrder order = TestData.purchaseOrder(store, TestData.supplier(store, "PT Sumber"), "PENDING");

        assertEquals(order.id, purchaseOrderRepository.findByIdAndStore(order.id, store.id).orElseThrow().id);
    }

    @Test
    @TestTransaction
    void should_not_find_purchase_order_through_another_store() {
        Store store = TestData.store("ACTIVE");
        PurchaseOrder order = TestData.purchaseOrder(store, TestData.supplier(store, "PT Sumber"), "PENDING");
        Store anotherStore = TestData.store("ACTIVE");

        assertTrue(purchaseOrderRepository.findByIdAndStore(order.id, anotherStore.id).isEmpty());
    }
}
