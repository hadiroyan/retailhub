package org.hadiroyan.retailhub.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.model.Supplier;
import org.hadiroyan.retailhub.util.TestData;
import org.junit.jupiter.api.Test;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

@QuarkusTest
class SupplierRepositoryTest {

    @Inject
    SupplierRepository supplierRepository;

    // findByStore()
    @Test
    @TestTransaction
    void should_find_suppliers_ordered_by_name_and_paged() {
        Store store = TestData.store("ACTIVE");
        TestData.supplier(store, "Charlie");
        TestData.supplier(store, "Alpha");
        TestData.supplier(store, "Bravo");

        List<Supplier> firstPage = supplierRepository.findByStore(store.id, 0, 2);
        List<Supplier> secondPage = supplierRepository.findByStore(store.id, 1, 2);

        assertEquals(List.of("Alpha", "Bravo"), firstPage.stream().map(s -> s.name).toList());
        assertEquals(List.of("Charlie"), secondPage.stream().map(s -> s.name).toList());
    }

    @Test
    @TestTransaction
    void should_not_find_suppliers_of_another_store() {
        TestData.supplier(TestData.store("ACTIVE"), "Alpha");

        assertTrue(supplierRepository.findByStore(TestData.store("ACTIVE").id, 0, 10).isEmpty());
    }

    // countByStore()
    @Test
    @TestTransaction
    void should_count_suppliers_in_store() {
        Store store = TestData.store("ACTIVE");
        TestData.supplier(store, "Alpha");
        TestData.supplier(store, "Bravo");

        assertEquals(2, supplierRepository.countByStore(store.id));
    }

    @Test
    void should_return_zero_for_unknown_store() {
        assertEquals(0, supplierRepository.countByStore(UUID.randomUUID()));
    }

    // findByIdAndStore()
    @Test
    @TestTransaction
    void should_find_supplier_in_its_store() {
        Store store = TestData.store("ACTIVE");
        Supplier supplier = TestData.supplier(store, "Alpha");

        assertEquals(supplier.id, supplierRepository.findByIdAndStore(supplier.id, store.id).orElseThrow().id);
    }

    @Test
    @TestTransaction
    void should_not_find_supplier_through_another_store() {
        Supplier supplier = TestData.supplier(TestData.store("ACTIVE"), "Alpha");

        assertTrue(supplierRepository.findByIdAndStore(supplier.id, TestData.store("ACTIVE").id).isEmpty());
    }

    // existsByNameAndStore()
    @Test
    @TestTransaction
    void should_match_supplier_name_case_insensitive() {
        Store store = TestData.store("ACTIVE");
        TestData.supplier(store, "PT Sumber");

        assertTrue(supplierRepository.existsByNameAndStore(store.id, "pt sumber"));
    }

    @Test
    @TestTransaction
    void should_not_match_supplier_name_of_another_store() {
        TestData.supplier(TestData.store("ACTIVE"), "PT Sumber");

        assertFalse(supplierRepository.existsByNameAndStore(TestData.store("ACTIVE").id, "PT Sumber"));
    }
}
