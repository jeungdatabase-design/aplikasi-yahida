# Phase 12 — Audit and CBT Session Recovery

## Delivered
- Reviewed the Phase 11 native source package and backend adapter.
- Added CBT attempt restoration after Android activity/process recreation by reloading the active attempt through the existing `exam_view` RPC.
- Added a visible restoration/loading state and manual retry when restoration fails.
- Bumped Android version to 2.7.0-native-preview (versionCode 12).
- No Supabase schema, RLS, Auth settings, or production data changes.

## Validation
- Source archive and file structure checked.
- Static review of the changed CBT state flow completed.
- Gradle/Android compilation not run: this environment has no Gradle executable, Gradle wrapper, or Android SDK configured.
- No live RPC/RLS test or physical-device test performed.

## Important
The recovery flow relies on the existing `exam_view(p_exam)` RPC to return the current server-side attempt and remaining time. Test with a real test exam before official student use.
