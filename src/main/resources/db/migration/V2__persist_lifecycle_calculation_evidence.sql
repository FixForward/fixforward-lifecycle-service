ALTER TABLE lifecycle_assessments ADD COLUMN currency varchar(3);
ALTER TABLE lifecycle_assessments ADD COLUMN input_evidence text;

ALTER TABLE lifecycle_options ADD COLUMN calculation_status varchar(40) NOT NULL DEFAULT 'INSUFFICIENT_DATA';
ALTER TABLE lifecycle_options ADD COLUMN ranking_position integer;
ALTER TABLE lifecycle_options ALTER COLUMN score DROP NOT NULL;
ALTER TABLE lifecycle_options ALTER COLUMN estimated_value DROP NOT NULL;
