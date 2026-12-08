# YAHIDA LMS Android Native — Phase 9

## Delivered
- Native teacher/admin academic report page.
- Class filter (Semua, VII, VIII, IX) and subject filter.
- Per-student learning progress, submitted-task count, graded-task average, completed-exam count, exam-score average, and combined average.
- Aggregate student count, average progress, and average combined score.
- CSV export using Android's document picker.
- Version 2.4.0-native-preview (versionCode 9).

## Source compatibility
The report calculation follows `rekapRows()` in `migration_reference/index-legacy.html`:
- Pending students are excluded.
- Progress is completed material count divided by material count for that student's class and selected courses.
- Task average includes only submitted tasks with a non-null grade.
- Exam average includes only exam results for that student and the selected courses.
- Combined average is the average of task average and exam average when either or both exist.

## Backend and safety
- Reads existing `profiles`, `courses`, `materi`, `progress`, `tasks`, `submissions`, `exams`, and `results` tables using the current authenticated session.
- No SQL migration, schema change, RLS change, Auth configuration change, or production data mutation is included.
- Access depends on the existing Supabase RLS policies allowing teacher/admin reads. This must be tested with a real teacher/admin account before production use.
- No service-role key is included.

## Validation status
- Source files and ZIP archive integrity checked.
- Android compilation and device testing have not been run in this environment (no configured Android SDK/Gradle wrapper available).
