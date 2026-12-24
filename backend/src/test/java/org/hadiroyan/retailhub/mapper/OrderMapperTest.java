package org.hadiroyan.retailhub.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.hadiroyan.retailhub.dto.response.OrderResponse;
import org.hadiroyan.retailhub.model.Product;
import org.hadiroyan.retailhub.model.SalesOrder;
import org.hadiroyan.retailhub.model.SalesOrderItem;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.service.FileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderMapperTest {

    @Mock
    FileStorageService fileStorageService;

    @InjectMocks
    OrderMapper mapper;

    SalesOrder order;

    @BeforeEach
    void setUp() {
        order = new SalesOrder();
        order.id = UUID.randomUUID();
        order.orderNumber = "TRX-1";
        order.totalAmount = BigDecimal.valueOf(30000);
        order.store = new Store();
        order.store.id = UUID.randomUUID();
        order.store.name = "Toko Maju";
        order.store.slug = "toko-maju";
    }

    @Test
    void should_map_order_with_store_and_items() {
        SalesOrderItem item = new SalesOrderItem();
        item.product = new Product();
        item.product.id = UUID.randomUUID();
        item.product.sku = "SKU-001";
        item.product.name = "iPhone 15";
        item.quantity = 2;
        item.unitPrice = BigDecimal.valueOf(15000);
        item.subtotal = BigDecimal.valueOf(30000);
        order.items.add(item);

        OrderResponse response = mapper.toResponse(order);

        assertEquals(order.id, response.id);
        assertEquals("TRX-1", response.orderNumber);
        assertEquals("PENDING", response.status);
        assertEquals("toko-maju", response.store.slug);
        assertEquals(1, response.items.size());
        assertEquals(item.product.id, response.items.get(0).productId);
        assertEquals(2, response.items.get(0).quantity);
        assertEquals(BigDecimal.valueOf(30000), response.items.get(0).subtotal);
        assertNull(response.items.get(0).imageUrl);
    }

    @Test
    void should_use_the_first_product_image_with_its_full_url() {
        SalesOrderItem item = new SalesOrderItem();
        item.product = new Product();
        item.product.imageUrls = List.of("products/a", "products/b");
        order.items.add(item);
        when(fileStorageService.buildImageUrl("products/a")).thenReturn("https://cdn.test/products/a");

        assertEquals("https://cdn.test/products/a", mapper.toResponse(order).items.get(0).imageUrl);
    }

    @Test
    void should_map_order_without_items_and_optional_fields() {
        OrderResponse response = mapper.toResponse(order);

        assertTrue(response.items.isEmpty());
        assertNull(response.trackingNumber);
        assertNull(response.notes);
    }
}
