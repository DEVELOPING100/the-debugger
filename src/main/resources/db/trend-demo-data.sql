-- LabLine trend demo data (SCRUM-16)
-- The Debugger team, CS2043
--
-- Adds two past CS2043 labs (Fall 2024 and Fall 2025) full of resolved
-- help requests, so the topic trend matrix has more than one term to compare.
--
-- Run AFTER data.sql (it uses the demo course, categories and accounts):
--   psql "$DB_URL" -f src/main/resources/db/trend-demo-data.sql
-- Safe to re-run: it removes its own two past labs first.
-- Re-running data.sql also removes them, so run this again after that.

BEGIN;

-- Remove a previous run of this script
DELETE FROM help_requests
WHERE session_id IN (SELECT id FROM lab_sessions WHERE join_code IN ('PAST24', 'PAST25'));
DELETE FROM lab_sessions WHERE join_code IN ('PAST24', 'PAST25');

-- Two past labs, closed, in the same CS2043 course
INSERT INTO lab_sessions (course_id, name, room, start_time, end_time, join_code, queue_open)
SELECT c.id, past.name, 'ITC 243', past.starts, past.starts + INTERVAL '3 hours', past.code, FALSE
FROM courses c
CROSS JOIN (VALUES
  ('Lab 7 - Fall 2024', TIMESTAMP '2024-10-16 14:30', 'PAST24'),
  ('Lab 7 - Fall 2025', TIMESTAMP '2025-10-15 14:30', 'PAST25')
) AS past(name, starts, code)
WHERE c.code = 'CS2043';

-- How many students asked about each topic in each past lab.
-- Logic Bugs stays near the top every year (a recurring problem);
-- Git/GitHub jumps in 2025.
INSERT INTO help_requests (session_id, student_id, category_id, description, seat, status,
                           claimed_by, time_joined, queue_order, time_claimed, time_resolved)
SELECT ls.id, s.id, cat.id,
       'Past question about ' || cat.name, 'A' || LPAD(n::text, 2, '0'), 'RESOLVED',
       ta.id,
       ls.start_time + n * INTERVAL '3 minutes',
       ls.start_time + n * INTERVAL '3 minutes',
       ls.start_time + n * INTERVAL '3 minutes' + INTERVAL '6 minutes',
       ls.start_time + n * INTERVAL '3 minutes' + INTERVAL '14 minutes'
FROM (VALUES
  ('PAST24', 'Logic Bugs', 14), ('PAST24', 'Compilation Errors', 11),
  ('PAST24', 'Git/GitHub', 5),  ('PAST24', 'Design Questions', 4),
  ('PAST25', 'Logic Bugs', 12), ('PAST25', 'Git/GitHub', 13),
  ('PAST25', 'Compilation Errors', 6), ('PAST25', 'Design Questions', 3)
) AS plan(code, topic, how_many)
JOIN lab_sessions ls ON ls.join_code = plan.code
JOIN categories cat ON cat.course_id = ls.course_id AND cat.name = plan.topic
CROSS JOIN generate_series(1, plan.how_many) AS n
JOIN users ta ON ta.email = 'ta.demo@unb.ca'
JOIN users s ON s.email = 'student' || (n % 3 + 1) || '.demo@unb.ca';

COMMIT;
