package org.hadiroyan.retailhub.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.UUID;

import org.hadiroyan.retailhub.dto.response.PurchaseOrderResponse;
import org.hadiroyan.retailhub.model.Product;
import org.hadiroyan.retailhub.model.PurchaseOrder;
import org.hadiroyan.retailhub.model.PurchaseOrderItem;
import org.hadiroyan.retailhub.model.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PurchaseOrderMapperTest {

    PurchaseOrderMapper mapper = new PurchaseOrderMapper();

    PurchaseOrder order;

    @BeforeEach
    void setUp() {
        order = new PurchaseOrder();
        order.id = UUID.randomUUID();
        order.orderNumber = "PO-1";
        order.totalAmount = BigDecimal.valueOf(100000);
        order.supplier = new Supplier();
        order.supplier.id = UUID.randomUUID();
        order.supplier.name = "PT Sumber";
    }

    @Test
    void should_map_purchase_order_with_supplier_and_items() {
        PurchaseOrderItem item = new PurchaseOrderItem();
        item.product = new Product();
        item.product.id = UUID.randomUUID();
        item.product.sku = "SKU-001";
        item.quantity = 10;
        item.unitPrice = BigDecimal.valueOf(10000);
        item.subtotal = BigDecimal.valueOf(100000);
        order.items.add(item);

        PurchaseOrderResponse response = mapper.toResponse(order);

        assertEquals(order.id, response.id);
        assertEquals("PO-1", response.orderNumber);
        assertEquals("PENDING", response.status);
        assertEquals("PT Sumber", response.supplier.name);
        assertEquals(1, response.items.size());
        assertEquals("SKU-001", response.items.get(0).sku);
        assertEquals(10, response.items.get(0).quantity);
    }

    @Test
    void should_map_purchase_order_without_items_and_optional_fields() {
        PurchaseOrderResponse response = mapper.toResponse(order);

        assertTrue(response.items.isEmpty());
        assertNull(response.expectedDeliveryDate);
        assertNull(response.notes);
    }
}
