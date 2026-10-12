ALTER TABLE users
    ADD CONSTRAINT ck_users_gender_unpopulated CHECK (gender IS NULL);

ALTER TABLE users
    DROP COLUMN gender;
