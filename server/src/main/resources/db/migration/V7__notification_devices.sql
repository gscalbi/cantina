CREATE TABLE notification_device (
    token text PRIMARY KEY CHECK (length(token) BETWEEN 1 AND 4096),
    session_id bigint NOT NULL REFERENCES session (id) ON DELETE CASCADE
);
CREATE INDEX notification_device_session_idx ON notification_device (session_id);

-- Se anota en la misma transacción que el cambio. La restricción única evita repetir un aviso.
CREATE TABLE notification (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id bigint NOT NULL REFERENCES customer_order (id) ON DELETE CASCADE,
    kind text NOT NULL,
    charge_id bigint NOT NULL,
    title text NOT NULL,
    body text NOT NULL,
    created_at timestamptz NOT NULL,
    fanned_out boolean NOT NULL DEFAULT false,
    UNIQUE (order_id, kind, charge_id)
);
CREATE INDEX notification_pending_idx ON notification (id) WHERE NOT fanned_out;

-- Lo que falta enviar, uno por teléfono: un reintento no repite a los que ya lo recibieron.
CREATE TABLE notification_delivery (
    notification_id bigint NOT NULL REFERENCES notification (id) ON DELETE CASCADE,
    token text NOT NULL REFERENCES notification_device (token) ON DELETE CASCADE,
    attempts integer NOT NULL DEFAULT 0,
    next_attempt_at timestamptz NOT NULL,
    PRIMARY KEY (notification_id, token)
);
CREATE INDEX notification_delivery_token_idx ON notification_delivery (token);
