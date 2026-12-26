-- Medio y estado de pago. Los pedidos anteriores son todos en efectivo.
ALTER TABLE customer_order
    ADD COLUMN payment_method     text NOT NULL DEFAULT 'cash' CHECK (payment_method IN ('cash', 'mercado_pago')),
    -- `unpaid`: el pedido terminó sin que se acreditara el pago.
    ADD COLUMN payment_status     text CHECK (payment_status IN ('pending', 'declined', 'paid', 'unpaid')),
    ADD COLUMN payment_expires_at timestamptz,
    DROP CONSTRAINT customer_order_status_check,
    ADD CHECK (status IN
        ('received', 'in_kitchen', 'on_the_way', 'ready_for_pickup', 'delivered', 'rejected', 'cancelled')),
    ADD CHECK ((payment_method = 'mercado_pago') = (payment_status IS NOT NULL)),
    ADD CHECK ((payment_method = 'mercado_pago') = (payment_expires_at IS NOT NULL)),
    ADD CHECK (payment_method = 'cash' OR tender_cents IS NULL),
    -- Lo que la cantina prepara con Mercado Pago está pagado.
    ADD CHECK (payment_method = 'cash' OR payment_status = 'paid' OR status IN ('received', 'rejected', 'cancelled')),
    ADD CHECK (status <> 'cancelled' OR (payment_method = 'mercado_pago' AND payment_status = 'unpaid'));

ALTER TABLE customer_order ALTER COLUMN payment_method DROP DEFAULT;

-- Un cobro por cada intento de pagar con Mercado Pago.
CREATE TABLE payment_charge (
    id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id          bigint      NOT NULL REFERENCES customer_order (id),
    -- PAY-5: clave de idempotencia y `external_reference` del cobro.
    reference         text        NOT NULL UNIQUE,
    -- `open` y `declined` se siguen consultando. `closed`: no entró plata. `refund_due`: hay que devolver el total.
    -- `unsettled`: entró plata y no se sabe si fue antes de la hora límite.
    state             text        NOT NULL CHECK (state IN
        ('open', 'declined', 'closed', 'approved', 'unsettled', 'refund_due')),
    -- Vacíos hasta que Mercado Pago contesta que creó el cobro. Si esa respuesta se perdió, la dirección no se recupera.
    provider_order_id text,
    checkout_url      text,
    created_at        timestamptz NOT NULL,
    -- Vacío: hay que consultarlo cuanto antes.
    checked_at        timestamptz,
    -- Cuándo se hizo la última consulta que Mercado Pago contestó.
    answered_at       timestamptz,
    CHECK (checkout_url IS NULL OR provider_order_id IS NOT NULL),
    CHECK (state NOT IN ('approved', 'unsettled', 'refund_due') OR provider_order_id IS NOT NULL)
);

CREATE INDEX payment_charge_order ON payment_charge (order_id);
CREATE UNIQUE INDEX payment_charge_provider ON payment_charge (lower(provider_order_id));
-- Un pedido se paga una sola vez: un segundo pago acreditado se devuelve.
CREATE UNIQUE INDEX payment_charge_approved ON payment_charge (order_id) WHERE state = 'approved';
