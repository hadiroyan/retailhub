package org.hadiroyan.retailhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.hadiroyan.retailhub.dto.request.CreateStoreRequest;
import org.hadiroyan.retailhub.dto.request.UpdateStoreStatusRequest;
import org.hadiroyan.retailhub.dto.response.StoreResponse;
import org.hadiroyan.retailhub.exception.ConflictException;
import org.hadiroyan.retailhub.exception.ForbiddenException;
import org.hadiroyan.retailhub.exception.NotFoundException;
import org.hadiroyan.retailhub.mapper.StoreMapper;
import org.hadiroyan.retailhub.model.Role;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.model.StoreStatus;
import org.hadiroyan.retailhub.model.User;
import org.hadiroyan.retailhub.model.UserRole;
import org.hadiroyan.retailhub.repository.OrderRepository;
import org.hadiroyan.retailhub.repository.PurchaseOrderRepository;
import org.hadiroyan.retailhub.repository.RoleRepository;
import org.hadiroyan.retailhub.repository.StoreRepository;
import org.hadiroyan.retailhub.repository.UserRepository;
import org.hadiroyan.retailhub.repository.UserRoleRepository;
import org.hadiroyan.retailhub.utils.SlugUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.List;
import org.hadiroyan.retailhub.dto.request.UpdateStoreRequest;
import org.hadiroyan.retailhub.dto.response.PagedResponse;

@ExtendWith(MockitoExtension.class)
public class StoreServiceTest {

    @Mock
    StoreRepository storeRepository;

    @Mock
    UserRepository userRepository;

    @Mock
    UserRoleRepository userRoleRepository;

    @Mock
    RoleRepository roleRepository;

    @Mock
    OrderRepository orderRepository;

    @Mock
    PurchaseOrderRepository purchaseOrderRepository;

    @Mock
    SlugUtil slugUtil;

    @Mock
    StoreMapper storeMapper = new StoreMapper();

    @InjectMocks
    StoreService storeService;

    private User mockUser;
    private Store mockStore;
    private StoreResponse mockStoreResponse;
    private UUID storeId;
    private UUID ownerId;

    @BeforeEach
    void setup() {
        ownerId = UUID.randomUUID();
        storeId = UUID.randomUUID();

        mockUser = new User();
        mockUser.id = ownerId;
        mockUser.email = "owner.mail@example.com";

        mockStore = new Store();
        mockStore.id = storeId;
        mockStore.owner = mockUser;
        mockStore.name = "Old Store";
        mockStore.slug = "old-store";
        mockStore.status = StoreStatus.ACTIVE.name();

        mockStoreResponse = new StoreResponse();
        mockStoreResponse.id = storeId;
        mockStoreResponse.name = "Old Store";
        mockStoreResponse.slug = "old-store";
        mockStoreResponse.status = StoreStatus.ACTIVE.name();
    }

    @Test
    void should_create_store_when_owner_exists() {

        CreateStoreRequest request = new CreateStoreRequest();
        request.name = "Old Store";

        Role ownerRole = new Role();
        ownerRole.name = "OWNER";

        when(userRepository.findByEmail("owner.mail@example.com"))
                .thenReturn(Optional.of(mockUser));
        when(slugUtil.generateUniqueSlug("Old Store"))
                .thenReturn("old-store");
        when(roleRepository.findByName("OWNER"))
                .thenReturn(Optional.of(ownerRole));
        when(storeMapper.toResponse(any(Store.class)))
                .thenReturn(mockStoreResponse);

        StoreResponse result = storeService.createStore("owner.mail@example.com", request);

        assertNotNull(result);
        assertEquals("Old Store", result.name);
        assertEquals("old-store", result.slug);

        verify(storeRepository).persist(any(Store.class));
        verify(userRoleRepository).persist(any(UserRole.class));
        verify(storeMapper).toResponse(any(Store.class));

    }

