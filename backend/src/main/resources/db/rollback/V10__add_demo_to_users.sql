-- Rollback of V10. Run by hand, Flyway does not scan this folder.
ALTER TABLE users DROP COLUMN demo;
DELETE FROM flyway_schema_history WHERE version = '10';
