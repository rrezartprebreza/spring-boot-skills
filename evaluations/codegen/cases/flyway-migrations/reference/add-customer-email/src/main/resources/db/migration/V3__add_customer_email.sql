-- Expand: add the column as nullable, backfill existing rows, then require it.
ALTER TABLE customer ADD COLUMN email VARCHAR(255);
UPDATE customer SET email = CONCAT('customer-', id, '@example.invalid') WHERE email IS NULL;
ALTER TABLE customer ALTER COLUMN email SET NOT NULL;
