package org.hadiroyan.retailhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.hadiroyan.retailhub.dto.request.CreateCategoryRequest;
import org.hadiroyan.retailhub.dto.response.CategoryResponse;
import org.hadiroyan.retailhub.exception.NotFoundException;
import org.hadiroyan.retailhub.mapper.CategoryMapper;
import org.hadiroyan.retailhub.model.Category;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.model.StoreStatus;
import org.hadiroyan.retailhub.model.User;
import org.hadiroyan.retailhub.repository.CategoryRepository;
import org.hadiroyan.retailhub.repository.StoreRepository;
import org.hadiroyan.retailhub.repository.UserRoleRepository;
import org.hadiroyan.retailhub.utils.SlugUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.quarkus.security.ForbiddenException;
import java.util.List;
import org.hadiroyan.retailhub.dto.request.UpdateCategoryRequest;
import org.hadiroyan.retailhub.dto.response.PagedResponse;
import org.hadiroyan.retailhub.exception.BadRequestException;

@ExtendWith(MockitoExtension.class)
public class CategoryServiceTest {

    @InjectMocks
    CategoryService categoryService;

    @Mock
    CategoryRepository categoryRepository;

    @Mock
    StoreRepository storeRepository;

    @Mock
    UserRoleRepository userRoleRepository;

    @Mock
    CategoryMapper categoryMapper;

    @Mock
    SlugUtil slugUtil;

    UUID ownerId;
    UUID storeId;

    User mockUser;
    Store mockStore;

    @BeforeEach
    void setUp() {
        ownerId = UUID.randomUUID();
        storeId = UUID.randomUUID();

        mockUser = new User();
        mockUser.id = ownerId;
        mockUser.email = "owner@mail.com";

        mockStore = new Store();
        mockStore.id = storeId;
        mockStore.owner = mockUser;
        mockStore.name = "Test Store";
        mockStore.slug = "test-store";
        mockStore.status = StoreStatus.ACTIVE.name();
    }

    @Test
    void should_success_create_category() {

        CreateCategoryRequest request = new CreateCategoryRequest();
        request.name = "Electronics";

        CategoryResponse response = new CategoryResponse();
        response.name = "Electronics";

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(mockStore));

        when(userRoleRepository.userHasAnyRoleInStore(
                mockUser.id,
                Set.of("OWNER", "ADMIN", "MANAGER"),
                storeId))
                .thenReturn(true);

        when(categoryRepository.existsByStoreAndSlug(eq(storeId), anyString()))
                .thenReturn(false);

        when(categoryRepository.findChildrenByParentIds(anyList()))
                .thenReturn(Map.of());

        when(categoryRepository.countProductsByCategoryIds(anyList()))
                .thenReturn(Map.of());

        when(categoryMapper.toResponse(any(), anyMap(), anyMap()))
                .thenReturn(response);

        // simulate DB generated id
        doAnswer(invocation -> {
            Category c = invocation.getArgument(0);
            c.id = UUID.randomUUID();
            return null;
        }).when(categoryRepository).persist(any(Category.class));

        CategoryResponse result = categoryService.createCategory(storeId, mockUser.id, request);

        assertNotNull(result);
        assertEquals("Electronics", result.name);

