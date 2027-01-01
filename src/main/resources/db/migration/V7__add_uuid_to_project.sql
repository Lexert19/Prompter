ALTER TABLE project
    ADD COLUMN uuid UUID;

UPDATE project
SET uuid = gen_random_uuid()
WHERE uuid IS NULL;

ALTER TABLE project
    ALTER COLUMN uuid SET NOT NULL,
    ALTER COLUMN uuid SET DEFAULT gen_random_uuid();

ALTER TABLE project
    ADD CONSTRAINT uk_project_uuid UNIQUE (uuid);