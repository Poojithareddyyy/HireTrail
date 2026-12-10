-- For a new local account, replace the password placeholder before running.
-- Skip this script if you already have a dedicated MySQL user for hiretrail_db.
CREATE USER IF NOT EXISTS 'hiretrail'@'localhost'
  IDENTIFIED BY 'REPLACE_WITH_A_LOCAL_RANDOM_PASSWORD';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
  ON hiretrail_db.* TO 'hiretrail'@'localhost';
