-- Expand step of renaming customer.name to full_name. The old version still uses name,
-- so name stays; a later release makes full_name required and removes name.
ALTER TABLE customer ADD COLUMN full_name VARCHAR(255);
UPDATE customer SET full_name = name WHERE full_name IS NULL;
