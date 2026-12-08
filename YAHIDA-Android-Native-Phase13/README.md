# YAHIDA LMS — Android Native Phase 13

## Phase 13 additions
- Responsive overlay navigation drawer with backdrop and close control.
- Scrollable full navigation list that does not squeeze the Android content area.
- GitHub Actions build workflow with Gradle validation and debug APK artifact upload.
- Version bumped to 2.8.0-native-preview (versionCode 13).

# YAHIDA LMS — Android Native Phase 12

## Phase 10 additions
- Teacher/admin-only Kelola Pembelajaran screen.
- Create, edit, and delete courses, learning materials, and tasks.
- Course fields, material links/text/order, task deadline/instructions/late-submission setting follow the legacy Supabase contract.
- Version bumped to 2.5.0-native-preview (versionCode 10).

## Phase 9 additions (retained)
- Native academic grade report for teacher/admin accounts.
- Class and subject filters.
- Per-student material progress, task submissions, graded-task average, completed exams, exam average, and combined average.
- Summary cards for student count, average progress, and average combined score.
- CSV export through Android document picker.
- Version bumped to 2.4.0-native-preview (versionCode 9).



## Phase 8 additions (retained)
- Native Data Induk Siswa screen for teacher/admin accounts.
- Student search by name or NIS and class filters (VII, VIII, IX).
- Student summary counts: total, pending approval, and active accounts.
- Approve pending registrations using the existing `admin_approve(p_id)` RPC.
- Add student accounts using the existing `admin_add_student(p_name, p_nis, p_kelas, p_pass)` RPC.
- Reset student password using `admin_reset_password(p_id)` (legacy default: `siswa123`).
- Delete student accounts using `admin_delete_student(p_id)`.
- All privileged operations remain server-side RPC calls; no service-role key or direct Auth-admin operation is added to the Android client.
- Version bumped to 2.3.0-native-preview (versionCode 8).

## Important backend/security assumptions
- No SQL migration, production database edit, Auth configuration edit, or RLS policy change is included.
- The student screen reads `profiles` with `role=eq.siswa`. The logged-in teacher/admin must already have SELECT permission under existing RLS.
- The four `admin_*` RPCs must already exist and enforce teacher/admin authorization server-side. A successful HTTP response must be verified against the live project; this package has not called the production RPCs.
- Password reset behavior is inherited from the legacy LMS RPC and defaults to `siswa123`; advise students to change it after login.
- The UI hides Data Induk from student accounts, but this is not a security boundary. RLS and RPC authorization remain mandatory.

## Retained from earlier phases
- Kotlin + Jetpack Compose application shell, login and session restoration.
- Native profile, module/material and progress screens.
- Native task submission and grading.
- Native CBT attempt screen and repository RPC adapters.
- Original HTML source retained only under `migration_reference/` for feature parity comparison; it is not loaded by WebView.

## Backend contract assumptions
No production database or policy changes are included. Existing Supabase tables and fields expected by the application:
- `threads`: `id`, `title`, `body`, `by`, `at`
- `replies`: `id`, `thread_id`, `by`, `text`, `at`
- `announcements`: `id`, `title`, `body`, `by`, `at`
- `tasks`: `id`, `title`, `course_id`, `due`, `descr`, `late`
- `submissions`: `id`, `task_id`, `user_id`, `text`, `grade`, `fb`, `at`
- Storage bucket: private `tugas`
- RPC: `submit_task(p_task, p_text)`

The app uses the existing public Supabase client key. Never embed a service-role key in Android. Supabase RLS and Storage policies must authorize only the intended actions. In particular, test topic/announcement deletion, posting and replies, task upload, signed file access, and grading using real student and teacher accounts.

## Known remaining gaps
- Full notification behavior remains outstanding.
- Direct PDF upload is not included; teachers can provide an existing PDF URL.
- Teacher-side exam creation/editing is not yet migrated to the native interface.
- Native PDF viewer and embedded in-app video playback are not yet implemented. Direct PDF/video URLs are opened externally.
- CBT timer persistence across process death, offline/reconnect conflict handling, and server-side result verification require device testing.
- Validate actual RPC return shapes and RLS against the production Supabase project before release.
- End-to-end test every legacy workflow on physical Android devices and compare against `migration_reference/index-legacy.html`.

