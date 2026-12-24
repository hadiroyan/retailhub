package org.hadiroyan.retailhub.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;

import org.hadiroyan.retailhub.dto.response.SupplierResponse;
import org.hadiroyan.retailhub.model.Supplier;
import org.junit.jupiter.api.Test;

class SupplierMapperTest {

    SupplierMapper mapper = new SupplierMapper();

    @Test
    void should_map_all_supplier_fields() {
        Supplier supplier = new Supplier();
        supplier.id = UUID.randomUUID();
        supplier.name = "PT Sumber";
        supplier.contactPerson = "Budi";
        supplier.email = "budi@sumber.com";
        supplier.phone = "0812";
        supplier.address = "Jakarta";
        supplier.notes = "Tempo 30 hari";

        SupplierResponse response = mapper.toResponse(supplier);

        assertEquals(supplier.id, response.id);
        assertEquals("PT Sumber", response.name);
        assertEquals("Budi", response.contactPerson);
        assertEquals("budi@sumber.com", response.email);
        assertEquals("0812", response.phone);
        assertEquals("Jakarta", response.address);
        assertEquals("Tempo 30 hari", response.notes);
    }

    @Test
    void should_keep_optional_fields_null() {
        Supplier supplier = new Supplier();
        supplier.name = "PT Sumber";

        SupplierResponse response = mapper.toResponse(supplier);

        assertNull(response.contactPerson);
        assertNull(response.email);
        assertNull(response.phone);
    }
}
