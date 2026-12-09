ALTER TABLE lifecycle_assessments
    ADD COLUMN currency VARCHAR(3),
    ADD COLUMN repair_cost NUMERIC(12, 2),
    ADD COLUMN replacement_cost NUMERIC(12, 2),
    ADD COLUMN sell_value NUMERIC(12, 2),
    ADD COLUMN exchange_credit NUMERIC(12, 2),
    ADD COLUMN refurbishment_cost NUMERIC(12, 2),
    ADD COLUMN refurbished_resale_value NUMERIC(12, 2),
    ADD COLUMN recycling_value NUMERIC(12, 2),
    ADD COLUMN parts_recovery_value NUMERIC(12, 2),
    ADD COLUMN explanation_summary TEXT,
    ADD COLUMN explanation_recommendation TEXT,
    ADD COLUMN explanation_disclaimer TEXT;

ALTER TABLE lifecycle_assessments
    ALTER COLUMN created_at TYPE TIMESTAMP WITH TIME ZONE
    USING created_at AT TIME ZONE 'UTC';

ALTER TABLE lifecycle_options
    ADD COLUMN net_value NUMERIC(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN rank_no INTEGER NOT NULL DEFAULT 0;

WITH ranked_options AS (
    SELECT id,
           estimated_value,
           ROW_NUMBER() OVER (
               PARTITION BY assessment_id
               ORDER BY score DESC, type ASC, id ASC
           ) AS option_rank
    FROM lifecycle_options
)
UPDATE lifecycle_options AS option
SET net_value = ranked_options.estimated_value,
    rank_no = ranked_options.option_rank
FROM ranked_options
WHERE option.id = ranked_options.id;

ALTER TABLE lifecycle_options
    DROP COLUMN score,
    DROP COLUMN estimated_value;
