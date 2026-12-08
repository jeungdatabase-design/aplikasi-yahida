# YAHIDA LMS Android Native — Phase 13

## Native navigation and mobile usability
- Replaced the side-by-side navigation rail with an overlay drawer. The drawer no longer compresses the learning screen on narrow Android displays.
- Added a dimmed, tappable backdrop, close control, app identity header, and scrollable menu for long navigation lists.
- Navigation now uses singleTop when selecting a destination from the drawer.
- Existing five-item bottom navigation remains compact; all other destinations are available in the drawer.

## Build pipeline
- Updated GitHub Actions to run only for main/master pushes or manual dispatch.
- Added read-only repository permission, concurrency cancellation, a Gradle configuration check, explicit debug build, and a named APK artifact with 14-day retention.
- Gradle 8.7, JDK 17, Android Gradle Plugin 8.5.2, Kotlin 2.0.10, compile SDK 35 retained.

## Version
- versionName: 2.8.0-native-preview
- versionCode: 13

## Safety and release status
- No Supabase schema, production data, Auth configuration, or RLS policy was changed.
- No service-role key was added.
- Build pipeline configuration is improved, but this environment does not have Gradle installed; compilation and device validation have not been performed.
- The GitHub Actions artifact will exist only after this source is pushed to the connected repository and the workflow completes successfully.
