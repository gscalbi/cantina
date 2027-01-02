-- Lo que la cantina cuenta de sí misma. El plato del día vale hasta la medianoche de Argentina.
ALTER TABLE shop
    ADD COLUMN phone text,
    ADD COLUMN notice text CHECK (char_length(notice) <= 140),
    ADD COLUMN dish_of_the_day_id text REFERENCES product (id),
    ADD COLUMN dish_of_the_day_expires_at timestamptz;

-- Turnos de la semana, con el lunes como 1. Uno que cierra antes de la hora que abre termina al día siguiente.
CREATE TABLE shop_shift (
    weekday   smallint NOT NULL CHECK (weekday BETWEEN 1 AND 7),
    opens_at  time     NOT NULL,
    closes_at time     NOT NULL CHECK (closes_at <> opens_at),
    PRIMARY KEY (weekday, opens_at)
);

-- Un producto no se borra: hay pedidos que lo nombran.
ALTER TABLE product ADD COLUMN retired boolean NOT NULL DEFAULT false;
