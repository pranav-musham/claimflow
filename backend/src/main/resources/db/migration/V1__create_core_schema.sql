-- Users (employees, managers, admins)
CREATE TABLE users (
                       id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                       email         VARCHAR(255) NOT NULL,
                       password_hash VARCHAR(255) NOT NULL,
                       full_name     VARCHAR(150) NOT NULL,
                       role          VARCHAR(20)  NOT NULL
                           CHECK (role IN ('EMPLOYEE', 'MANAGER', 'ADMIN')),
                       manager_id    BIGINT REFERENCES users (id),
                       enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
                       created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
                       updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
                       CONSTRAINT chk_users_not_own_manager CHECK (manager_id IS NULL OR manager_id <> id)
);
CREATE UNIQUE INDEX ux_users_email_lower ON users (LOWER(email));
CREATE INDEX ix_users_manager_id ON users (manager_id);

-- Expense categories (reference data)
CREATE TABLE expense_categories (
                                    id     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                    name   VARCHAR(50) NOT NULL UNIQUE,
                                    active BOOLEAN     NOT NULL DEFAULT TRUE
);

-- Claims
CREATE TABLE claims (
                        id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                        employee_id  BIGINT       NOT NULL REFERENCES users (id),
                        title        VARCHAR(150) NOT NULL,
                        description  TEXT,
                        status       VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                            CHECK (status IN ('DRAFT', 'SUBMITTED', 'APPROVED', 'REJECTED', 'PAID')),
                        submitted_at TIMESTAMPTZ,
                        version      BIGINT       NOT NULL DEFAULT 0,
                        created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
                        updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_claims_employee_id ON claims (employee_id);
CREATE INDEX ix_claims_status ON claims (status);

-- Line items: deleting a draft claim deletes its items
CREATE TABLE claim_line_items (
                                  id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                  claim_id     BIGINT        NOT NULL REFERENCES claims (id) ON DELETE CASCADE,
                                  category_id  BIGINT        NOT NULL REFERENCES expense_categories (id),
                                  expense_date DATE          NOT NULL,
                                  amount       NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
                                  description  VARCHAR(255),
                                  created_at   TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX ix_line_items_claim_id ON claim_line_items (claim_id);

-- Audit trail of every status change (no cascade: audit must survive)
CREATE TABLE claim_status_history (
                                      id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                      claim_id    BIGINT      NOT NULL REFERENCES claims (id),
                                      from_status VARCHAR(20),
                                      to_status   VARCHAR(20) NOT NULL,
                                      changed_by  BIGINT      NOT NULL REFERENCES users (id),
                                      comment     VARCHAR(500),
                                      changed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_status_history_claim_id ON claim_status_history (claim_id);