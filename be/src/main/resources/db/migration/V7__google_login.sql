-- Sign in with Google: an account can be created from a Google identity (no password), or an existing
-- email account can be linked to one. google_sub is Google's stable id for the person; it never changes,
-- even when the Google email does.
ALTER TABLE users ADD COLUMN google_sub VARCHAR(64) NULL;
ALTER TABLE users MODIFY COLUMN password_hash VARCHAR(100) NULL;
ALTER TABLE users ADD CONSTRAINT uk_users_google_sub UNIQUE (google_sub);