        verify(categoryRepository).persist(any(Category.class));
    }

    @Test
    void should_throw_not_found_when_store_missing() {
        CreateCategoryRequest request = new CreateCategoryRequest();
        request.name = "Electronics";

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> categoryService.createCategory(storeId, mockUser.id, request));

        verify(categoryRepository, never()).persist(any(Category.class));
    }

    @Test
    void should_throw_forbidden_when_user_no_permission() {
        CreateCategoryRequest request = new CreateCategoryRequest();
        request.name = "Electronics";

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(mockStore));

        when(userRoleRepository.userHasAnyRoleInStore(
                mockUser.id,
                Set.of("OWNER", "ADMIN", "MANAGER"),
                storeId))
                .thenReturn(false);

        assertThrows(ForbiddenException.class,
                () -> categoryService.createCategory(storeId, mockUser.id, request));

        verify(categoryRepository, never()).persist(any(Category.class));
    }

    // listCategories()
    @Test
    void should_list_root_categories_with_product_counts() {
        Category root = category("Electronics", mockStore, null);
        Category child = category("Phones", mockStore, root);
        Map<UUID, List<Category>> children = Map.of(root.id, List.of(child));
        Map<UUID, Long> counts = Map.of(child.id, 5L);
        CategoryResponse response = new CategoryResponse();

        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(mockStore));
        when(categoryRepository.findRootsByStore(storeId, 2, 5)).thenReturn(List.of(root));
        when(categoryRepository.countRootsByStore(storeId)).thenReturn(11L);
        when(categoryRepository.findChildrenByParentIds(List.of(root.id))).thenReturn(children);
        when(categoryRepository.countProductsByCategoryIds(List.of(root.id, child.id))).thenReturn(counts);
        when(categoryMapper.toResponse(root, counts, children)).thenReturn(response);

        PagedResponse<CategoryResponse> result = categoryService.listCategories(storeId, 2, 5);

        assertEquals(11, result.totalElements);
        assertEquals(1, result.content.size());
        assertSame(response, result.content.get(0));
    }

    @Test
    void should_not_list_categories_when_store_not_found() {
        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> categoryService.listCategories(storeId, 0, 10));

        verifyNoInteractions(categoryRepository);
    }

    // getCategoryBySlug()
    @Test
    void should_get_category_by_slug() {
        Category category = category("Electronics", mockStore, null);
        CategoryResponse response = new CategoryResponse();

        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(mockStore));
        when(categoryRepository.findByStoreAndSlug(storeId, "electronics")).thenReturn(Optional.of(category));
        when(categoryMapper.toResponse(eq(category), anyMap(), anyMap())).thenReturn(response);

        assertSame(response, categoryService.getCategoryBySlug(storeId, "electronics"));
    }

    @Test
    void should_throw_not_found_when_slug_does_not_exist() {
        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(mockStore));
        when(categoryRepository.findByStoreAndSlug(storeId, "unknown")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> categoryService.getCategoryBySlug(storeId, "unknown"));
    }

    // updateCategory()
    @Test
    void should_update_category_and_regenerate_unique_slug() {
        Category category = category("Electronics", mockStore, null);
        Category parent = category("Gadgets", mockStore, null);
        UpdateCategoryRequest request = updateRequest("New Name", parent.id);

        mockWriteAccess(true);
        when(categoryRepository.findByIdOptional(category.id)).thenReturn(Optional.of(category));
        when(categoryRepository.findByIdOptional(parent.id)).thenReturn(Optional.of(parent));
        when(categoryRepository.existsByStoreAndSlugAndIdNot(storeId, "new-name", category.id)).thenReturn(true);
        when(categoryRepository.existsByStoreAndSlugAndIdNot(storeId, "new-name-2", category.id)).thenReturn(false);

        categoryService.updateCategory(storeId, category.id, ownerId, request);

        assertEquals("New Name", category.name);
        assertEquals("new-name-2", category.slug);
        assertSame(parent, category.parent);
    }

    @Test
    void should_not_update_category_when_user_has_no_write_role() {
        Category category = category("Electronics", mockStore, null);

        mockWriteAccess(false);

        assertThrows(ForbiddenException.class, () -> categoryService.updateCategory(
                storeId, category.id, ownerId, updateRequest("New Name", null)));

        assertEquals("Electronics", category.name);
        verifyNoInteractions(categoryRepository);
    }

    @Test
    void should_not_update_category_of_another_store() {
        Category category = category("Electronics", anotherStore(), null);

        mockWriteAccess(true);
        when(categoryRepository.findByIdOptional(category.id)).thenReturn(Optional.of(category));

        assertThrows(BadRequestException.class, () -> categoryService.updateCategory(
                storeId, category.id, ownerId, updateRequest("New Name", null)));

        assertEquals("Electronics", category.name);
    }

    @Test
    void should_not_use_category_as_its_own_parent() {
        Category category = category("Electronics", mockStore, null);

        mockWriteAccess(true);
        when(categoryRepository.findByIdOptional(category.id)).thenReturn(Optional.of(category));

        assertThrows(BadRequestException.class, () -> categoryService.updateCategory(
                storeId, category.id, ownerId, updateRequest("New Name", category.id)));

        assertEquals("Electronics", category.name);
        assertNull(category.parent);
    }

    @Test
    void should_not_move_category_with_children_under_another_category() {
        Category category = category("Electronics", mockStore, null);
        Category parent = category("Gadgets", mockStore, null);

        mockWriteAccess(true);
        when(categoryRepository.findByIdOptional(category.id)).thenReturn(Optional.of(category));
        when(categoryRepository.findByIdOptional(parent.id)).thenReturn(Optional.of(parent));
        when(categoryRepository.findChildrenByParent(category.id))
                .thenReturn(List.of(category("Phones", mockStore, category)));

        assertThrows(BadRequestException.class, () -> categoryService.updateCategory(
                storeId, category.id, ownerId, updateRequest("New Name", parent.id)));

        assertEquals("Electronics", category.name);
        assertNull(category.parent);
    }

    // deleteCategory()
    @Test
    void should_delete_category() {
        Category category = category("Electronics", mockStore, null);

        mockWriteAccess(true);
        when(categoryRepository.findByIdOptional(category.id)).thenReturn(Optional.of(category));

        categoryService.deleteCategory(storeId, category.id, ownerId);

        verify(categoryRepository).delete(category);
    }

    @Test
    void should_not_delete_category_when_user_has_no_write_role() {
        mockWriteAccess(false);

        assertThrows(ForbiddenException.class,
                () -> categoryService.deleteCategory(storeId, UUID.randomUUID(), ownerId));

        verifyNoInteractions(categoryRepository);
    }

    @Test
    void should_not_delete_category_of_another_store() {
        Category category = category("Electronics", anotherStore(), null);

        mockWriteAccess(true);
        when(categoryRepository.findByIdOptional(category.id)).thenReturn(Optional.of(category));

        assertThrows(BadRequestException.class,
                () -> categoryService.deleteCategory(storeId, category.id, ownerId));

        verify(categoryRepository, never()).delete(any(Category.class));
    }

    private void mockWriteAccess(boolean allowed) {
        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(mockStore));
        when(userRoleRepository.userHasAnyRoleInStore(ownerId, Set.of("OWNER", "ADMIN", "MANAGER"), storeId))
                .thenReturn(allowed);
    }

    private Store anotherStore() {
        Store store = new Store();
        store.id = UUID.randomUUID();
        return store;
    }

    private Category category(String name, Store store, Category parent) {
        Category category = new Category();
        category.id = UUID.randomUUID();
        category.name = name;
        category.slug = name.toLowerCase();
        category.store = store;
        category.parent = parent;
        return category;
    }

    private UpdateCategoryRequest updateRequest(String name, UUID parentId) {
        UpdateCategoryRequest request = new UpdateCategoryRequest();
        request.name = name;
        request.parentId = parentId;
        return request;
    }
}