    @Test
    void should_throw_exception_when_user_not_found() {
        CreateStoreRequest request = new CreateStoreRequest();
        request.name = "Some Store";

        when(userRepository.findByEmail("notfound@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> storeService.createStore("notfound@example.com", request));

        verify(storeRepository, never()).persist(any(Store.class));
    }

    // Get store by slug
    @Test
    void should_return_store_when_active() {
        when(storeRepository.findBySlug("old-store"))
                .thenReturn(Optional.of(mockStore));
        when(storeMapper.toResponse(mockStore))
                .thenReturn(mockStoreResponse);

        StoreResponse result = storeService.getStoreBySlug("old-store",
                null,
                Set.of());

        assertNotNull(result);
    }

    @Test
    void should_throw_NotFoundException_when_store_not_found() {
        when(storeRepository.findBySlug("not-exists")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> storeService.getStoreBySlug("not-exists", null, Set.of("ANONYMOUS")));
    }

    // Delete Store
    @Test
    void should_delete_store_when_role_is_the_owner() {
        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(mockStore));

        storeService.deleteStore(storeId,
                ownerId,
                Set.of("OWNER"));

        verify(storeRepository).delete(mockStore);
    }

    @Test
    void should_throw_ForbiddenException_when_caller_is_not_the_owner() {
        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(mockStore));

        UUID anotherUser = UUID.randomUUID();

        assertThrows(ForbiddenException.class, () -> storeService.deleteStore(storeId,
                anotherUser,
                Set.of("OWNER")));

        verify(storeRepository, never()).delete(any(Store.class));
    }

    @Test
    void should_not_let_OWNER_delete_suspended_store() {
        mockStore.status = StoreStatus.SUSPEND.name();
        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(mockStore));

        assertThrows(ForbiddenException.class,
                () -> storeService.deleteStore(storeId, ownerId, Set.of("OWNER")));

