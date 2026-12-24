package org.hadiroyan.retailhub.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;

import org.hadiroyan.retailhub.dto.response.StoreResponse;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.model.User;
import org.junit.jupiter.api.Test;

class StoreMapperTest {

    StoreMapper mapper = new StoreMapper();

    @Test
    void should_map_store_with_owner() {
        User owner = new User("owner@mail.com", "hashed-password", "Owner One");
        owner.id = UUID.randomUUID();
        Store store = store();
        store.owner = owner;

        StoreResponse response = mapper.toResponse(store);

        assertEquals(store.id, response.id);
        assertEquals("Toko Maju", response.name);
        assertEquals("toko-maju", response.slug);
        assertEquals("ACTIVE", response.status);
        assertEquals(owner.id, response.owner.id);
        assertEquals("Owner One", response.owner.fullName);
    }

    @Test
    void should_return_null_owner_when_store_has_no_owner() {
        assertNull(mapper.toResponse(store()).owner);
    }

    private Store store() {
        Store store = new Store();
        store.id = UUID.randomUUID();
        store.name = "Toko Maju";
        store.slug = "toko-maju";
        store.status = "ACTIVE";
        return store;
    }
}
