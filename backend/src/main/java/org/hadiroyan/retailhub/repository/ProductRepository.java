package org.hadiroyan.retailhub.repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.hadiroyan.retailhub.model.Product;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Page;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;

@ApplicationScoped
public class ProductRepository implements PanacheRepositoryBase<Product, UUID> {

    private static final String NOT_DRAFT = " AND status <> 'DRAFT'";

    public Optional<Product> findByStoreAndSku(UUID storeId, String sku) {
        return find("store.id = ?1 AND sku = ?2", storeId, sku).firstResultOptional();
    }

    public boolean existsByStoreAndSku(UUID storeId, String sku) {
        return count("store.id = ?1 AND sku = ?2", storeId, sku) > 0;
    }

    public boolean existsByStoreAndSkuAndIdNot(UUID storeId, String sku, UUID id) {
        return count("store.id = ?1 AND sku = ?2 AND id != ?3", storeId, sku, id) > 0;
    }

    /**
     * Locks the products of a sales order until the transaction ends. Call it before
     * reading the stock. Ordered by id, so two orders cannot wait for each other.
     */
    public List<Product> lockBySalesOrder(UUID orderId) {
        return find("id IN (SELECT i.product.id FROM SalesOrderItem i WHERE i.salesOrder.id = ?1) ORDER BY id",
                orderId)
                .withLock(LockModeType.PESSIMISTIC_WRITE)
                .list();
    }

    /** Same as {@link #lockBySalesOrder}, for a purchase order. */
    public List<Product> lockByPurchaseOrder(UUID orderId) {
        return find("id IN (SELECT i.product.id FROM PurchaseOrderItem i WHERE i.purchaseOrder.id = ?1) ORDER BY id",
                orderId)
                .withLock(LockModeType.PESSIMISTIC_WRITE)
                .list();
    }

    public List<Product> findByStore(UUID storeId, String name, UUID categoryId,
            String sortByPrice, int page, int size) {

        String jpql = buildFilterQuery(storeId, name, categoryId);
        Sort sort = buildSort(sortByPrice);

        return find(jpql, sort, buildParams(storeId, name, categoryId))
                .page(Page.of(page, size))
                .list();
    }

    public long countByStore(UUID storeId, String name, UUID categoryId) {
        String jpql = buildFilterQuery(storeId, name, categoryId);
        return count(jpql, buildParams(storeId, name, categoryId));
    }

    // Public: DRAFT products are only visible to store members
    public List<Product> findPublicByStore(UUID storeId, String name, UUID categoryId,
            String sortByPrice, int page, int size) {

        return find(buildFilterQuery(storeId, name, categoryId) + NOT_DRAFT,
                buildSort(sortByPrice), buildParams(storeId, name, categoryId))
                .page(Page.of(page, size))
                .list();
    }

    public long countPublicByStore(UUID storeId, String name, UUID categoryId) {
        return count(buildFilterQuery(storeId, name, categoryId) + NOT_DRAFT,
                buildParams(storeId, name, categoryId));
    }

    public Optional<Product> findPublicByStoreAndSku(UUID storeId, String sku) {
        return find("store.id = ?1 AND sku = ?2" + NOT_DRAFT, storeId, sku).firstResultOptional();
    }

    public long countAllByStore(UUID storeId) {
        return count("store.id", storeId);
    }

    public long countLowStock(UUID storeId) {
        return count("store.id = ?1 AND stockQuantity < minStockLevel", storeId);
    }

    private String buildFilterQuery(UUID storeId, String name, UUID categoryId) {
        StringBuilder query = new StringBuilder("store.id = :storeId");

        if (name != null && !name.isBlank()) {
            query.append(" AND LOWER(name) LIKE LOWER(CONCAT('%', :name, '%'))");
        }

        if (categoryId != null) {
            query.append(" AND category.id = :categoryId");
        }

        return query.toString();
    }

    private Map<String, Object> buildParams(UUID storeId, String name, UUID categoryId) {
        Map<String, Object> params = new HashMap<>();
        params.put("storeId", storeId);

        if (name != null && !name.isBlank()) {
            params.put("name", name);
        }

        if (categoryId != null) {
            params.put("categoryId", categoryId);
        }

        return params;
    }

    private Sort buildSort(String sortByPrice) {
        if ("asc".equalsIgnoreCase(sortByPrice)) {
            return Sort.by("price").ascending().and("id");
        } else if ("desc".equalsIgnoreCase(sortByPrice)) {
            return Sort.by("price").descending().and("id");
        }
        return Sort.by("name").ascending().and("id"); // default
    }

    // Global — All products from all ACTIVE stores
    // Filter: name, storeId, categoryId, sortByPrice
    public List<Product> findAllActive(String name, UUID storeId, UUID categoryId,
            String sortByPrice, int page, int size) {

        StringBuilder query = new StringBuilder("""
                SELECT p FROM Product p
                JOIN p.store s
                WHERE s.status = 'ACTIVE'
                AND p.status = 'ACTIVE'
                """);

        Map<String, Object> params = new HashMap<>();

        if (name != null && !name.isBlank()) {
            query.append("AND LOWER(p.name) LIKE LOWER(CONCAT('%', :name, '%')) ");
            params.put("name", name);
        }

        if (storeId != null) {
            query.append("AND s.id = :storeId ");
            params.put("storeId", storeId);
        }

        if (categoryId != null) {
            query.append("AND p.category.id = :categoryId ");
            params.put("categoryId", categoryId);
        }

        if ("asc".equalsIgnoreCase(sortByPrice)) {
            query.append("ORDER BY p.price ASC");
        } else if ("desc".equalsIgnoreCase(sortByPrice)) {
            query.append("ORDER BY p.price DESC");
        } else {
            query.append("ORDER BY p.createdAt DESC");
        }

        return find(query.toString(), params)
                .page(Page.of(page, size))
                .list();
    }

    public long countAllActive(String name, UUID storeId, UUID categoryId) {
        StringBuilder query = new StringBuilder("""
                SELECT COUNT(p) FROM Product p
                JOIN p.store s
                WHERE s.status = 'ACTIVE'
                AND p.status = 'ACTIVE'
                """);

        Map<String, Object> params = new HashMap<>();

        if (name != null && !name.isBlank()) {
            query.append("AND LOWER(p.name) LIKE LOWER(CONCAT('%', :name, '%')) ");
            params.put("name", name);
        }

        if (storeId != null) {
            query.append("AND s.id = :storeId ");
            params.put("storeId", storeId);
        }

        if (categoryId != null) {
            query.append("AND p.category.id = :categoryId ");
            params.put("categoryId", categoryId);
        }

        return count(query.toString(), params);
    }
}
