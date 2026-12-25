package org.hadiroyan.retailhub.repository;

import static org.hadiroyan.retailhub.util.TestConstanst.OWNER_EMAIL;
import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.hadiroyan.retailhub.model.Category;
import org.hadiroyan.retailhub.model.Product;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.model.User;
import org.junit.jupiter.api.Test;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.hadiroyan.retailhub.util.TestData;

@QuarkusTest
public class ProductRepositoryTest {

    @Inject
    ProductRepository productRepository;

    @Inject
    CategoryRepository categoryRepository;

    @Inject
    StoreRepository storeRepository;

    @Inject
    UserRepository userRepository;

    @Test
    @TestTransaction
    void should_find_product_by_store_and_sku() {
        Store store = createStore();
        Product product = createProduct(store, null, "SKU-001", "iPhone 15", BigDecimal.valueOf(15000));

        Optional<Product> result = productRepository.findByStoreAndSku(store.id, product.sku);

        assertTrue(result.isPresent());
        assertEquals("iPhone 15", result.get().name);
    }

    @Test
    @TestTransaction
    void should_return_empty_when_sku_not_found_in_store() {
        Store store = createStore();

        Optional<Product> result = productRepository.findByStoreAndSku(store.id, "SKU-NOT-AVAILABLE");

        assertTrue(result.isEmpty());
    }

    @Test
    @TestTransaction
    void should_return_true_when_sku_exists_in_store() {
        Store store = createStore();
        Product product = createProduct(store, null, "SKU-001", "iPhone 15", BigDecimal.valueOf(15000));

        assertTrue(productRepository.existsByStoreAndSku(store.id, product.sku));
    }

    @Test
    @TestTransaction
    void should_return_false_when_sku_not_exists_in_store() {
        Store store = createStore();

        assertFalse(productRepository.existsByStoreAndSku(store.id, "SKU-NOT-AVAILABLE"));
    }

    @Test
    @TestTransaction
    void should_filter_products_by_name_case_insensitive() {
        Store store = createStore();
        createProduct(store, null, "SKU-001", "iPhone 15", BigDecimal.valueOf(15000));
        createProduct(store, null, "SKU-002", "Samsung Galaxy", BigDecimal.valueOf(12000));

        List<Product> result = productRepository.findByStore(store.id, "iphone", null, null, 0, 10);

        assertEquals(1, result.size());
        assertEquals("iPhone 15", result.get(0).name);
    }

    @Test
    @TestTransaction
    void should_return_all_products_when_name_filter_is_null() {
        Store store = createStore();
        createProduct(store, null, "SKU-001", "iPhone 15", BigDecimal.valueOf(15000));
        createProduct(store, null, "SKU-002", "Samsung Galaxy", BigDecimal.valueOf(12000));

        List<Product> result = productRepository.findByStore(store.id, null, null, null, 0, 10);

        assertEquals(2, result.size());
    }

    @Test
    @TestTransaction
    void should_filter_products_by_category() {
        Store store = createStore();
        Category elektronik = createCategory(store, "Elektronik");
        Category fashion = createCategory(store, "Fashion");

        createProduct(store, elektronik, "SKU-001", "iPhone 15", BigDecimal.valueOf(15000));
        createProduct(store, fashion, "SKU-002", "Polo Shirts", BigDecimal.valueOf(100));

        List<Product> result = productRepository.findByStore(store.id, null, elektronik.id, null, 0, 10);

        assertEquals(1, result.size());
        assertEquals("iPhone 15", result.get(0).name);
    }

    @Test
    @TestTransaction
    void should_return_all_products_when_category_filter_is_null() {
        Store store = createStore();
        Category elektronik = createCategory(store, "Elektronik");
        createProduct(store, elektronik, "SKU-001", "iPhone 15", BigDecimal.valueOf(15000));
        createProduct(store, null, "SKU-002", "Uncategorized", BigDecimal.valueOf(500));

        List<Product> result = productRepository.findByStore(store.id, null, null, null, 0, 10);

        assertEquals(2, result.size());
    }

