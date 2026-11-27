-- Rangs de tri par gravité (le tri alphabétique donnerait HIGH, LOW, MEDIUM, URGENT).
-- Colonnes calculées par PostgreSQL : rien à maintenir côté application.
ALTER TABLE tickets
    ADD COLUMN priority_rank SMALLINT GENERATED ALWAYS AS (
        CASE priority WHEN 'LOW' THEN 1 WHEN 'MEDIUM' THEN 2 WHEN 'HIGH' THEN 3 WHEN 'URGENT' THEN 4 END
    ) STORED,
    ADD COLUMN status_rank SMALLINT GENERATED ALWAYS AS (
        CASE status WHEN 'OPEN' THEN 1 WHEN 'IN_PROGRESS' THEN 2 WHEN 'RESOLVED' THEN 3 WHEN 'CLOSED' THEN 4 END
    ) STORED;
