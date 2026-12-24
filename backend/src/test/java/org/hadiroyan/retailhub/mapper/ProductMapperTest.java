package org.hadiroyan.retailhub.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.hadiroyan.retailhub.dto.response.ProductDetailResponse;
import org.hadiroyan.retailhub.dto.response.ProductResponse;
import org.hadiroyan.retailhub.model.Category;
import org.hadiroyan.retailhub.model.Product;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.service.FileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductMapperTest {

    @Mock
    FileStorageService fileStorageService;

    @InjectMocks
    ProductMapper mapper;

    Product product;

    @BeforeEach
    void setUp() {
        product = new Product();
        product.id = UUID.randomUUID();
        product.sku = "SKU-001";
        product.name = "iPhone 15";
        product.price = BigDecimal.valueOf(15000);
        product.costPrice = BigDecimal.valueOf(12000);
        product.stockQuantity = 7;
        product.minStockLevel = 3;
    }

    // toResponse()
    @Test
    void should_map_product_with_category_and_image_urls() {
        addCategoryAndImage();

        ProductResponse response = mapper.toResponse(product);

        assertEquals(product.id, response.id);
        assertEquals("SKU-001", response.sku);
        assertEquals(7, response.stockQuantity);
        assertEquals(List.of("https://cdn/products/a"), response.imageUrls);
        assertEquals("Phones", response.category.name);
    }

    @Test
    void should_map_product_without_category_and_images() {
        ProductResponse response = mapper.toResponse(product);

        assertNull(response.category);
        assertTrue(response.imageUrls.isEmpty());
    }

    // toDetailResponse()
    @Test
    void should_include_internal_fields_and_public_id_in_detail() {
        addCategoryAndImage();

        ProductDetailResponse response = mapper.toDetailResponse(product);

        assertEquals(BigDecimal.valueOf(12000), response.costPrice);
        assertEquals(3, response.minStockLevel);
        assertEquals("products/a", response.imageUrls.get(0).publicId);
        assertEquals("https://cdn/products/a", response.imageUrls.get(0).url);
        assertEquals("Phones", response.category.name);
    }

    @Test
    void should_map_detail_without_category_and_images() {
        ProductDetailResponse response = mapper.toDetailResponse(product);

        assertNull(response.category);
        assertTrue(response.imageUrls.isEmpty());
    }

    // toResponseWithStore()
    @Test
    void should_include_store_info() {
        product.store = new Store();
        product.store.id = UUID.randomUUID();
        product.store.name = "Toko Maju";
        product.store.slug = "toko-maju";

        ProductResponse response = mapper.toResponseWithStore(product);

        assertEquals(product.store.id, response.store.id);
        assertEquals("toko-maju", response.store.slug);
    }

    @Test
    void should_return_null_store_info_when_product_has_no_store() {
        assertNull(mapper.toResponseWithStore(product).store);
    }

    private void addCategoryAndImage() {
        product.category = new Category();
        product.category.id = UUID.randomUUID();
        product.category.name = "Phones";
        product.imageUrls.add("products/a");
        when(fileStorageService.buildImageUrl("products/a")).thenReturn("https://cdn/products/a");
    }
}
