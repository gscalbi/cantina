-- Partidas de sudoku de quien tiene cuenta. Las dos tablas de los mejores salen de acá. Eliminar la cuenta las borra.
CREATE TABLE sudoku_game (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     bigint      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    level       text        NOT NULL CHECK (level IN ('easy', 'normal', 'hard', 'expert')),
    -- Las 81 casillas, fila por fila. En `clues` las vacías van con 0.
    clues       text        NOT NULL,
    solution    text        NOT NULL,
    started_at  timestamptz NOT NULL,
    -- Cuándo llegó resuelta: decide el mes y los empates. Vacío: sin terminar.
    finished_at timestamptz,
    seconds     integer,
    -- 0: se usaron pistas y no cuenta para nada.
    points      integer,
    CHECK ((finished_at IS NULL) = (seconds IS NULL) AND (finished_at IS NULL) = (points IS NULL))
);
CREATE INDEX sudoku_game_user_idx ON sudoku_game (user_id);
CREATE INDEX sudoku_game_finished_idx ON sudoku_game (finished_at) WHERE points > 0;
