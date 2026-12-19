-- Google sign-in: accounts may have no password, and no phone until the user adds one.
ALTER TABLE app_user ADD COLUMN google_subject VARCHAR(255);
ALTER TABLE app_user ADD CONSTRAINT uq_app_user_google_subject UNIQUE (google_subject);
ALTER TABLE app_user ALTER COLUMN password_hash DROP NOT NULL;
ALTER TABLE app_user ALTER COLUMN phone DROP NOT NULL;
