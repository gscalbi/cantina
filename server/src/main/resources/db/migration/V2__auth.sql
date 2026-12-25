-- Una persona por cuenta: `google:<sub>` o, en desarrollo, `dev:<cuenta>`. El rol sale del correo y la configuración,
-- y solo si Google es autoridad de ese correo (Gmail o `hd` del mismo dominio).
CREATE TABLE app_user (
    id                  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    subject             text    NOT NULL UNIQUE,
    email               text    NOT NULL,
    email_authoritative boolean NOT NULL
);

-- Cada nonce sirve para un solo ingreso con Google.
CREATE TABLE login_nonce (
    nonce      text PRIMARY KEY,
    expires_at timestamptz NOT NULL
);

-- Una sesión por ingreso. Si se reutiliza una renovación vieja, la sesión entera queda revocada.
CREATE TABLE session (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    bigint NOT NULL REFERENCES app_user (id),
    revoked_at timestamptz
);

-- Los tokens se guardan como SHA-256: una copia de la base no sirve para entrar.
CREATE TABLE access_token (
    token_hash text PRIMARY KEY,
    session_id bigint      NOT NULL REFERENCES session (id),
    expires_at timestamptz NOT NULL
);

CREATE TABLE refresh_token (
    token_hash text PRIMARY KEY,
    session_id bigint      NOT NULL REFERENCES session (id),
    expires_at timestamptz NOT NULL,
    used_at    timestamptz
);
