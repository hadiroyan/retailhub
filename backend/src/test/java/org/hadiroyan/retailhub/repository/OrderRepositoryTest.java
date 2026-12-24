package org.hadiroyan.retailhub.repository;

import static org.hadiroyan.retailhub.util.TestConstanst.CUSTOMER_ID;
import static org.hadiroyan.retailhub.util.TestConstanst.OAUTH_USER_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.hadiroyan.retailhub.model.SalesOrder;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.util.TestData;
import org.junit.jupiter.api.Test;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

@QuarkusTest
class OrderRepositoryTest {

    @Inject
    OrderRepository orderRepository;

    // findByCustomer()
    @Test
    @TestTransaction
    void should_find_customer_orders_newest_first() throws InterruptedException {
        Store store = TestData.store("ACTIVE");
        SalesOrder older = TestData.order(store, CUSTOMER_ID, "PENDING");
        orderRepository.flush();
        Thread.sleep(5); // createdAt is set on flush
        SalesOrder newer = TestData.order(store, CUSTOMER_ID, "PENDING");

        List<SalesOrder> result = orderRepository.findByCustomer(CUSTOMER_ID, 0, 10);

        assertEquals(List.of(newer.id, older.id), result.stream().map(o -> o.id).toList());
        assertEquals(1, orderRepository.findByCustomer(CUSTOMER_ID, 0, 1).size());
    }

    @Test
    @TestTransaction
    void should_not_find_orders_of_another_customer() {
        TestData.order(TestData.store("ACTIVE"), OAUTH_USER_ID, "PENDING");

        assertTrue(orderRepository.findByCustomer(CUSTOMER_ID, 0, 10).isEmpty());
    }

    // countByCustomer()
    @Test
    @TestTransaction
    void should_count_customer_orders() {
        Store store = TestData.store("ACTIVE");
        TestData.order(store, CUSTOMER_ID, "PENDING");
        TestData.order(store, CUSTOMER_ID, "CANCELLED");

        assertEquals(2, orderRepository.countByCustomer(CUSTOMER_ID));
    }

    @Test
    @TestTransaction
    void should_not_count_orders_of_another_customer() {
        TestData.order(TestData.store("ACTIVE"), OAUTH_USER_ID, "PENDING");

        assertEquals(0, orderRepository.countByCustomer(CUSTOMER_ID));
    }

    // findByStore()
    @Test
    @TestTransaction
    void should_find_store_orders_with_and_without_status_filter() {
        Store store = TestData.store("ACTIVE");
        SalesOrder pending = TestData.order(store, CUSTOMER_ID, "PENDING");
        TestData.order(store, CUSTOMER_ID, "SHIPPED");

        List<SalesOrder> filtered = orderRepository.findByStore(store.id, "PENDING", 0, 10);

        assertEquals(List.of(pending.id), filtered.stream().map(o -> o.id).toList());
        assertEquals(2, orderRepository.findByStore(store.id, null, 0, 10).size());
        assertEquals(2, orderRepository.findByStore(store.id, " ", 0, 10).size());
    }

    @Test
    @TestTransaction
    void should_not_find_orders_of_another_store() {
        TestData.order(TestData.store("ACTIVE"), CUSTOMER_ID, "PENDING");
        Store emptyStore = TestData.store("ACTIVE");

        assertTrue(orderRepository.findByStore(emptyStore.id, null, 0, 10).isEmpty());
        assertTrue(orderRepository.findByStore(emptyStore.id, "PENDING", 0, 10).isEmpty());
    }

    // countByStore()
    @Test
    @TestTransaction
    void should_count_store_orders_with_and_without_status_filter() {
        Store store = TestData.store("ACTIVE");
        TestData.order(store, CUSTOMER_ID, "PENDING");
        TestData.order(store, CUSTOMER_ID, "SHIPPED");

        assertEquals(1, orderRepository.countByStore(store.id, "PENDING"));
        assertEquals(2, orderRepository.countByStore(store.id, null));
    }

    @Test
    void should_return_zero_for_unknown_store() {
        assertEquals(0, orderRepository.countByStore(UUID.randomUUID(), null));
        assertEquals(0, orderRepository.countByStore(UUID.randomUUID(), "PENDING"));
    }
}
