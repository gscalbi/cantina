-- Mesas de bochas. Un tiro se guarda en enteros: con el mismo cálculo termina siempre en el mismo lugar.
ALTER TABLE game_table DROP CONSTRAINT game_table_game_check;
ALTER TABLE game_table ADD CONSTRAINT game_table_game_check CHECK (game IN ('truco', 'chinchon', 'bochas'));

ALTER TABLE game_event
    -- Hacia dónde y con cuánta fuerza. Vacíos si no es un tiro.
    ADD COLUMN aim     integer,
    ADD COLUMN power   integer,
    -- Solo al empezar una mano de bochas: los tantos de cada silla y cuál empieza. Lo anterior ya no hace falta.
    ADD COLUMN score_0 integer,
    ADD COLUMN score_1 integer,
    ADD COLUMN starter integer;
