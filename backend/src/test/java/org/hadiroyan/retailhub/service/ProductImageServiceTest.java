package org.hadiroyan.retailhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.hadiroyan.retailhub.dto.response.ProductDetailResponse;
import org.hadiroyan.retailhub.exception.BadRequestException;
import org.hadiroyan.retailhub.exception.NotFoundException;
import org.hadiroyan.retailhub.mapper.ProductMapper;
import org.hadiroyan.retailhub.model.Product;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.repository.ProductRepository;
import org.hadiroyan.retailhub.repository.StoreRepository;
import org.hadiroyan.retailhub.repository.UserRoleRepository;
import org.jboss.resteasy.reactive.multipart.FileUpload;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.quarkus.security.ForbiddenException;

@ExtendWith(MockitoExtension.class)
class ProductImageServiceTest {

    static final Set<String> IMAGE_ROLES = Set.of("OWNER", "ADMIN", "MANAGER", "STAFF");

    @Mock
    ProductRepository productRepository;

    @Mock
    StoreRepository storeRepository;

    @Mock
    UserRoleRepository userRoleRepository;

    @Mock
    FileStorageService fileStorageService;

    @Mock
    ProductMapper productMapper;

    @InjectMocks
    ProductImageService productImageService;

    UUID storeId = UUID.randomUUID();
    UUID productId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();

    FileUpload file = mock(FileUpload.class);
    ProductDetailResponse mapped = new ProductDetailResponse();
    Product product;

    @BeforeEach
    void setUp() {
        Store store = new Store();
        store.id = storeId;
        product = new Product();
        product.id = productId;
        product.store = store;
        product.imageUrls.add("products/a");

        productImageService.maxImagesPerProduct = 5;

        lenient().when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(store));
        lenient().when(userRoleRepository.userHasAnyRoleInStore(userId, IMAGE_ROLES, storeId)).thenReturn(true);
        lenient().when(productRepository.findByIdOptional(productId)).thenReturn(Optional.of(product));
        lenient().when(productMapper.toDetailResponse(product)).thenReturn(mapped);
    }

    // uploadImage()
    @Test
    void should_upload_image_and_add_it_to_product() {
        when(fileStorageService.uploadProductImage(storeId, file)).thenReturn("products/b");

        ProductDetailResponse result = productImageService.uploadImage(storeId, productId, userId, file);

        assertSame(mapped, result);
        assertEquals(List.of("products/a", "products/b"), product.imageUrls);
    }

    @Test
    void should_reject_upload_when_product_already_has_max_images() {
        product.imageUrls.addAll(List.of("products/b", "products/c", "products/d", "products/e"));

        assertThrows(BadRequestException.class,
                () -> productImageService.uploadImage(storeId, productId, userId, file));

        assertEquals(5, product.imageUrls.size());
        verifyNoInteractions(fileStorageService);
    }

    @Test
    void should_reject_upload_when_user_has_no_role_in_store() {
        when(userRoleRepository.userHasAnyRoleInStore(userId, IMAGE_ROLES, storeId)).thenReturn(false);

        assertThrows(ForbiddenException.class,
                () -> productImageService.uploadImage(storeId, productId, userId, file));

        assertEquals(List.of("products/a"), product.imageUrls);
        verifyNoInteractions(fileStorageService);
    }

    @Test
    void should_reject_upload_when_product_belongs_to_another_store() {
        product.store = new Store();
        product.store.id = UUID.randomUUID();

        assertThrows(BadRequestException.class,
                () -> productImageService.uploadImage(storeId, productId, userId, file));

        assertEquals(List.of("products/a"), product.imageUrls);
        verifyNoInteractions(fileStorageService);
    }

    // deleteImage()
    @Test
    void should_delete_image_from_product_and_storage() {
        ProductDetailResponse result = productImageService.deleteImage(storeId, productId, userId, "products/a");

        assertSame(mapped, result);
        assertEquals(List.of(), product.imageUrls);
        verify(fileStorageService).deleteFile("products/a");
    }

    @Test
    void should_not_delete_image_that_is_not_part_of_the_product() {
        assertThrows(NotFoundException.class,
                () -> productImageService.deleteImage(storeId, productId, userId, "products/other"));

        assertEquals(List.of("products/a"), product.imageUrls);
        verifyNoInteractions(fileStorageService);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = { " ", "../products/a", "products/a?x=1" })
    void should_reject_delete_when_public_id_is_invalid(String publicId) {
        assertThrows(BadRequestException.class,
                () -> productImageService.deleteImage(storeId, productId, userId, publicId));

        assertEquals(List.of("products/a"), product.imageUrls);
        verifyNoInteractions(fileStorageService);
    }

    @Test
    void should_reject_delete_when_user_has_no_role_in_store() {
        when(userRoleRepository.userHasAnyRoleInStore(userId, IMAGE_ROLES, storeId)).thenReturn(false);

        assertThrows(ForbiddenException.class,
                () -> productImageService.deleteImage(storeId, productId, userId, "products/a"));

        assertEquals(List.of("products/a"), product.imageUrls);
        verifyNoInteractions(fileStorageService);
    }
}
