# Source file map

These files have already been created. Start changes in the controller, model, or view responsible for the behavior you want to add. Gradle-generated files are excluded.

## Project configuration

- `.gitattributes`
- `.gitignore`
- `README.md`
- `build.gradle.kts`
- `firebase.json`
- `gradle.properties`
- `gradlew`
- `gradlew.bat`
- `secrets.properties.example`
- `settings.gradle.kts`

## Shared application code

- `app/src/main/java/edu/umd/geoguessr/model/GameListener.kt`: Named model-change event contract.
- `app/src/main/java/edu/umd/geoguessr/model/ServiceListeners.kt`: Named service/image/submission result contracts.

- `app/src/main/java/edu/umd/geoguessr/GeoApplication.kt`: Creates the shared application model and image model.
- `app/src/main/java/edu/umd/geoguessr/controller/BaseActivity.kt`: Shared controller navigation, model access, and fixed system-bar insets.
- `app/src/main/java/edu/umd/geoguessr/controller/ChallengesActivity.kt`: Browser controller, difficulty listener, preferences, and round start/resume.
- `app/src/main/java/edu/umd/geoguessr/controller/GuessActivity.kt`: Guess controller, photo loading, progress, map selection, and guess action.
- `app/src/main/java/edu/umd/geoguessr/controller/ResultsActivity.kt`: Result controller, shared data, score retry, next challenge, and ad lifecycle.
- `app/src/main/java/edu/umd/geoguessr/controller/SubmitActivity.kt`: Submission controller, document selection, draft input, and upload action.
- `app/src/main/java/edu/umd/geoguessr/model/GameModel.kt`: Application state, validation, events, repository orchestration, and persistence calls.
- `app/src/main/java/edu/umd/geoguessr/model/GameTypes.kt`: Immutable game data, geographic bounds, scoring, and model interfaces.
- `app/src/main/java/edu/umd/geoguessr/model/LocalStores.kt`: SharedPreferences settings and explicit JSON round snapshots.
- `app/src/main/java/edu/umd/geoguessr/model/PhotoModel.kt`: Background image I/O, bounded reads, resizing, EXIF orientation, and JPEG encoding.
- `app/src/main/java/edu/umd/geoguessr/platform/MapPanel.kt`: Shared Google Maps SDK view centered on University of Maryland, College Park; used by guessing, results, and submission.

## XML views and visual resources

- `app/src/main/res/drawable/ic_map_pin.xml`
- `app/src/main/res/layout/activity_challenges.xml`
- `app/src/main/res/layout/activity_guess.xml`
- `app/src/main/res/layout/activity_results.xml`
- `app/src/main/res/layout/activity_submit.xml`
- `app/src/main/res/mipmap-anydpi/ic_launcher.xml`
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- `app/src/main/res/mipmap-anydpi-v33/ic_launcher.xml`
- `app/src/main/res/values/colors.xml`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values/styles.xml`
- `app/src/main/res/values-night/styles.xml`
- `app/src/main/res/layout/view_campus_map.xml`

## Firebase and advertising services

- `app/src/main/java/edu/umd/geoguessr/platform/AdPanel.kt`: Google test banner and lifecycle.
- `app/src/main/java/edu/umd/geoguessr/platform/FirebaseRepository.kt`: Anonymous auth, Firestore listeners and score reads/writes, Storage uploads.
- `app/src/main/java/edu/umd/geoguessr/platform/ServiceFactory.kt`: Firebase configuration and repository creation.

- `app/src/main/java/edu/umd/geoguessr/platform/MapTouchFrameLayout.kt`: Lets the map receive drag gestures inside the scrolling screen.

- `app/src/main/res/raw/guess_sound.wav`: Original short sound loaded by SoundPool.

## Tests

- `app/src/androidTest/java/edu/umd/geoguessr/model/GameModelTest.kt`: Twenty-three on-device model regression scenarios, including retries and stale asynchronous replies.

- `app/src/androidTest/java/edu/umd/geoguessr/model/CompatibilityTest.kt`: Isolated device tests for earlier preferences/JSON and photo import.

## Firebase rules

- `firebase/firestore.indexes.json`
- `firebase/firestore.rules`
- `firebase/storage.rules`

## Other supplied files

- `app/src/main/AndroidManifest.xml`: application and four Activity declarations.
- `gradle/libs.versions.toml`: Dependency and plugin aliases, as in the class Gradle examples.
- `docs/CLASS_ALIGNMENT.md`: Presentation walkthrough and class comparison.
- `docs/TEAM_SETUP.md`: Partner setup and Maps certificate authorization.
- `app/build.gradle.kts`: Android module, debug/release builds, resources, and dependencies.
- `gradle/wrapper/`: wrapper JAR and pinned Gradle distribution settings.
- `docs/archive/UMDGeoguessr_Setup_Guide.docx`: original architecture guide; build instructions are historical.
- `docs/MAPS_SETUP.md`: Google Maps key setup for the single app package.
- `docs/TESTING.md` and `docs/validation/`: validation scope, results, and raw model-test records.
- `docs/GROUP_CONTRIBUTIONS.txt`: fill in actual group-member contributions.
- `tools/app_smoke_test.py`: emulator checks without uploading photos or scores.

- `docs/COURSE_SLIDE_ALIGNMENT.md`: Course API decisions, explicit extensions, and deck inventory.

## Planned group additions

Firebase Storage is configured. Upload more campus photos. Add future model behavior in GameModel or a new model service, add or adjust XML layouts for views, and register the corresponding controller events. Add domain tests for new game rules and device checks for Android integrations.

- `docs/SYNTAX_REVIEW.md`: Explicit getters, removed shorthand, and remaining course/API syntax inventory.
