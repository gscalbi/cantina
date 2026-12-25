-- Cada edición de la cantina sube la versión: quien edita manda la que vio y, si otro cambió antes, no pisa nada.
ALTER TABLE shop    ADD COLUMN version bigint NOT NULL DEFAULT 0;
ALTER TABLE product ADD COLUMN version bigint NOT NULL DEFAULT 0;