    @Test
    @TestTransaction
    void should_sort_products_by_price_ascending() {
        Store store = createStore();
        createProduct(store, null, "SKU-001", "Expensive", BigDecimal.valueOf(20000));
        createProduct(store, null, "SKU-002", "Cheap", BigDecimal.valueOf(5000));
        createProduct(store, null, "SKU-003", "Medium", BigDecimal.valueOf(10000));

        List<Product> result = productRepository.findByStore(store.id, null, null, "asc", 0, 10);

        assertEquals(BigDecimal.valueOf(5000), result.get(0).price);
        assertEquals(BigDecimal.valueOf(10000), result.get(1).price);
        assertEquals(BigDecimal.valueOf(20000), result.get(2).price);
    }

    @Test
    @TestTransaction
    void should_count_all_products_in_store() {
        Store store = createStore();
        createProduct(store, null, "SKU-001", "iPhone 15", BigDecimal.valueOf(15000));
        createProduct(store, null, "SKU-002", "Samsung Galaxy", BigDecimal.valueOf(10000));

        long count = productRepository.countAllByStore(store.id);

        assertEquals(2, count);
    }

    private Store createStore() {
        User owner = userRepository.findByEmail(OWNER_EMAIL)
                .orElseThrow(() -> new RuntimeException("Test owner not found"));

        Store store = new Store();
        store.owner = owner;
        store.name = "Test Store";
        store.slug = "test-store-" + UUID.randomUUID();
        store.status = "ACTIVE";
        storeRepository.persist(store);
        return store;
    }

    private Category createCategory(Store store, String name) {
        Category category = new Category();
        category.store = store;
        category.name = name;
        category.slug = name.toLowerCase() + "-" + UUID.randomUUID();
        categoryRepository.persist(category);
        return category;
    }

    private Product createProduct(Store store, Category category,
            String skuPrefix, String name, BigDecimal price) {
        Product product = new Product();
        product.store = store;
        product.category = category;
        product.sku = skuPrefix + "-" + UUID.randomUUID();
        product.name = name;
        product.price = price;
        product.status = "ACTIVE";
        productRepository.persist(product);
        return product;
    }

    @Test
    void should_return_no_products_for_unknown_store() {
        assertTrue(productRepository.findByStore(UUID.randomUUID(), null, null, null, 0, 10).isEmpty());
        assertEquals(0, productRepository.countAllByStore(UUID.randomUUID()));
    }

    // countByStore
    @Test
    @TestTransaction
    void should_count_products_with_the_same_filter_as_the_list() {
        Store store = createStore();
        Category phones = createCategory(store, "Phones");
        createProduct(store, phones, "SKU-001", "iPhone 15", BigDecimal.valueOf(15000));
        createProduct(store, null, "SKU-002", "iPhone Case", BigDecimal.valueOf(100));

        assertEquals(2, productRepository.countByStore(store.id, "iphone", null));
        assertEquals(1, productRepository.countByStore(store.id, "iphone", phones.id));
    }

    @Test
    @TestTransaction
    void should_count_zero_when_filter_does_not_match() {
        Store store = createStore();
        createProduct(store, null, "SKU-001", "iPhone 15", BigDecimal.valueOf(15000));

        assertEquals(0, productRepository.countByStore(store.id, "samsung", null));
        assertEquals(0, productRepository.countByStore(UUID.randomUUID(), null, null));
    }

    @Test
    @TestTransaction
    void should_count_only_products_of_the_store_below_the_minimum_stock() {
        Store store = createStore();
        createProduct(store, null, "SKU-001", "Low", BigDecimal.TEN).stockQuantity = 9;
        createProduct(store, null, "SKU-002", "At minimum", BigDecimal.TEN).stockQuantity = 10;
        createProduct(createStore(), null, "SKU-003", "Low in another store", BigDecimal.TEN).stockQuantity = 0;

        assertEquals(1, productRepository.countLowStock(store.id));
        assertEquals(0, productRepository.countLowStock(UUID.randomUUID()));
    }

