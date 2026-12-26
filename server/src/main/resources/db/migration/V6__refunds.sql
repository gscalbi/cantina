-- `refund_due`: devolución en curso. `refunded`: Mercado Pago la confirmó. `refund_failed`: la rechazó y hay que
-- resolverla a mano. En estos estados, `checked_at` es el último intento.
ALTER TABLE payment_charge
    ADD COLUMN refund_attempts integer NOT NULL DEFAULT 0 CHECK (refund_attempts >= 0),
    DROP CONSTRAINT payment_charge_state_check,
    ADD CONSTRAINT payment_charge_state_check CHECK (state IN
        ('open', 'declined', 'closed', 'approved', 'unsettled', 'refund_due', 'refunded', 'refund_failed')),
    ADD CHECK (state NOT IN ('refunded', 'refund_failed') OR provider_order_id IS NOT NULL);
