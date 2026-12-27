ALTER TABLE app_user
    ADD COLUMN first_name text,
    ADD COLUMN last_name text;

ALTER TABLE customer_order
    ADD COLUMN customer_first_name text,
    ADD COLUMN customer_last_name text,
    ADD COLUMN delivery_instructions text CHECK (delivery_instructions IS NULL
        OR (NOT pickup AND char_length(delivery_instructions) <= 200)),
    ADD COLUMN received_at timestamptz,
    ADD COLUMN in_kitchen_at timestamptz,
    ADD COLUMN on_the_way_at timestamptz,
    ADD COLUMN ready_for_pickup_at timestamptz,
    ADD COLUMN delivered_at timestamptz,
    ADD COLUMN rejected_at timestamptz,
    ADD COLUMN cancelled_at timestamptz;
