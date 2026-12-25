package org.hadiroyan.retailhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.hadiroyan.retailhub.dto.request.CreateProductRequest;
import org.hadiroyan.retailhub.dto.request.UpdateProductRequest;
import org.hadiroyan.retailhub.dto.response.PagedResponse;
import org.hadiroyan.retailhub.dto.response.ProductDetailResponse;
import org.hadiroyan.retailhub.dto.response.ProductResponse;
import org.hadiroyan.retailhub.exception.BadRequestException;
import org.hadiroyan.retailhub.mapper.ProductMapper;
import org.hadiroyan.retailhub.model.Product;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.repository.CategoryRepository;
import org.hadiroyan.retailhub.repository.ProductRepository;
import org.hadiroyan.retailhub.repository.StoreRepository;
import org.hadiroyan.retailhub.repository.UserRoleRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.hadiroyan.retailhub.exception.ConflictException;
import org.hadiroyan.retailhub.exception.ForbiddenException;
import org.hadiroyan.retailhub.exception.NotFoundException;

@QuarkusTest
class ProductServiceTest {

    @Inject
    ProductService productService;

    @InjectMock
    ProductRepository productRepository;

    @InjectMock
    CategoryRepository categoryRepository;

    @InjectMock
    StoreRepository storeRepository;

    @InjectMock
    UserRoleRepository userRoleRepository;

    @InjectMock
    ProductMapper productMapper;

    UUID storeId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    UUID productId = UUID.randomUUID();

    Store store;
    Product product;

    @BeforeEach
    void setUp() {
        store = new Store();
        store.id = storeId;

        product = new Product();
        product.id = productId;
        product.sku = "SKU-001";
        product.name = "iPhone 15";
        product.price = BigDecimal.valueOf(15000);
        product.store = store;
    }

    // create product
    @Test
    void should_create_product_success() {

        CreateProductRequest request = new CreateProductRequest();
        request.sku = "SKU-001";
        request.name = "iPhone 15";
        request.price = BigDecimal.valueOf(15000);

        ProductDetailResponse response = new ProductDetailResponse();
        response.sku = "SKU-001";

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(store));

        when(userRoleRepository.userHasAnyRoleInStore(
                userId, Set.of("OWNER", "ADMIN", "MANAGER"), storeId))
                .thenReturn(true);

        when(productRepository.existsByStoreAndSku(storeId, "SKU-001"))
                .thenReturn(false);

        when(productMapper.toDetailResponse(any()))
                .thenReturn(response);

        ProductDetailResponse result =
                productService.createProduct(storeId, userId, request);

        assertNotNull(result);
        assertEquals("SKU-001", result.sku);

