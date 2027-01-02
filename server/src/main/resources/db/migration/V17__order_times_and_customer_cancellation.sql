-- `requested_for`: para qué hora se pidió, vacío si es lo antes posible. `estimated_at`: para cuándo lo prometió la
-- cantina, vacío si no lo aceptó o no dijo la demora.
ALTER TABLE customer_order
    ADD COLUMN requested_for timestamptz,
    ADD COLUMN estimated_at timestamptz,
    -- Hasta acá solo se cancelaba uno vencido sin pago. Ahora también el cliente, en efectivo o ya pagado.
    DROP CONSTRAINT customer_order_check10,
    ADD CONSTRAINT customer_order_cancelled_check
        CHECK (status <> 'cancelled' OR payment_method = 'cash' OR payment_status IN ('paid', 'unpaid'));
