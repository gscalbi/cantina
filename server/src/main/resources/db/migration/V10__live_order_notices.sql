-- La app que arma ella misma la notificación del pedido. A las anteriores se les manda el aviso ya armado.
ALTER TABLE notification_device ADD COLUMN live_orders boolean NOT NULL DEFAULT false;
