package org.hadiroyan.retailhub.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.hadiroyan.retailhub.model.OrderStatus;
import org.hadiroyan.retailhub.model.SalesOrder;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Page;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;

@ApplicationScoped
public class OrderRepository implements PanacheRepositoryBase<SalesOrder, UUID> {

    private static final List<String> IN_PROGRESS = List.of(
            OrderStatus.PENDING.name(), OrderStatus.PROCESSING.name(), OrderStatus.SHIPPED.name());

    /** Locks the order until the transaction ends, so its status cannot change after it is checked. */
    public Optional<SalesOrder> findByIdForUpdate(UUID id) {
        return findByIdOptional(id, LockModeType.PESSIMISTIC_WRITE);
    }

    public Optional<SalesOrder> findByCustomerAndIdempotencyKey(UUID customerId, UUID idempotencyKey) {
        return find("customer.id = ?1 AND idempotencyKey = ?2", customerId, idempotencyKey).firstResultOptional();
    }

    // Customer — list of orders for a customer
    public List<SalesOrder> findByCustomer(UUID customerId, int page, int size) {
        return find("customer.id = ?1",
                Sort.by("createdAt").descending(), customerId)
                .page(Page.of(page, size))
                .list();
    }

    public long countByCustomer(UUID customerId) {
        return count("customer.id", customerId);
    }

    /** Unfinished orders of this user, as the customer or as the owner of the store. */
    public boolean hasOrdersInProgress(UUID userId) {
        return count("customer.id = ?1 AND status IN ?2", userId, IN_PROGRESS) > 0
                || count("store.owner.id = ?1 AND status IN ?2", userId, IN_PROGRESS) > 0;
    }

    /** The order itself stays, because it is also part of the sales history of the store. */
    public void removePersonalData(UUID customerId) {
        update("recipientName = null, phone = null, shippingAddress = null, notes = null WHERE customer.id = ?1",
                customerId);
    }

    // Store — list of orders received by the store
    public List<SalesOrder> findByStore(UUID storeId, String status, int page, int size) {
        if (status != null && !status.isBlank()) {
            return find("store.id = ?1 AND status = ?2",
                    Sort.by("createdAt").descending(), storeId, status)
                    .page(Page.of(page, size))
                    .list();
        }
        return find("store.id = ?1",
                Sort.by("createdAt").descending(), storeId)
                .page(Page.of(page, size))
                .list();
    }

    public long countByStore(UUID storeId, String status) {
        if (status != null && !status.isBlank()) {
            return count("store.id = ?1 AND status = ?2", storeId, status);
        }
        return count("store.id", storeId);
    }
}