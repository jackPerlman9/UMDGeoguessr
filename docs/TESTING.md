# Current validation — December 6, 2026

The project now has one Firebase app, package `edu.umd.geoguessr`, with standard debug/release build types. Demo and live product flavors have been removed. Firebase service implementations and test-ad metadata are in `src/main`.

## GitHub handoff verification

A clean Git checkout was created from the committed source. It contained none of the ignored local service/SDK configuration files. After supplying the documented `app/google-services.json`, `secrets.properties`, and local SDK settings only in that verification checkout, `assembleDebug` and `testDebugUnitTest` passed; all 15 model tests passed with zero failures or errors. Staged source and embedded Word-document XML were checked for the configured API keys and common private-key/token patterns before the initial commit; none were present. `.gitignore` excludes local configuration, signing files, generated APKs, and caches. `docs/TEAM_SETUP.md` describes setup on teammates' computers, including authorizing each debug certificate for Maps.

## Build and model tests

`./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` completed successfully using Android Studio's bundled JDK. All 15 model unit tests passed, with zero failures, errors, or skips. These tests use a fake repository and do not test Firebase networking. Lint found no errors and 29 warnings; no lint baseline or blanket suppression was added. Android Studio Gradle sync also completed successfully.

The APK was installed over the prior Firebase app without clearing its data. The old demo package was disabled on the connected emulator, retaining its data while removing its launcher entry. Its source flavor and local repository are removed from the project. Older test records and documentation are archived.

## Firebase and Google Maps

The Cloud Maps key previously authorized only `edu.umd.geoguessr.demo`. With the owner's explicit approval, its Android restriction was changed to `edu.umd.geoguessr` with debug SHA-1 `A8:E5:20:4A:13:44:56:B5:C7:E4:69:6A:46:EE:7C:2F:AB:04:7C:C4`. The key and existing API restrictions were retained.

The app's Firebase challenge browser loaded its expected empty state without a configuration or permission error. The screenshot from the photo submission screen visibly shows real Google Maps campus labels and roads, and the custom red pin after selecting a location. This confirms tile authorization for the Firebase app on this Mac's debug build.

`tools/app_smoke_test.py` passed nine checks: Firebase service selection, challenge browser state, difficulty listener, photo selection action, campus name, configured Maps key, map location selection, local submission validation, and Android document picker. It restored the previous difficulty and did not upload a photo or write scores. Raw results and JUnit evidence are in `docs/validation/`.

The first smoke-test attempt ran before the activity finished opening; the runner was corrected to wait for its controls and then passed. This was a test synchronization issue.

## Photo Storage setup and integration verification

The owner enabled Blaze. The default bucket `umdgeoguessr.firebasestorage.app` was created in `us-east1`, initially in production mode. The approved `firebase/storage.rules` contents were published. The bucket matches the Android JSON configuration; no credential changes were required. Rules Playground denied an unauthenticated photo read and allowed an authenticated read.

The user's existing selected photo ("Aephi", Easy) uploaded successfully to Storage. The first metadata write exposed an error in the original Firestore campus validator: rule geopoints require `latitude()` and `longitude()` methods. The local rules and deployed rules were corrected without changing campus bounds, creator ownership checks, schema checks, or score ownership.

The failed metadata write's upload was cleaned up by the repository. On retry, the challenge saved successfully and appeared as "Photo 1 · easy". The latest APK was installed over the existing app without clearing player data. After restart the challenge remained available, and the actual uploaded photo visibly loaded on the guessing screen alongside the real campus map. Storage Files also showed the `photos` folder. No test image was added; this was the photo the user had already attempted to submit.

Only Firebase rules and documentation changed during Storage setup; Android build/model checks were already passing from the preceding error-message update. The real-device upload, metadata save, restart, and photo download checks exercise the deployed rule correction directly.

## Remaining integration checks

Second-device synchronization, cloud score persistence, complete rounds, result markers, test-ad display, offline behavior, invalid JPEG/oversize/other-owner write rejection, and outside-campus rule cases remain untested in this run. Release signing and Play Store distribution were not tested.

Scores are computed by the client; rules validate fields and player ownership but do not provide anti-cheat. Anonymous identity recovery, moderation, durable upload retries, and full accessibility/localization remain future work.

## Earlier photo-upload diagnosis (resolved)

A later upload attempt failed while starting the Storage upload session: HTTP 404, Storage code -13010 (`Object does not exist at location`). The Firebase console confirmed Spark and displayed the requirement to upgrade before initializing Storage. The app's configured bucket is `umdgeoguessr.firebasestorage.app`, but at that point Storage had not been provisioned. No billing or Storage access settings were changed during diagnosis.

The repository now translates missing object/bucket/project Storage errors into a clear message asking the app administrator to check Storage setup; other errors retain their diagnostic text. `assembleDebug` and `testDebugUnitTest` passed after this change, with all 15 model tests passing. The new message was not exercised through another emulator upload, and successful upload verification was pending at that point. The completed setup and successful retry are recorded above.
