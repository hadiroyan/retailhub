-- Rollback of V9. Run by hand, Flyway does not scan this folder.
DROP INDEX ux_sales_orders_customer_id_idempotency_key;
ALTER TABLE sales_orders DROP COLUMN idempotency_key;
DELETE FROM flyway_schema_history WHERE version = '9';
