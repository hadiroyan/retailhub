-- ============================================================================
-- V9: Add idempotency_key to sales_orders, so a repeated request creates one order
-- ============================================================================

ALTER TABLE sales_orders ADD COLUMN idempotency_key UUID NULL;

CREATE UNIQUE INDEX ux_sales_orders_customer_id_idempotency_key
    ON sales_orders (customer_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
