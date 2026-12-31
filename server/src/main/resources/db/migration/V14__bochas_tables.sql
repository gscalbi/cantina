-- Mesas de bochas. Un tiro se guarda en enteros: con el mismo cálculo termina siempre en el mismo lugar.
ALTER TABLE game_table DROP CONSTRAINT game_table_game_check;
ALTER TABLE game_table ADD CONSTRAINT game_table_game_check CHECK (game IN ('truco', 'chinchon', 'bochas'));

-- Hacia dónde y con cuánta fuerza. Vacíos si no es un tiro.
ALTER TABLE game_event ADD COLUMN aim integer, ADD COLUMN power integer;
