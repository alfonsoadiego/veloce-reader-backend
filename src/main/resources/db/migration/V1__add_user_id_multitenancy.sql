-- Veloce Reader: Multi-tenancy migration
-- Add userId column to all entities for per-user data isolation
-- Run BEFORE deploying the new backend version

-- 1. Add nullable userId column to all tables
ALTER TABLE books ADD COLUMN user_id VARCHAR(255);
ALTER TABLE reading_progress ADD COLUMN user_id VARCHAR(255);
ALTER TABLE notes ADD COLUMN user_id VARCHAR(255);
ALTER TABLE user_settings ADD COLUMN user_id VARCHAR(255);

-- 2. Assign existing data to legacy admin user
UPDATE books SET user_id = 'admin-legacy' WHERE user_id IS NULL;
UPDATE reading_progress SET user_id = 'admin-legacy' WHERE user_id IS NULL;
UPDATE notes SET user_id = 'admin-legacy' WHERE user_id IS NULL;
UPDATE user_settings SET user_id = 'admin-legacy' WHERE user_id IS NULL;

-- 3. Make userId NOT NULL
ALTER TABLE books ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE reading_progress ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE notes ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE user_settings ALTER COLUMN user_id SET NOT NULL;

-- 4. Drop old unique constraints and add new composite ones
-- Books: fileHash uniqueness scoped to user
ALTER TABLE books DROP CONSTRAINT IF EXISTS uk_books_file_hash;
ALTER TABLE books DROP CONSTRAINT IF EXISTS books_file_hash_key;
ALTER TABLE books ADD CONSTRAINT uk_books_user_file_hash UNIQUE (user_id, file_hash);

-- Books: opdsEntryId uniqueness scoped to user
ALTER TABLE books DROP CONSTRAINT IF EXISTS uk_books_opds_entry_id;
ALTER TABLE books DROP CONSTRAINT IF EXISTS books_opds_entry_id_key;
ALTER TABLE books ADD CONSTRAINT uk_books_user_opds_entry UNIQUE (user_id, opds_entry_id);

-- UserSettings: one settings row per user
ALTER TABLE user_settings ADD CONSTRAINT uk_user_settings_user_id UNIQUE (user_id);

-- 5. Add indexes for common queries
CREATE INDEX IF NOT EXISTS idx_books_user_id ON books(user_id);
CREATE INDEX IF NOT EXISTS idx_reading_progress_user_id ON reading_progress(user_id);
CREATE INDEX IF NOT EXISTS idx_notes_user_id ON notes(user_id);
CREATE INDEX IF NOT EXISTS idx_reading_progress_book_user ON reading_progress(book_id, user_id);
CREATE INDEX IF NOT EXISTS idx_notes_book_user ON notes(book_id, user_id);
