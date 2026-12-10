# Integer difficulty and ordinary interfaces — current validation

All **34 Android device tests** pass with zero failures/errors/skips: 23 model scenarios and 11 compatibility scenarios. The new checks verify all three existing stored difficulty strings round-trip through integer constants and invalid values cannot overwrite player preferences. The application build and lint pass; lint has zero errors and 17 warnings.

The enum and Kotlin fun-interface declarations were removed from application and device-test source. Named result and cancellation handlers retain the existing stale-reply, retry, upload, and listener lifecycle checks. Current evidence is validation/constants-handler-tests.xml. All nine read-only live smoke checks passed, exercising Firebase browsing, slider selection, campus map selection, local validation, and document-picker navigation without cloud writes. No Firebase configuration, rules, or stored records were changed by this refactor.

The prior validation records follow for history.

# Getter and syntax follow-up

The getter/constructor/null-guard refactor builds successfully and passes all 32 Android tests with zero failures/errors/skips. Lint reports zero errors and 17 warnings. All nine live read-only smoke checks also passed after the refactor. Current JUnit evidence is validation/getter-tests.xml. This is an API/source refactor; the previous records below retain broader validation history.

# Current validation — named listener follow-up

The explicit class-handler refactor passes **32 Android device tests** (23 model scenarios plus 9 compatibility scenarios), with zero failures/errors/skips. Nine live read-only emulator smoke checks also passed. The build and lint passed; the detailed prior API-change record follows below. No Firebase writes or rules/configuration changes were made during these checks.

New regression coverage verifies that registering a handler twice does not duplicate subsequent notifications and that a handler can unregister during a notification. Existing tests also exercise the renamed result-listener contracts, named photo Thread/Runnable tasks, retry behavior, and persisted state.

## Previous validation — course slide alignment

December 10, 2026. Previous migration and live-upload evidence is archived in TESTING_2026-12-10_MIGRATION.md. The current source uses Google Maps LatLng, Android Location.distanceTo, and SoundPool; COURSE_SLIDE_ALIGNMENT.md records the course references and remaining extensions.

## Build and real Android API tests

```sh
./gradlew :app:assembleDebug :app:connectedDebugAndroidTest :app:lintDebug
```

This passed on Medium Phone, Android 16/API 36 using Android Studio's bundled JDK. All **31 tests** passed, with zero failures, errors, or skips: 22 model regression scenarios plus 9 persistence/image/distance/sound scenarios. The model suite is now under androidTest, since its LatLng and Location objects must execute against actual Android APIs. The old return-default-values test setting was removed; no JVM model-test pass is claimed for this change.

The suite retains scoring/round bounds, stale-reply guards, upload/score retries, duplicate request prevention, failed-draft recovery, original preference values, the hand-written legacy round JSON format, original result IDs/selected pin, corrupt-state handling, EXIF orientation, main-thread photo callbacks, and file-size/error checks. New tests verify a known WGS84 distance, a short campus distance, rejection of invalid stored latitude before LatLng normalization, and successful loading/playback of the bundled WAV with SoundPool. The SoundPool test uses zero playback volume and checks the returned stream ID; it is not an audible speaker-quality test.

The device tests use fake repositories or isolated preferences and temporary files. They do not create, update, or delete shared Firebase records. Gradle's retained-install setting preserves the installed app during connected tests.

Lint reports **0 errors and 17 warnings**. No suppression or baseline was added. Existing warnings concern SDK convenience alternatives, dependency notices, plural resources, backup/icon configuration, platform EXIF, and ad-status text.

## Live read-only smoke check

All nine existing emulator checks passed: Firebase mode, challenge browser response, Hard difficulty selection, available photo action, College Park label, configured Maps key, map tap/pin selection, local submission validation, and the Android document picker. The script restored the previous difficulty. Its screenshot was inspected for real map tiles and the custom pin.

This run did not upload a new photo, write a cloud score, or alter Firebase rules/configuration. The previous migration report records the successful real upload, photo download, score retry, round completion, and visible Google test ad. The current legacy JSON tests verify the coordinate refactor retains stored meters/points instead of recalculating them. Future guesses use Android's WGS84 distance and may score slightly differently from the former spherical distance.

## Evidence and limits

Sanitized JUnit results are saved as validation/course-device-tests.xml and a summary as validation/course-alignment.json. Filled local configuration, Android authentication state, and original preference backups are excluded from source archives and Git.

Second-device synchronization, Firebase product migration, cloud-rule rejection matrices, poor-network/offline recovery, older Android releases, release signing, and store distribution were not verified in this change. Firestore, Storage, and Anonymous Authentication remain the existing services; changing database products is a separate migration decision.
