-- La plata se guarda en centavos (PAY-1).
CREATE TABLE shop (
    id                 smallint PRIMARY KEY CHECK (id = 1),
    is_open            boolean  NOT NULL,
    delivery_fee_cents bigint   NOT NULL CHECK (delivery_fee_cents >= 0)
);

INSERT INTO shop (id, is_open, delivery_fee_cents) VALUES (1, false, 0);

CREATE TABLE category (
    id       text PRIMARY KEY,
    name     text    NOT NULL,
    position integer NOT NULL
);

CREATE TABLE product (
    id          text PRIMARY KEY,
    category_id text    NOT NULL REFERENCES category (id),
    name        text    NOT NULL,
    description text    NOT NULL,
    price_cents bigint  NOT NULL CHECK (price_cents >= 0),
    in_stock    boolean NOT NULL DEFAULT true,
    position    integer NOT NULL
);

-- Cada grupo es de elección única: la primera opción es la que viene marcada.
CREATE TABLE option_group (
    product_id text    NOT NULL REFERENCES product (id),
    id         text    NOT NULL,
    name       text    NOT NULL,
    position   integer NOT NULL,
    PRIMARY KEY (product_id, id)
);

CREATE TABLE option (
    product_id  text    NOT NULL,
    group_id    text    NOT NULL,
    id          text    NOT NULL,
    name        text    NOT NULL,
    extra_cents bigint  NOT NULL CHECK (extra_cents >= 0),
    position    integer NOT NULL,
    PRIMARY KEY (product_id, group_id, id),
    FOREIGN KEY (product_id, group_id) REFERENCES option_group (product_id, id)
);
