-- Optional local cache table inside customer's PostgreSQL database so container restarts
-- succeed even if the vendor licensing server is temporarily unreachable within the 7-day JWT window.
CREATE TABLE IF NOT EXISTS sys_license_cache (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    license_jwt TEXT NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
