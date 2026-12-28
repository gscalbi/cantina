-- PAY-5: claves de las que ya se contestó que no hay pedido. Un envío que llega tarde con una de estas no crea nada.
CREATE TABLE closed_order_key (
    user_id         bigint NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    idempotency_key text   NOT NULL,
    PRIMARY KEY (user_id, idempotency_key)
);

-- Lo que escribió la cantina puede nombrar a la persona. Las cuentas ya eliminadas lo conservaban.
UPDATE customer_order SET reject_reason = '' WHERE user_id IS NULL AND status = 'rejected';
