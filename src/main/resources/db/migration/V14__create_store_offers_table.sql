-- Promotional offers managed by partner merchants for Click & Collect (SLE-61)
CREATE TABLE IF NOT EXISTS store_offers (
    id BIGSERIAL PRIMARY KEY,
    uid UUID NOT NULL UNIQUE,
    store_id BIGINT NOT NULL,
    store_uid UUID NOT NULL,
    title VARCHAR(150) NOT NULL,
    description TEXT,
    offer_type VARCHAR(32) NOT NULL,
    discount_value NUMERIC(10, 2),
    free_product_uid UUID,
    min_cart_amount NUMERIC(10, 2),
    min_items_count INTEGER,
    target_profile VARCHAR(24) NOT NULL DEFAULT 'ALL',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    starts_at TIMESTAMP WITH TIME ZONE,
    ends_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_store_offers_shop FOREIGN KEY (store_id) REFERENCES shops(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_store_offers_store_uid ON store_offers(store_uid);
CREATE INDEX IF NOT EXISTS idx_store_offers_active ON store_offers(store_uid, active);

