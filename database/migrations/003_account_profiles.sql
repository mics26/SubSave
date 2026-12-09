CREATE TABLE IF NOT EXISTS account_profiles (
  account_id BINARY(16) NOT NULL,
  display_name VARCHAR(80) NOT NULL,
  email VARCHAR(254) COLLATE utf8mb4_0900_as_cs NOT NULL,
  password_hash VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NULL,
  session_version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (account_id),
  UNIQUE KEY account_profiles_email (email),
  CONSTRAINT account_profiles_account_fk FOREIGN KEY (account_id) REFERENCES accounts (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- Carry over profile details and ownership. Old password hashes need a reset.
INSERT IGNORE INTO account_profiles (account_id, display_name, email)
SELECT account_id, display_name, email FROM account_credentials;
