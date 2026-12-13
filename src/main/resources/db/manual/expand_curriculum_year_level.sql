USE cosmos_db;

ALTER TABLE curricula
    MODIFY COLUMN year_level TEXT NOT NULL;