    // findPublicByStore, countPublicByStore and findPublicByStoreAndSku
    @Test
    @TestTransaction
    void should_find_active_and_out_of_stock_products_for_the_public() {
        Store store = createStore();
        Product active = TestData.product(store, null, "Active", 200, "ACTIVE");
        TestData.product(store, null, "Sold out", 100, "OUT_OF_STOCK");

        List<Product> result = productRepository.findPublicByStore(store.id, null, null, "asc", 0, 10);

        assertEquals(List.of("Sold out", "Active"), result.stream().map(p -> p.name).toList());
        assertEquals(2, productRepository.countPublicByStore(store.id, null, null));
        assertEquals(1, productRepository.countPublicByStore(store.id, "active", null));
        assertTrue(productRepository.findPublicByStoreAndSku(store.id, active.sku).isPresent());
    }

    @Test
    @TestTransaction
    void should_hide_draft_products_from_the_public_but_not_from_the_store() {
        Store store = createStore();
        Product draft = TestData.product(store, null, "Draft", 100, "DRAFT");

        assertTrue(productRepository.findPublicByStore(store.id, null, null, null, 0, 10).isEmpty());
        assertEquals(0, productRepository.countPublicByStore(store.id, null, null));
        assertTrue(productRepository.findPublicByStoreAndSku(store.id, draft.sku).isEmpty());

        assertEquals(1, productRepository.findByStore(store.id, null, null, null, 0, 10).size());
        assertTrue(productRepository.findByStoreAndSku(store.id, draft.sku).isPresent());
    }

    // existsByStoreAndSkuAndIdNot
    @Test
    @TestTransaction
    void should_return_true_when_sku_is_used_by_another_product() {
        Store store = createStore();
        Product product = createProduct(store, null, "SKU-001", "iPhone 15", BigDecimal.valueOf(15000));

        assertTrue(productRepository.existsByStoreAndSkuAndIdNot(store.id, product.sku, UUID.randomUUID()));
    }

    @Test
    @TestTransaction
    void should_return_false_when_sku_belongs_to_the_same_product() {
        Store store = createStore();
        Product product = createProduct(store, null, "SKU-001", "iPhone 15", BigDecimal.valueOf(15000));

        assertFalse(productRepository.existsByStoreAndSkuAndIdNot(store.id, product.sku, product.id));
    }

    // findAllActive and countAllActive
    @Test
    @TestTransaction
    void should_find_active_products_with_all_filters() {
        Store store = createStore();
        Category phones = createCategory(store, "Phones");
        createProduct(store, phones, "SKU-001", "iPhone 15", BigDecimal.valueOf(15000));
        createProduct(store, phones, "SKU-002", "iPhone 14", BigDecimal.valueOf(10000));
        createProduct(store, null, "SKU-003", "iPhone Case", BigDecimal.valueOf(100));

        List<Product> result = productRepository.findAllActive("IPHONE", store.id, phones.id, "asc", 0, 10);

        assertEquals(List.of("iPhone 14", "iPhone 15"), result.stream().map(p -> p.name).toList());
        assertEquals(2, productRepository.countAllActive("IPHONE", store.id, phones.id));
        assertEquals("iPhone 15",
                productRepository.findAllActive(null, store.id, null, "desc", 0, 1).get(0).name);
        assertEquals(3, productRepository.findAllActive(null, store.id, null, null, 0, 10).size());
    }

    @Test
    @TestTransaction
    void should_not_find_draft_products_or_products_of_inactive_stores() {
        Store active = TestData.store("ACTIVE");
        Store suspended = TestData.store("SUSPEND");
        TestData.product(active, null, "Draft", 100, "DRAFT");
        TestData.product(suspended, null, "Hidden", 100, "ACTIVE");

        assertTrue(productRepository.findAllActive(null, active.id, null, null, 0, 10).isEmpty());
        assertTrue(productRepository.findAllActive(null, suspended.id, null, null, 0, 10).isEmpty());
        assertEquals(0, productRepository.countAllActive(null, active.id, null));
        assertEquals(0, productRepository.countAllActive(null, suspended.id, null));
    }
}