## Build
Open this folder in Android Studio with JDK 17, Android Gradle Plugin 8.5.2, Gradle 8.7 and compile SDK 35. Or push to GitHub and run `.github/workflows/build.yml` to produce a debug APK artifact.

Phase 9 reporting and Phase 10 teaching tools use existing tables only and do not change the database. Phase 10 writes through the authenticated REST session and depends on existing RLS policies. Existing RLS must permit teacher/admin reads of `profiles`, `courses`, `materi`, `progress`, `tasks`, `submissions`, `exams`, and `results`.

This ZIP was integrity-checked, but no Gradle build, live Supabase RPC/RLS test, or physical-device test has been performed in this environment. It is not a production-certified APK.


## Phase 11 — Notifications and learning flow

- Added a native notification inbox derived from existing LMS data: student task reminders, available exams, school announcements, pending student approvals, and ungraded submissions (depending on role and existing RLS access).
- Added local per-user read markers and refresh/open actions.
- Notification list is assembled on demand from existing tables; no push service, new table, migration, or database policy is introduced.
- CBT already saves each selected answer through the existing `save_answer` RPC and automatically calls `finish_exam` when the remaining timer reaches zero; this behavior is retained.
- Video and public PDF URLs continue to open through Android's registered viewer/browser. Private `pdf_path` storage playback is not guessed because the legacy source does not identify its storage bucket.
- Version: 2.6.0-native-preview (versionCode 11).

### Phase 11 validation
- Source/archive integrity can be checked locally.
- Android compilation and device testing have not been run in this environment.
- Notification visibility depends on the current account's Supabase RLS permissions. The app does not create push notifications; the inbox refreshes from existing records.


## Phase 12 — audit and CBT session recovery

- Audited the native app shell, Supabase REST/RPC adapter, student administration, teaching tools, grade report, discussion, notifications, and CBT flow.
- Fixed CBT activity/process recreation: the exam ID remains restorable and the app reloads the existing server-side attempt through `exam_view` instead of leaving a blank exam screen or starting a second attempt.
- Added an explicit recovery state and manual retry when the existing attempt cannot be rehydrated due to connectivity or backend errors.
- Kept answer saving and exam finalization server-side through the existing RPC contract.
- Version: 2.7.0-native-preview (versionCode 12).

### Phase 12 audit findings / release gates

1. No database schema, RLS, Auth configuration, or production data was changed.
2. Existing RPC authorization and RLS remain unverified against live teacher/student accounts. The UI hiding admin menus is not a security boundary.
3. The mobile client contains only the public Supabase client key; never replace it with a service-role/secret key.
4. Session tokens are currently stored in app-private SharedPreferences. Consider migrating to encrypted storage in a separately tested security update; do not invalidate existing sessions without a migration plan.
5. CBT must be tested with airplane-mode transitions, activity recreation, process termination, server timeout, and repeated finish requests before an official exam. The new recovery path depends on the existing `exam_view` RPC returning the active attempt and remaining time.
6. Android build, live Supabase tests, and physical-device tests have not been executed in this environment. This archive is a source package, not a verified APK.

### Manual acceptance checklist

- [ ] Build debug APK with JDK 17, Gradle 8.7, Android Gradle Plugin 8.5.2, compile SDK 35.
- [ ] Login/logout and session refresh with student, teacher, and admin accounts.
- [ ] Verify students cannot invoke admin RPCs even if they call endpoints outside the UI.
- [ ] Verify student data, grading, deletion, announcements, and uploads are constrained by RLS.
- [ ] Start a CBT attempt, answer questions, rotate/recreate the activity, kill/reopen the app, and confirm the same attempt resumes with server time.
- [ ] Verify finishing an exam twice does not duplicate or corrupt results.
- [ ] Test file upload/download and signed URL expiry.
- [ ] Compare all migrated workflows against `migration_reference/index-legacy.html`.


## Phase 13 validation
- ZIP/source integrity checked after packaging.
- Gradle is not installed in the current execution environment, so Android compilation was not run.
- Run the GitHub Actions workflow after pushing this project to the repository; download the `YAHIDA-Native-Debug-APK` artifact only after the workflow succeeds.
- Test drawer open/close, navigation, small-screen layout, login, CBT, uploads, and role permissions on physical Android devices.