        verify(productRepository).persist(any(Product.class));
    }

    @Test
    void should_throw_error_when_sku_already_exists() {

        CreateProductRequest request = new CreateProductRequest();
        request.sku = "SKU-001";

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(store));

        when(userRoleRepository.userHasAnyRoleInStore(
                userId, Set.of("OWNER", "ADMIN", "MANAGER"), storeId))
                .thenReturn(true);

        when(productRepository.existsByStoreAndSku(storeId, "SKU-001"))
                .thenReturn(true);

        assertThrows(BadRequestException.class,
                () -> productService.createProduct(storeId, userId, request));

        verify(productRepository, never()).persist(any(Product.class));
    }

    // list products
    @Test
    void should_list_products_success() {

        ProductResponse response = new ProductResponse();
        response.sku = "SKU-001";

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(store));

        when(productRepository.findPublicByStore(storeId, null, null, null, 0, 10))
                .thenReturn(List.of(product));

        when(productRepository.countPublicByStore(storeId, null, null))
                .thenReturn(1L);

        when(productMapper.toResponse(product))
                .thenReturn(response);

        PagedResponse<ProductResponse> result =
                productService.listProducts(storeId, null, null, null, 0, 10);

        assertEquals(1, result.content.size());
    }

    // get product
    @Test
    void should_get_product_by_sku_success() {

        ProductResponse response = new ProductResponse();
        response.sku = "SKU-001";

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(store));

        when(productRepository.findPublicByStoreAndSku(storeId, "SKU-001"))
                .thenReturn(Optional.of(product));

        when(productMapper.toResponse(product))
                .thenReturn(response);

        ProductResponse result =
                productService.getProductBySku(storeId, "SKU-001");

        assertEquals("SKU-001", result.sku);
    }

    // update product
    @Test
    void should_update_product_success() {

        UpdateProductRequest request = new UpdateProductRequest();
        request.name = "iPhone 15 Pro";

        ProductDetailResponse response = new ProductDetailResponse();
        response.name = "iPhone 15 Pro";

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(store));

        when(userRoleRepository.userHasAnyRoleInStore(
                userId, Set.of("OWNER", "ADMIN", "MANAGER"), storeId))
                .thenReturn(true);

        when(productRepository.findByIdOptional(productId))
                .thenReturn(Optional.of(product));

        when(productMapper.toDetailResponse(product))
                .thenReturn(response);

        ProductDetailResponse result =
                productService.updateProduct(storeId, productId, userId, request);

        assertNotNull(result);

        assertEquals("iPhone 15 Pro", product.name);
    }

    @Test
    void should_update_stock_and_status_when_sent() {
        UpdateProductRequest request = new UpdateProductRequest();
        request.name = "iPhone 15";
        request.stockQuantity = 0;
        request.minStockLevel = 0;
        request.status = "DRAFT";

        mockStoreAccess(Set.of("OWNER", "ADMIN", "MANAGER"), true);
        when(productRepository.findByIdOptional(productId)).thenReturn(Optional.of(product));

        productService.updateProduct(storeId, productId, userId, request);

        assertEquals(0, product.stockQuantity);
        assertEquals(0, product.minStockLevel);
        assertEquals("DRAFT", product.status);
    }

    @Test
    void should_keep_stock_and_status_when_not_sent() {
        UpdateProductRequest request = new UpdateProductRequest();
        request.name = "iPhone 15 Pro";
        product.stockQuantity = 6;
        product.minStockLevel = 3;
        product.status = "DRAFT";

        mockStoreAccess(Set.of("OWNER", "ADMIN", "MANAGER"), true);
        when(productRepository.findByIdOptional(productId)).thenReturn(Optional.of(product));

        productService.updateProduct(storeId, productId, userId, request);

        assertEquals("iPhone 15 Pro", product.name);
        assertEquals(6, product.stockQuantity);
        assertEquals(3, product.minStockLevel);
        assertEquals("DRAFT", product.status);
    }

    // delete product
    @Test
    void should_delete_product_success() {

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(store));

        when(userRoleRepository.userHasAnyRoleInStore(
                userId, Set.of("OWNER", "ADMIN", "MANAGER"), storeId))
                .thenReturn(true);

        when(productRepository.findByIdOptional(productId))
                .thenReturn(Optional.of(product));

        productService.deleteProduct(storeId, productId, userId);

        verify(productRepository).delete(product);
    }

    // negative: access is rejected and data does not change
    @Test
    void should_not_create_product_when_user_has_no_write_role() {
        CreateProductRequest request = new CreateProductRequest();
        request.sku = "SKU-002";

        mockStoreAccess(Set.of("OWNER", "ADMIN", "MANAGER"), false);

        assertThrows(ForbiddenException.class,
                () -> productService.createProduct(storeId, userId, request));

        verify(productRepository, never()).persist(any(Product.class));
    }

    @Test
    void should_not_list_products_when_store_not_found() {
        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> productService.listProducts(storeId, null, null, null, 0, 10));

        verifyNoInteractions(productRepository);
    }

    @Test
    void should_throw_not_found_when_sku_does_not_exist() {
        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(store));
        when(productRepository.findPublicByStoreAndSku(storeId, "UNKNOWN")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> productService.getProductBySku(storeId, "UNKNOWN"));
    }

    @Test
    void should_not_update_product_when_user_has_no_write_role() {
        UpdateProductRequest request = new UpdateProductRequest();
        request.name = "Changed";

        mockStoreAccess(Set.of("OWNER", "ADMIN", "MANAGER"), false);
        when(productRepository.findByIdOptional(productId)).thenReturn(Optional.of(product));

        assertThrows(ForbiddenException.class,
                () -> productService.updateProduct(storeId, productId, userId, request));

        assertEquals("iPhone 15", product.name);
    }

    @Test
    void should_not_update_product_of_another_store() {
        UpdateProductRequest request = new UpdateProductRequest();
        request.name = "Changed";
        moveProductToAnotherStore();

        mockStoreAccess(Set.of("OWNER", "ADMIN", "MANAGER"), true);
        when(productRepository.findByIdOptional(productId)).thenReturn(Optional.of(product));

        assertThrows(BadRequestException.class,
                () -> productService.updateProduct(storeId, productId, userId, request));

        assertEquals("iPhone 15", product.name);
    }

    @Test
    void should_not_delete_product_when_user_has_no_write_role() {
        mockStoreAccess(Set.of("OWNER", "ADMIN", "MANAGER"), false);

        assertThrows(ForbiddenException.class,
                () -> productService.deleteProduct(storeId, productId, userId));

        verify(productRepository, never()).delete(any(Product.class));
    }

    @Test
    void should_not_delete_product_that_is_used_in_an_order() {
        mockStoreAccess(Set.of("OWNER", "ADMIN", "MANAGER"), true);
        when(productRepository.findByIdOptional(productId)).thenReturn(Optional.of(product));
        doThrow(new ConstraintViolationException("in use", new SQLException(), "fk_product"))
                .when(productRepository).flush();

        assertThrows(ConflictException.class,
                () -> productService.deleteProduct(storeId, productId, userId));
    }

    @Test
    void should_not_delete_product_of_another_store() {
        moveProductToAnotherStore();

        mockStoreAccess(Set.of("OWNER", "ADMIN", "MANAGER"), true);
        when(productRepository.findByIdOptional(productId)).thenReturn(Optional.of(product));

        assertThrows(BadRequestException.class,
                () -> productService.deleteProduct(storeId, productId, userId));

        verify(productRepository, never()).delete(any(Product.class));
    }

    // list products (global)
    @Test
    void should_list_products_global_with_store_info() {
        ProductResponse response = new ProductResponse();
        response.sku = "SKU-001";

        when(productRepository.findAllActive("iphone", storeId, null, "asc", 1, 20))
                .thenReturn(List.of(product));
        when(productRepository.countAllActive("iphone", storeId, null)).thenReturn(21L);
        when(productMapper.toResponseWithStore(product)).thenReturn(response);

        PagedResponse<ProductResponse> result =
                productService.listProductsGlobal("iphone", storeId, null, "asc", 1, 20);

        assertEquals("SKU-001", result.content.get(0).sku);
        assertEquals(21, result.totalElements);
    }

    @Test
    void should_return_empty_global_list_when_nothing_matches() {
        when(productRepository.findAllActive("unknown", null, null, null, 0, 20)).thenReturn(List.of());

        PagedResponse<ProductResponse> result =
                productService.listProductsGlobal("unknown", null, null, null, 0, 20);

        assertTrue(result.content.isEmpty());
        assertEquals(0, result.totalElements);
    }

    // list products (internal)
    @Test
    void should_list_products_internal_for_store_member() {
        ProductDetailResponse response = new ProductDetailResponse();
        response.costPrice = BigDecimal.valueOf(12000);

        mockStoreAccess(Set.of("OWNER", "ADMIN", "MANAGER", "STAFF"), true);
        when(productRepository.findByStore(storeId, null, null, null, 0, 10)).thenReturn(List.of(product));
        when(productRepository.countByStore(storeId, null, null)).thenReturn(1L);
        when(productMapper.toDetailResponse(product)).thenReturn(response);

        PagedResponse<ProductDetailResponse> result =
                productService.listProductsInternal(storeId, userId, null, null, null, 0, 10);

        assertEquals(BigDecimal.valueOf(12000), result.content.get(0).costPrice);
        assertEquals(1, result.totalElements);
    }

    @Test
    void should_not_list_products_internal_for_non_member() {
        mockStoreAccess(Set.of("OWNER", "ADMIN", "MANAGER", "STAFF"), false);

        assertThrows(ForbiddenException.class,
                () -> productService.listProductsInternal(storeId, userId, null, null, null, 0, 10));

        verify(productRepository, never()).findByStore(any(), any(), any(), any(), anyInt(), anyInt());
    }

    // count low stock
    @Test
    void should_count_low_stock_for_store_member() {
        mockStoreAccess(Set.of("OWNER", "ADMIN", "MANAGER", "STAFF"), true);
        when(productRepository.countLowStock(storeId)).thenReturn(12L);

        assertEquals(12, productService.countLowStock(storeId, userId));
    }

    @Test
    void should_not_count_low_stock_for_non_member() {
        mockStoreAccess(Set.of("OWNER", "ADMIN", "MANAGER", "STAFF"), false);

        assertThrows(ForbiddenException.class, () -> productService.countLowStock(storeId, userId));

        verify(productRepository, never()).countLowStock(any());
    }

    // get product detail
    @Test
    void should_get_product_detail_success() {
        ProductDetailResponse response = new ProductDetailResponse();
        response.sku = "SKU-001";

        mockStoreAccess(Set.of("OWNER", "ADMIN", "MANAGER"), true);
        when(productRepository.findByStoreAndSku(storeId, "SKU-001")).thenReturn(Optional.of(product));
        when(productMapper.toDetailResponse(product)).thenReturn(response);

        assertEquals("SKU-001", productService.getProductDetail(storeId, "SKU-001", userId).sku);
    }

    @Test
    void should_not_get_product_detail_when_user_has_no_write_role() {
        mockStoreAccess(Set.of("OWNER", "ADMIN", "MANAGER"), false);

        assertThrows(ForbiddenException.class,
                () -> productService.getProductDetail(storeId, "SKU-001", userId));

        verify(productRepository, never()).findByStoreAndSku(any(), any());
    }

    private void mockStoreAccess(Set<String> roles, boolean allowed) {
        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(store));
        when(userRoleRepository.userHasAnyRoleInStore(userId, roles, storeId)).thenReturn(allowed);
    }

    private void moveProductToAnotherStore() {
        product.store = new Store();
        product.store.id = UUID.randomUUID();
    }
}
