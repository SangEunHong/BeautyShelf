ALTER TABLE users
    ADD COLUMN name VARCHAR(100) NULL,
    ADD COLUMN gender VARCHAR(10) NULL;

ALTER TABLE users
    ADD CONSTRAINT uk_users_nickname UNIQUE (nickname);
