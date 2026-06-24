-- Seed default subject; safe to re-run on databases created from older schema scripts.
INSERT INTO subjects (id, name, slug, sort_order)
VALUES (1, 'Математика', 'math', 0)
ON CONFLICT (slug) DO NOTHING;

SELECT setval(
    pg_get_serial_sequence('subjects', 'id'),
    GREATEST((SELECT COALESCE(MAX(id), 1) FROM subjects), 1)
);
