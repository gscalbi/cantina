-- Pedidos en efectivo. Nombres y precios se copian al crear el pedido: cambiar la carta no cambia un pedido hecho.
CREATE TABLE customer_order (
    id                 bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id            bigint      NOT NULL REFERENCES app_user (id),
    -- PAY-5: la misma clave de la misma persona devuelve el pedido ya creado.
    idempotency_key    text        NOT NULL,
    request_hash       text        NOT NULL,
    status             text        NOT NULL CHECK (status IN
        ('received', 'in_kitchen', 'on_the_way', 'ready_for_pickup', 'delivered', 'rejected')),
    pickup             boolean     NOT NULL,
    address            text,
    phone              text        NOT NULL,
    tender_cents       bigint      CHECK (tender_cents >= total_cents),
    subtotal_cents     bigint      NOT NULL CHECK (subtotal_cents >= 0),
    delivery_fee_cents bigint      NOT NULL CHECK (delivery_fee_cents >= 0),
    total_cents        bigint      NOT NULL CHECK (total_cents = subtotal_cents + delivery_fee_cents),
    reject_reason      text,
    created_at         timestamptz NOT NULL,
    UNIQUE (user_id, idempotency_key),
    CHECK (pickup = (address IS NULL)),
    CHECK ((status = 'rejected') = (reject_reason IS NOT NULL)),
    CHECK (status <> 'on_the_way' OR NOT pickup),
    CHECK (status <> 'ready_for_pickup' OR pickup)
);

-- `unit_price_cents` ya suma los extras de las opciones.
CREATE TABLE order_line (
    order_id         bigint  NOT NULL REFERENCES customer_order (id),
    position         integer NOT NULL,
    product_id       text    NOT NULL,
    product_name     text    NOT NULL,
    unit_price_cents bigint  NOT NULL CHECK (unit_price_cents >= 0),
    quantity         integer NOT NULL CHECK (quantity > 0),
    note             text,
    PRIMARY KEY (order_id, position)
);

CREATE TABLE order_line_option (
    order_id      bigint  NOT NULL,
    line_position integer NOT NULL,
    position      integer NOT NULL,
    group_name    text    NOT NULL,
    option_name   text    NOT NULL,
    extra_cents   bigint  NOT NULL CHECK (extra_cents >= 0),
    PRIMARY KEY (order_id, line_position, position),
    FOREIGN KEY (order_id, line_position) REFERENCES order_line (order_id, position)
);