        verify(storeRepository, never()).delete(any(Store.class));
    }

    @Test
    void should_let_SUPER_ADMIN_delete_suspended_store() {
        mockStore.status = StoreStatus.SUSPEND.name();
        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(mockStore));

        storeService.deleteStore(storeId, UUID.randomUUID(), Set.of("SUPER_ADMIN"));

        verify(storeRepository).delete(mockStore);
    }

    @Test
    void should_not_delete_store_with_only_purchase_orders() {
        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(mockStore));
        when(purchaseOrderRepository.countByStore(storeId, null)).thenReturn(1L);

        assertThrows(ConflictException.class,
                () -> storeService.deleteStore(storeId, ownerId, Set.of("OWNER")));

        verify(storeRepository, never()).delete(any(Store.class));
    }

    // Update Status
    @Test
    void should_allow_SUPER_ADMIN_to_SUSPEND_store() {
        UpdateStoreStatusRequest request = new UpdateStoreStatusRequest();
        request.status = "SUSPEND";

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(mockStore));
        when(storeMapper.toResponse(mockStore))
                .thenReturn(mockStoreResponse);

        StoreResponse result = storeService.updateStatus(storeId,
                ownerId,
                Set.of("SUPER_ADMIN"),
                request);

        assertNotNull(result);
        assertEquals(StoreStatus.SUSPEND.name(), mockStore.status);
    }

    @Test
    void should_throw_ForbiddenException_when_OWNER_tries_to_SUSPEND_store() {
        UpdateStoreStatusRequest request = new UpdateStoreStatusRequest();
        request.status = "SUSPEND";

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(mockStore));

        assertThrows(ForbiddenException.class, () -> storeService.updateStatus(storeId,
                ownerId,
                Set.of("OWNER"),
                request), "Only SUPER_ADMIN can suspend a store");

        assertEquals(StoreStatus.ACTIVE.name(), mockStore.status);
    }

    @ParameterizedTest
    @ValueSource(strings = { "ACTIVE", "CLOSED" })
    void should_not_let_OWNER_change_status_of_suspended_store(String status) {
        mockStore.status = StoreStatus.SUSPEND.name();
        UpdateStoreStatusRequest request = new UpdateStoreStatusRequest();
        request.status = status;

        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(mockStore));

        assertThrows(ForbiddenException.class,
                () -> storeService.updateStatus(storeId, ownerId, Set.of("OWNER"), request));

        assertEquals(StoreStatus.SUSPEND.name(), mockStore.status);
    }

    @ParameterizedTest
    @CsvSource({ "SUPER_ADMIN, SUSPEND, ACTIVE", "OWNER, ACTIVE, CLOSED", "OWNER, CLOSED, ACTIVE" })
    void should_change_status_when_role_is_allowed(String role, String from, String to) {
        mockStore.status = from;
        UpdateStoreStatusRequest request = new UpdateStoreStatusRequest();
        request.status = to;

        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(mockStore));

        storeService.updateStatus(storeId, ownerId, Set.of(role), request);

        assertEquals(to, mockStore.status);
    }

    // List stores
    @Test
    void should_list_all_stores_for_SUPER_ADMIN() {
        when(storeRepository.findAllPaged(0, 10)).thenReturn(List.of(mockStore));
        when(storeRepository.countAll()).thenReturn(1L);
        when(storeMapper.toResponse(mockStore)).thenReturn(mockStoreResponse);

        PagedResponse<StoreResponse> result = storeService.listsStores(ownerId, Set.of("SUPER_ADMIN"), 0, 10);

        assertSame(mockStoreResponse, result.content.get(0));
        assertEquals(1, result.totalElements);
    }

    @Test
    void should_list_only_own_stores_for_OWNER() {
        when(storeRepository.findByOwner(ownerId, 0, 10)).thenReturn(List.of(mockStore));
        when(storeRepository.countByOwner(ownerId)).thenReturn(1L);
        when(storeMapper.toResponse(mockStore)).thenReturn(mockStoreResponse);

        PagedResponse<StoreResponse> result = storeService.listsStores(ownerId, Set.of("OWNER"), 0, 10);

        assertEquals(1, result.content.size());
        verify(storeRepository, never()).findAllPaged(anyInt(), anyInt());
    }

    @Test
    void should_not_list_inactive_stores_for_anonymous_user() {
        when(storeRepository.findAllActive(0, 10)).thenReturn(List.of());

        PagedResponse<StoreResponse> result = storeService.listsStores(null, Set.of(), 0, 10);

        assertTrue(result.content.isEmpty());
        verify(storeRepository, never()).findAllPaged(anyInt(), anyInt());
        verify(storeRepository, never()).findByOwner(any(), anyInt(), anyInt());
    }

    // Get store by slug, access
    @Test
    void should_hide_suspended_store_from_other_users() {
        mockStore.status = StoreStatus.SUSPEND.name();
        when(storeRepository.findBySlug("old-store")).thenReturn(Optional.of(mockStore));

        assertThrows(NotFoundException.class,
                () -> storeService.getStoreBySlug("old-store", UUID.randomUUID(), Set.of("CUSTOMER")));

        verify(storeMapper, never()).toResponse(any(Store.class));
    }

    // Update store
    @Test
    void should_update_store_when_caller_is_the_owner() {
        UpdateStoreRequest request = new UpdateStoreRequest();
        request.name = "New Store";
        request.phone = "0812";

        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(mockStore));
        when(storeMapper.toResponse(mockStore)).thenReturn(mockStoreResponse);

        storeService.updateStore(storeId, ownerId, Set.of("OWNER"), request);

        assertEquals("New Store", mockStore.name);
        assertEquals("old-store", mockStore.slug, "links to the store must keep working");
        assertEquals("0812", mockStore.phone);
    }

    @Test
    void should_not_update_store_when_caller_is_not_the_owner() {
        UpdateStoreRequest request = new UpdateStoreRequest();
        request.name = "New Store";

        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(mockStore));

        assertThrows(ForbiddenException.class,
                () -> storeService.updateStore(storeId, UUID.randomUUID(), Set.of("OWNER"), request));

        assertEquals("Old Store", mockStore.name);
        assertEquals("old-store", mockStore.slug);
    }

    @Test
    void should_not_update_status_when_caller_is_not_the_owner() {
        UpdateStoreStatusRequest request = new UpdateStoreStatusRequest();
        request.status = "CLOSED";

        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(mockStore));

        assertThrows(ForbiddenException.class,
                () -> storeService.updateStatus(storeId, UUID.randomUUID(), Set.of("OWNER"), request));

        assertEquals(StoreStatus.ACTIVE.name(), mockStore.status);
    }
}
