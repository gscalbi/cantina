-- El nombre que corrige la persona no lo vuelve a pisar el de Google.
ALTER TABLE app_user ADD COLUMN name_edited boolean NOT NULL DEFAULT false;

-- Vacío: el pedido es de una cuenta eliminada.
ALTER TABLE customer_order ALTER COLUMN user_id DROP NOT NULL;

CREATE TABLE saved_address (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id      bigint  NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    label        text    NOT NULL,
    street       text    NOT NULL,
    instructions text,
    is_default   boolean NOT NULL DEFAULT false
);
CREATE INDEX saved_address_user ON saved_address (user_id);
CREATE UNIQUE INDEX saved_address_default ON saved_address (user_id) WHERE is_default;

CREATE TABLE saved_phone (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    bigint  NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    label      text    NOT NULL,
    number     text    NOT NULL,
    is_default boolean NOT NULL DEFAULT false
);
CREATE INDEX saved_phone_user ON saved_phone (user_id);
CREATE UNIQUE INDEX saved_phone_default ON saved_phone (user_id) WHERE is_default;
