# YAHIDA LMS Android Native — Phase 10

## Delivered
- New teacher/admin-only `Kelola Pembelajaran` screen.
- Create, edit, and delete courses (subject, category, class).
- Create, edit, and delete learning materials (title, text, video URL, PDF URL, ordering position).
- Create, edit, and delete tasks (title, course, due date, instructions, late-submission setting).
- Reads existing course/material/task records and refreshes after changes.
- Version 2.5.0-native-preview (versionCode 10).

## Source compatibility
The field names and values follow the legacy HTML's Supabase handlers:
- `courses`: `name`, `cat`, `kelas`
- `materi`: `title`, `body`, `video`, `pdf`, `course_id`, `pos`
- `tasks`: `title`, `course_id`, `due`, `descr`, `late`
- Course categories: Agama, Bahasa, Umum; classes: VII, VIII, IX.
- Direct PDF file upload is not included; use a PDF URL, matching the legacy online implementation.

## Backend and safety
- Uses the authenticated user's existing Supabase session and current REST API.
- No SQL migration, production schema change, RLS change, Auth configuration change, or service-role key is included.
- Existing RLS must permit teacher/admin SELECT, INSERT, UPDATE, DELETE on `courses`, `materi`, and `tasks` as appropriate. If policies do not permit a mutation, the app displays the server error; no policy is bypassed.
- Course deletion may be rejected by existing foreign-key constraints if dependent records remain. Review the data and backend cascade rules before deleting a course.

## Validation status
- ZIP integrity checked.
- Android build and physical-device tests have not been run in this environment. No Gradle executable/wrapper or configured Android SDK was available.
