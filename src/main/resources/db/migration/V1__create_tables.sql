CREATE TABLE users (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

-- "groups" is a reserved word in MySQL 8
CREATE TABLE expense_groups (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    created_by BIGINT       NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    CONSTRAINT fk_groups_created_by FOREIGN KEY (created_by) REFERENCES users (id)
);

CREATE TABLE group_members (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    group_id  BIGINT      NOT NULL,
    user_id   BIGINT      NOT NULL,
    joined_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_group_members UNIQUE (group_id, user_id),
    CONSTRAINT fk_members_group FOREIGN KEY (group_id) REFERENCES expense_groups (id),
    CONSTRAINT fk_members_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE expenses (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    group_id    BIGINT         NOT NULL,
    paid_by     BIGINT         NOT NULL,
    created_by  BIGINT         NOT NULL,
    amount      DECIMAL(12, 2) NOT NULL,
    description VARCHAR(255)   NOT NULL,
    split_type  VARCHAR(20)    NOT NULL,
    created_at  DATETIME(6)    NOT NULL,
    CONSTRAINT fk_expenses_group FOREIGN KEY (group_id) REFERENCES expense_groups (id),
    CONSTRAINT fk_expenses_paid_by FOREIGN KEY (paid_by) REFERENCES users (id),
    CONSTRAINT fk_expenses_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_expenses_amount CHECK (amount > 0),
    INDEX ix_expenses_group_created (group_id, created_at)
);

CREATE TABLE expense_shares (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    expense_id   BIGINT         NOT NULL,
    user_id      BIGINT         NOT NULL,
    share_amount DECIMAL(12, 2) NOT NULL,
    CONSTRAINT uk_expense_shares UNIQUE (expense_id, user_id),
    CONSTRAINT fk_shares_expense FOREIGN KEY (expense_id) REFERENCES expenses (id),
    CONSTRAINT fk_shares_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_shares_amount CHECK (share_amount >= 0)
);

CREATE TABLE settlements (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    group_id   BIGINT         NOT NULL,
    from_user  BIGINT         NOT NULL,
    to_user    BIGINT         NOT NULL,
    amount     DECIMAL(12, 2) NOT NULL,
    created_at DATETIME(6)    NOT NULL,
    CONSTRAINT fk_settlements_group FOREIGN KEY (group_id) REFERENCES expense_groups (id),
    CONSTRAINT fk_settlements_from FOREIGN KEY (from_user) REFERENCES users (id),
    CONSTRAINT fk_settlements_to FOREIGN KEY (to_user) REFERENCES users (id),
    CONSTRAINT ck_settlements_amount CHECK (amount > 0)
);
