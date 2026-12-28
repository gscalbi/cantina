-- La app que arma ella misma la notificación del pedido manda qué ingreso tiene abierto, y lo recibe en cada mensaje para
-- descartar los de otro. A las anteriores se les manda el aviso ya armado.
ALTER TABLE notification_device ADD COLUMN app_session text CHECK (length(app_session) BETWEEN 1 AND 64);
