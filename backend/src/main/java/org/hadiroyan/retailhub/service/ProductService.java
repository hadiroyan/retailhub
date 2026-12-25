package org.hadiroyan.retailhub.service;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.hadiroyan.retailhub.dto.request.CreateProductRequest;
import org.hadiroyan.retailhub.dto.request.UpdateProductRequest;
import org.hadiroyan.retailhub.dto.response.PagedResponse;
import org.hadiroyan.retailhub.dto.response.ProductDetailResponse;
import org.hadiroyan.retailhub.dto.response.ProductResponse;
import org.hadiroyan.retailhub.exception.BadRequestException;
import org.hadiroyan.retailhub.exception.ConflictException;
import org.hadiroyan.retailhub.exception.ForbiddenException;
import org.hadiroyan.retailhub.exception.NotFoundException;
import org.hadiroyan.retailhub.mapper.ProductMapper;
import org.hadiroyan.retailhub.model.Category;
import org.hadiroyan.retailhub.model.Product;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.model.StoreStatus;
import org.hadiroyan.retailhub.repository.CategoryRepository;
import org.hadiroyan.retailhub.repository.ProductRepository;
import org.hadiroyan.retailhub.repository.StoreRepository;
import org.hadiroyan.retailhub.repository.UserRoleRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.jboss.logging.Logger;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class ProductService {

    private static final Logger LOG = Logger.getLogger(ProductService.class);

    @Inject
    StoreRepository storeRepository;

    @Inject
    ProductRepository productRepository;

    @Inject
    CategoryRepository categoryRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    ProductMapper productMapper;

    // Create
    @Transactional
    public ProductDetailResponse createProduct(UUID storeId, UUID userId, CreateProductRequest request) {

        LOG.debugf("action=CREATE_PRODUCT_START userId=%s storeId=%s sku=%s name=%s",
                userId, storeId, request.sku, request.name);

        Store store = findStoreOrThrow(storeId);
        checkWritePermission(userId, storeId);

        if (productRepository.existsByStoreAndSku(storeId, request.sku)) {
            LOG.warnf("action=CREATE_PRODUCT_DUPLICATE_SKU userId=%s storeId=%s storeName=%s sku=%s",
                    userId, storeId, store.name, request.sku);
            throw new BadRequestException("SKU already exists");
        }

        Category category = null;
        if (request.categoryId != null) {
            category = findCategoryOrThrow(request.categoryId);
            validateSameStore(category, storeId);
        }

        Product product = new Product();
        product.store = store;
        product.category = category;
        product.sku = request.sku;
        product.name = request.name;
        product.description = request.description;
        product.price = request.price;
        product.costPrice = request.costPrice;
        product.stockQuantity = request.stockQuantity != null ? request.stockQuantity : 0;
        product.minStockLevel = request.minStockLevel != null ? request.minStockLevel : 10;
        product.status = request.status != null ? request.status : "ACTIVE";

        productRepository.persist(product);

        LOG.infof("action=CREATE_PRODUCT_SUCCESS userId=%s storeId=%s productId=%s sku=%s categoryId=%s",
                userId, storeId, product.id, product.sku,
                category != null ? category.id : "none");

        return productMapper.toDetailResponse(product);
    }

    // Read (Public)
    public PagedResponse<ProductResponse> listProducts(UUID storeId, String name,
            UUID categoryId, String sortByPrice, int page, int size) {

        LOG.debugf("action=LIST_PRODUCTS_START storeId=%s name=%s categoryId=%s page=%d size=%d",
                storeId, name, categoryId, page, size);

        findActiveStoreOrThrow(storeId);

        List<Product> products = productRepository.findPublicByStore(
                storeId, name, categoryId, sortByPrice, page, size);
        long total = productRepository.countPublicByStore(storeId, name, categoryId);

        List<ProductResponse> content = products.stream()
                .map(productMapper::toResponse)
                .toList();

        LOG.infof("action=LIST_PRODUCTS_SUCCESS storeId=%s total=%d page=%d size=%d",
                storeId, total, page, size);

        return new PagedResponse<>(content, page, size, total);
    }

    // Global
    public PagedResponse<ProductResponse> listProductsGlobal(
            String name, UUID storeId, UUID categoryId,
            String sortByPrice, int page, int size) {

        LOG.debugf("action=LIST_PRODUCTS_GLOBAL_START name=%s storeId=%s categoryId=%s page=%d size=%d",
                name, storeId, categoryId, page, size);

        List<Product> products = productRepository.findAllActive(
                name, storeId, categoryId, sortByPrice, page, size);
        long total = productRepository.countAllActive(name, storeId, categoryId);

        List<ProductResponse> content = products.stream()
                .map(productMapper::toResponseWithStore)
                .toList();

        LOG.infof("action=LIST_PRODUCTS_GLOBAL_SUCCESS total=%d page=%d size=%d",
                total, page, size);

        return new PagedResponse<>(content, page, size, total);
    }

    // Read (Internal)
    public PagedResponse<ProductDetailResponse> listProductsInternal(
            UUID storeId, UUID userId, String name, UUID categoryId,
            String sortByPrice, int page, int size) {

        LOG.debugf("action=LIST_PRODUCTS_INTERNAL_START storeId=%s name=%s categoryId=%s page=%d size=%d",
                storeId, name, categoryId, page, size);

        findStoreOrThrow(storeId);
        checkReadPermission(userId, storeId);

        List<Product> products = productRepository.findByStore(
                storeId, name, categoryId, sortByPrice, page, size);
        long total = productRepository.countByStore(storeId, name, categoryId);

        List<ProductDetailResponse> content = products.stream()
                .map(productMapper::toDetailResponse)
                .toList();

        LOG.infof("action=LIST_PRODUCTS_INTERNAL_SUCCESS storeId=%s total=%d page=%d size=%d",
                storeId, total, page, size);
        return new PagedResponse<>(content, page, size, total);
    }

    public long countLowStock(UUID storeId, UUID userId) {
        findStoreOrThrow(storeId);
        checkReadPermission(userId, storeId);

        return productRepository.countLowStock(storeId);
    }

    public ProductResponse getProductBySku(UUID storeId, String sku) {

        LOG.debugf("action=GET_PRODUCT_BY_SKU_START storeId=%s sku=%s", storeId, sku);

        findActiveStoreOrThrow(storeId);

        Product product = productRepository.findPublicByStoreAndSku(storeId, sku)
                .orElseThrow(() -> new NotFoundException("Product not found"));

        LOG.infof("action=GET_PRODUCT_BY_SKU_SUCCESS storeId=%s sku=%s productId=%s",
                storeId, sku, product.id);

        return productMapper.toResponse(product);
    }

    // Read (Internal for OWNER, ADMIN, MANAGER)
    public ProductDetailResponse getProductDetail(UUID storeId, String sku, UUID userId) {

        LOG.debugf("action=GET_PRODUCT_DETAIL_START userId=%s storeId=%s sku=%s",
                userId, storeId, sku);

        findStoreOrThrow(storeId);
        checkWritePermission(userId, storeId);

        Product product = productRepository.findByStoreAndSku(storeId, sku)
                .orElseThrow(() -> new NotFoundException("Product not found"));

        LOG.infof("action=GET_PRODUCT_DETAIL_SUCCESS userId=%s storeId=%s sku=%s productId=%s",
                userId, storeId, sku, product.id);

        return productMapper.toDetailResponse(product);
    }

    // Update
    @Transactional
    public ProductDetailResponse updateProduct(UUID storeId, UUID productId,
            UUID userId, UpdateProductRequest request) {

        LOG.debugf("action=UPDATE_PRODUCT_START userId=%s storeId=%s productId=%s",
                userId, storeId, productId);

        findStoreOrThrow(storeId);
        checkWritePermission(userId, storeId);

        Product product = findProductOrThrow(productId);
        validateSameStoreProduct(product, storeId);

        Category category = null;
        if (request.categoryId != null) {
            category = findCategoryOrThrow(request.categoryId);
            validateSameStore(category, storeId);
        }

        product.name = request.name;
        product.description = request.description;
        product.price = request.price;
        product.costPrice = request.costPrice;
        // not sent = keep: these columns are NOT NULL, and stock may have changed since the form was opened
        if (request.stockQuantity != null) {
            product.stockQuantity = request.stockQuantity;
        }
        if (request.minStockLevel != null) {
            product.minStockLevel = request.minStockLevel;
        }
        if (request.status != null) {
            product.status = request.status;
        }
        product.category = category;

        LOG.infof("action=UPDATE_PRODUCT_SUCCESS userId=%s storeId=%s productId=%s sku=%s categoryId=%s",
                userId, storeId, product.id, product.sku,
                category != null ? category.id : "none");

        return productMapper.toDetailResponse(product);
    }

    // Delete
    @Transactional
    public void deleteProduct(UUID storeId, UUID productId, UUID userId) {

        LOG.debugf("action=DELETE_PRODUCT_START userId=%s storeId=%s productId=%s",
                userId, storeId, productId);

        findStoreOrThrow(storeId);
        checkWritePermission(userId, storeId);

        Product product = findProductOrThrow(productId);
        validateSameStoreProduct(product, storeId);

        productRepository.delete(product);
        try {
            productRepository.flush();
        } catch (ConstraintViolationException e) {
            LOG.warnf("action=DELETE_PRODUCT_IN_USE userId=%s storeId=%s productId=%s",
                    userId, storeId, productId);
            throw new ConflictException(
                    "Product is used in an order and cannot be deleted. Set it to DRAFT to hide it.");
        }

        LOG.infof("action=DELETE_PRODUCT_SUCCESS userId=%s storeId=%s productId=%s sku=%s",
                userId, storeId, productId, product.sku);
    }

    // helper ------------------------------------------------------------------
    /** For public endpoints: a suspended or closed store looks like it does not exist. */
    private Store findActiveStoreOrThrow(UUID storeId) {
        Store store = findStoreOrThrow(storeId);
        if (!StoreStatus.ACTIVE.name().equals(store.status)) {
            LOG.warnf("action=STORE_NOT_ACTIVE storeId=%s status=%s", storeId, store.status);
            throw new NotFoundException("Store not found");
        }
        return store;
    }

    private Store findStoreOrThrow(UUID storeId) {
        return storeRepository.findByIdOptional(storeId)
                .orElseThrow(() -> {
                    LOG.warnf("action=STORE_NOT_FOUND storeId=%s", storeId);
                    return new NotFoundException("Store not found");
                });
    }

    private Category findCategoryOrThrow(UUID categoryId) {
        return categoryRepository.findByIdOptional(categoryId)
                .orElseThrow(() -> {
                    LOG.warnf("action=CATEGORY_NOT_FOUND categoryId=%s", categoryId);
                    return new NotFoundException("Category not found");
                });
    }

    private Product findProductOrThrow(UUID productId) {
        return productRepository.findByIdOptional(productId)
                .orElseThrow(() -> {
                    LOG.warnf("action=PRODUCT_NOT_FOUND productId=%s", productId);
                    return new NotFoundException("Product not found");
                });
    }

    private void checkWritePermission(UUID userId, UUID storeId) {
        boolean canWrite = userRoleRepository.userHasAnyRoleInStore(
                userId, Set.of("OWNER", "ADMIN", "MANAGER"), storeId);

        if (!canWrite) {
            LOG.warnf("action=WRITE_PERMISSION_DENIED userId=%s storeId=%s", userId, storeId);
            throw new ForbiddenException("You don't have permission to manage this store's products");
        }
    }

    private void checkReadPermission(UUID userId, UUID storeId) {
        boolean canRead = userRoleRepository.userHasAnyRoleInStore(
                userId, Set.of("OWNER", "ADMIN", "MANAGER", "STAFF"), storeId);

        if (!canRead) {
            LOG.warnf("action=READ_PERMISSION_DENIED userId=%s storeId=%s", userId, storeId);
            throw new ForbiddenException("You don't have permission to view this store's products");
        }
    }

    private void validateSameStore(Category category, UUID storeId) {
        if (!category.store.id.equals(storeId)) {
            LOG.warnf("action=CATEGORY_STORE_MISMATCH categoryId=%s categoryStoreId=%s requestedStoreId=%s",
                    category.id, category.store.id, storeId);
            throw new BadRequestException("Category does not belong to this store");
        }
    }

    private void validateSameStoreProduct(Product product, UUID storeId) {
        if (!product.store.id.equals(storeId)) {
            LOG.warnf("action=PRODUCT_STORE_MISMATCH productId=%s productStoreId=%s requestedStoreId=%s",
                    product.id, product.store.id, storeId);
            throw new BadRequestException("Product does not belong to this store");
        }
    }
}
