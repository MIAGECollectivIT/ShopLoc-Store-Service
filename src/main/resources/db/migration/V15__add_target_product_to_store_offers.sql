-- Optional product scope for percentage/fixed store offers (SLE-61)
ALTER TABLE store_offers ADD COLUMN IF NOT EXISTS target_product_uid UUID;

