-- Mesas de la Sala de juegos. `version` sube con cada cambio que ven los jugadores.
CREATE TABLE game_table (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    game          text        NOT NULL CHECK (game IN ('truco', 'chinchon')),
    target        integer     NOT NULL,
    with_flor     boolean     NOT NULL,
    with_jokers   boolean     NOT NULL,
    seat_count    integer     NOT NULL CHECK (seat_count BETWEEN 2 AND 4),
    -- Vacío: la ve cualquiera en la lista de abiertas.
    code          text UNIQUE,
    status        text        NOT NULL DEFAULT 'waiting' CHECK (status IN ('waiting', 'playing', 'finished')),
    version       bigint      NOT NULL DEFAULT 1,
    -- Cuándo juega la máquina por quien no jugó o, terminada una mano, cuándo se reparte la siguiente.
    turn_deadline timestamptz CHECK ((turn_deadline IS NOT NULL) = (status = 'playing')),
    updated_at    timestamptz NOT NULL
);
CREATE INDEX game_table_status_idx ON game_table (status);

-- Quienes se sentaron, en orden: el primero abrió la mesa. El nombre se lee de la cuenta: eliminarla lo borra también acá.
CREATE TABLE game_seat (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    table_id     bigint  NOT NULL REFERENCES game_table (id) ON DELETE CASCADE,
    user_id      bigint REFERENCES app_user (id) ON DELETE SET NULL,
    status       text    NOT NULL DEFAULT 'playing'
        CHECK (status IN ('playing', 'eliminated', 'withdrawn', 'timed_out')),
    -- La mesa que ve la persona. Deja de serlo cuando se levanta, se retira o se sienta en otra.
    is_current   boolean NOT NULL DEFAULT true,
    missed_turns integer NOT NULL DEFAULT 0,
    is_ready     boolean NOT NULL DEFAULT false
);
CREATE INDEX game_seat_table_idx ON game_seat (table_id);
CREATE INDEX game_seat_user_idx ON game_seat (user_id);
-- Una mesa por persona a la vez.
CREATE UNIQUE INDEX game_seat_current_idx ON game_seat (user_id) WHERE is_current;

-- Todo lo que pasó en la partida: aplicado en orden da siempre lo mismo. `version` es la de la mesa después del cambio.
CREATE TABLE game_event (
    table_id        bigint  NOT NULL REFERENCES game_table (id) ON DELETE CASCADE,
    version         bigint  NOT NULL,
    kind            text    NOT NULL,
    -- Qué silla, contando desde 0. Vacío si es un reparto.
    seat            integer,
    card            text,
    by_machine      boolean NOT NULL DEFAULT false,
    -- Solo en los repartos: el mazo ya mezclado y el orden del pozo si se vuelve a mezclar.
    deck            text,
    reshuffle_order text,
    PRIMARY KEY (table_id, version)
);
