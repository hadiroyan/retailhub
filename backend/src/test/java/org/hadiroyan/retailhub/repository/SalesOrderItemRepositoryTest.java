package org.hadiroyan.retailhub.repository;

import static org.hadiroyan.retailhub.util.TestConstanst.CUSTOMER_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.hadiroyan.retailhub.model.SalesOrder;
import org.hadiroyan.retailhub.model.SalesOrderItem;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.util.TestData;
import org.junit.jupiter.api.Test;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

@QuarkusTest
class SalesOrderItemRepositoryTest {

    @Inject
    SalesOrderItemRepository salesOrderItemRepository;

    @Test
    @TestTransaction
    void should_find_and_count_items_of_the_order() {
        Store store = TestData.store("ACTIVE");
        SalesOrder order = TestData.order(store, CUSTOMER_ID, "PENDING");
        SalesOrderItem item = persistItem(store, order);
        persistItem(store, TestData.order(store, CUSTOMER_ID, "PENDING"));

        List<SalesOrderItem> result = salesOrderItemRepository.findByOrderId(order.id);

        assertEquals(List.of(item.id), result.stream().map(i -> i.id).toList());
        assertEquals(1, salesOrderItemRepository.countByOrderId(order.id));
    }

    @Test
    void should_find_nothing_for_unknown_order() {
        assertTrue(salesOrderItemRepository.findByOrderId(UUID.randomUUID()).isEmpty());
        assertEquals(0, salesOrderItemRepository.countByOrderId(UUID.randomUUID()));
    }

    private SalesOrderItem persistItem(Store store, SalesOrder order) {
        SalesOrderItem item = new SalesOrderItem();
        item.salesOrder = order;
        item.product = TestData.product(store, null, "iPhone 15", 15000, "ACTIVE");
        item.quantity = 1;
        item.unitPrice = item.product.price;
        item.subtotal = item.product.price;
        item.persist();
        return item;
    }
}
