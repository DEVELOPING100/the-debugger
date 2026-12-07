-- LabLine demo/seed data
-- The Debugger team, CS2043
--
-- Loads one course, one open lab session with a join code, a handful of
-- categories, an instructor, a TA, and three students — enough to log in
-- and run a full demo (join queue -> claim -> resolve) without touching
-- the database by hand.
--
-- All seed accounts use the same password: Password123!
-- (bcrypt hash below is for that password; cost factor 10)
--
-- This file is NOT run automatically. Load it manually after schema.sql,
-- e.g.: psql "$DB_URL" -f src/main/resources/db/schema.sql
--       psql "$DB_URL" -f src/main/resources/db/data.sql
-- Safe to re-run: it deletes any prior seed rows first (see bottom).

BEGIN;

-- Wipe previous seed data (keeps this script idempotent for demo resets)
DELETE FROM faq_entries;
DELETE FROM audit_log;
DELETE FROM help_requests;
DELETE FROM session_tas;
DELETE FROM categories;
DELETE FROM lab_sessions;
DELETE FROM courses;
DELETE FROM users WHERE email LIKE '%@unb.ca' AND email IN (
  'instructor.demo@unb.ca', 'ta.demo@unb.ca',
  'student1.demo@unb.ca', 'student2.demo@unb.ca', 'student3.demo@unb.ca'
);

-- Users
-- password for all demo accounts: Password123!
INSERT INTO users (email, name, password_hash, role) VALUES
  ('instructor.demo@unb.ca', 'Dr. Sarah Chen',   '$2b$10$sVY5EBFuIgRWU.Yth5Kzc.0SrZMYiZ69ANPBrU962fpwVpVhCv8x.', 'INSTRUCTOR'),
  ('ta.demo@unb.ca',         'Alex Morgan',       '$2b$10$sVY5EBFuIgRWU.Yth5Kzc.0SrZMYiZ69ANPBrU962fpwVpVhCv8x.', 'TA'),
  ('student1.demo@unb.ca',   'Jordan Lee',        '$2b$10$sVY5EBFuIgRWU.Yth5Kzc.0SrZMYiZ69ANPBrU962fpwVpVhCv8x.', 'STUDENT'),
  ('student2.demo@unb.ca',   'Priya Nair',        '$2b$10$sVY5EBFuIgRWU.Yth5Kzc.0SrZMYiZ69ANPBrU962fpwVpVhCv8x.', 'STUDENT'),
  ('student3.demo@unb.ca',   'Marcus Webb',       '$2b$10$sVY5EBFuIgRWU.Yth5Kzc.0SrZMYiZ69ANPBrU962fpwVpVhCv8x.', 'STUDENT');

-- Course
INSERT INTO courses (code, name, instructor_id)
SELECT 'CS2043', 'Software Engineering Fundamentals', id
FROM users WHERE email = 'instructor.demo@unb.ca';

-- Lab session: today, 3-hour window, queue already open for demo
INSERT INTO lab_sessions (course_id, name, room, start_time, end_time, join_code, queue_open)
SELECT c.id, 'Lab 7 - Demo Session', 'ITC 243',
       NOW() - INTERVAL '30 minutes', NOW() + INTERVAL '2 hours 30 minutes',
       'DEMO01', TRUE
FROM courses c WHERE c.code = 'CS2043';

-- TA assigned to the session
INSERT INTO session_tas (session_id, ta_id)
SELECT ls.id, u.id
FROM lab_sessions ls, users u
WHERE ls.join_code = 'DEMO01' AND u.email = 'ta.demo@unb.ca';

-- Categories
INSERT INTO categories (course_id, name)
SELECT c.id, cat FROM courses c
CROSS JOIN (VALUES ('Compilation Errors'), ('Git/GitHub'), ('Logic Bugs'), ('Design Questions')) AS t(cat)
WHERE c.code = 'CS2043';

-- A couple of sample help requests already in the queue, so the
-- TA view isn't empty on first load
INSERT INTO help_requests (session_id, student_id, category_id, description, seat, status)
SELECT ls.id, u.id, cat.id, 'My code throws a NullPointerException on line 42 and I can''t see why', 'B12', 'WAITING'
FROM lab_sessions ls, users u, categories cat
WHERE ls.join_code = 'DEMO01' AND u.email = 'student1.demo@unb.ca'
  AND cat.name = 'Logic Bugs' AND cat.course_id = ls.course_id;

INSERT INTO help_requests (session_id, student_id, category_id, description, seat, status)
SELECT ls.id, u.id, cat.id, 'Getting a merge conflict I don''t know how to resolve', 'A03', 'WAITING'
FROM lab_sessions ls, users u, categories cat
WHERE ls.join_code = 'DEMO01' AND u.email = 'student2.demo@unb.ca'
  AND cat.name = 'Git/GitHub' AND cat.course_id = ls.course_id;

COMMIT;

-- Done when: anyone can run schema.sql + data.sql against a fresh DB,
-- then log in as instructor.demo@unb.ca / ta.demo@unb.ca / student1.demo@unb.ca
-- (all password Password123!) and immediately see a populated queue.
