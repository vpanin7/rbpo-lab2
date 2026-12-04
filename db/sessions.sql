BEGIN;

CREATE TABLE IF NOT EXISTS public.user_sessions (
    id uuid PRIMARY KEY,
    username text NOT NULL,
    device_id text,
    access_token text NOT NULL,
    refresh_token text NOT NULL UNIQUE,
    access_token_expiry timestamptz NOT NULL,
    refresh_token_expiry timestamptz NOT NULL,
    status text NOT NULL CHECK (status IN ('ACTIVE', 'USED', 'REVOKED'))
);

GRANT SELECT, INSERT, UPDATE (status) ON public.user_sessions TO utilities_app;

COMMIT;
