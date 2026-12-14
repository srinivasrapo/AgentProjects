CREATE TABLE products (
    id VARCHAR(255) PRIMARY KEY,
    name VARCHAR(160) NOT NULL,
    category VARCHAR(80) NOT NULL,
    description VARCHAR(2000),
    price NUMERIC(12, 2) NOT NULL,
    active BOOLEAN NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE inventory (
    id VARCHAR(255) PRIMARY KEY,
    product_id VARCHAR(36) NOT NULL,
    warehouse_id VARCHAR(80) NOT NULL,
    available_qty INTEGER NOT NULL,
    reserved_qty INTEGER NOT NULL,
    sold_qty INTEGER NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT uk_inventory_product_warehouse UNIQUE (product_id, warehouse_id)
);

CREATE TABLE inventory_reservations (
    id VARCHAR(255) PRIMARY KEY,
    order_id VARCHAR(36) NOT NULL,
    inventory_id VARCHAR(36) NOT NULL,
    product_id VARCHAR(36) NOT NULL,
    quantity INTEGER NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(20) NOT NULL
);
CREATE INDEX idx_reservation_order ON inventory_reservations(order_id);
CREATE INDEX idx_reservation_expiry ON inventory_reservations(status, expires_at);

CREATE TABLE cart_items (
    id VARCHAR(255) PRIMARY KEY,
    customer_id VARCHAR(100) NOT NULL,
    product_id VARCHAR(36) NOT NULL,
    quantity INTEGER NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_cart_customer_product UNIQUE (customer_id, product_id)
);

CREATE TABLE orders (
    id VARCHAR(255) PRIMARY KEY,
    customer_id VARCHAR(100) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    delivery_address VARCHAR(500) NOT NULL,
    status VARCHAR(24) NOT NULL,
    payment_method VARCHAR(24) NOT NULL,
    coupon_code VARCHAR(40),
    subtotal NUMERIC(12, 2) NOT NULL,
    discount NUMERIC(12, 2) NOT NULL,
    total NUMERIC(12, 2) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    reservation_expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT uk_order_customer_idempotency UNIQUE (customer_id, idempotency_key)
);
CREATE INDEX idx_order_customer_created ON orders(customer_id, created_at);

CREATE TABLE order_items (
    id VARCHAR(255) PRIMARY KEY,
    order_id VARCHAR(255) NOT NULL,
    product_id VARCHAR(36) NOT NULL,
    product_name VARCHAR(160) NOT NULL,
    quantity INTEGER NOT NULL,
    unit_price NUMERIC(12, 2) NOT NULL,
    CONSTRAINT fk_order_item_order FOREIGN KEY (order_id) REFERENCES orders(id)
);

CREATE TABLE payments (
    id VARCHAR(255) PRIMARY KEY,
    order_id VARCHAR(36) NOT NULL,
    customer_id VARCHAR(100) NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    method VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    gateway_transaction_id VARCHAR(120),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uk_payment_order UNIQUE (order_id),
    CONSTRAINT uk_payment_gateway_transaction UNIQUE (gateway_transaction_id)
);

CREATE TABLE refunds (
    id VARCHAR(255) PRIMARY KEY,
    payment_id VARCHAR(36) NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    reason VARCHAR(300) NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uk_refund_payment UNIQUE (payment_id),
    CONSTRAINT fk_refund_payment FOREIGN KEY (payment_id) REFERENCES payments(id)
);

CREATE TABLE coupons (
    code VARCHAR(40) PRIMARY KEY,
    type VARCHAR(12) NOT NULL,
    coupon_value NUMERIC(8, 2) NOT NULL,
    max_redemptions INTEGER NOT NULL,
    redeemed_count INTEGER NOT NULL,
    starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    active BOOLEAN NOT NULL,
    version BIGINT NOT NULL
);

CREATE TABLE coupon_usage (
    id VARCHAR(255) PRIMARY KEY,
    coupon_code VARCHAR(40) NOT NULL,
    customer_id VARCHAR(100) NOT NULL,
    order_id VARCHAR(36) NOT NULL,
    redeemed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_coupon_customer UNIQUE (coupon_code, customer_id),
    CONSTRAINT fk_coupon_usage_coupon FOREIGN KEY (coupon_code) REFERENCES coupons(code)
);

CREATE TABLE customer_addresses (
    id VARCHAR(255) PRIMARY KEY,
    customer_id VARCHAR(100) NOT NULL,
    label VARCHAR(50) NOT NULL,
    line1 VARCHAR(300) NOT NULL,
    line2 VARCHAR(300),
    city VARCHAR(100) NOT NULL,
    postal_code VARCHAR(20) NOT NULL,
    contact_phone VARCHAR(20) NOT NULL,
    default_address BOOLEAN NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_address_customer ON customer_addresses(customer_id);

CREATE TABLE outbox_events (
    id VARCHAR(255) PRIMARY KEY,
    aggregate_type VARCHAR(40) NOT NULL,
    aggregate_id VARCHAR(100) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    payload TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX idx_outbox_pending ON outbox_events(published_at, created_at);
