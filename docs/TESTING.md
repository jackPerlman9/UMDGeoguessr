# Current validation — December 10, 2026

## Class-aligned Views migration

The existing project now uses AppCompatActivity, the Material3 DayNight NoActionBar theme, XML layouts with findViewById, AndroidX edge-to-edge insets, a version catalog, SupportMapFragment/OnMapReadyCallback, and the Activity Result photo picker. The four screens, MVC boundary, UMD design, real College Park map, Firebase services, and test advertisement remain. Presentation notes are in CLASS_ALIGNMENT.md.

## Build and automated checks

Using Android Studio's bundled JDK and the Medium Phone emulator (Android 16/API 36), the following command passed:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:connectedDebugAndroidTest :app:lintDebug
```

All 22 model tests and all 6 Android compatibility tests passed with zero failures, errors, or skips. The model tests cover scoring and rounds, validation, stale replies, retry IDs, duplicate in-flight actions, failed upload recovery, and observer changes. They use a fake repository. Android tests exercise earlier SharedPreferences values, the original round JSON format, corrupt snapshots, EXIF rotation/JPEG preparation, invalid images, and the source-size limit. Their preference names and image files are isolated from player data.

Lint reports 0 errors and 17 warnings. Remaining warnings concern optional KTX shortcuts, dependency update notices, platform ExifInterface, plurals, backup configuration, the monochrome launcher variant, and ad-status string construction. No blanket suppression or lint baseline was added. This is not a claim of zero warnings.

## Live emulator verification

Android Studio opened this checkout and completed Gradle sync successfully.

The existing nine-check smoke script passed: Firebase service selection, browser response, Hard difficulty listener, photo picker action, College Park label, configured Maps key, map-pin selection, local validation, and the Android document picker. The submission screenshot was visually checked for actual Google Maps roads/buildings and the custom pin; a map callback alone would not establish tile authorization.

A uniquely named temporary challenge, “Migration test 2026-12-10,” was uploaded through the Android document picker. The draft title survived rotation. Its checkerboard JPEG uploaded to Cloud Storage, metadata saved to Firestore, and the new Hard challenge appeared in the browser. Playing it loaded that photo, accepted a map guess, restored the selected pin after process restart, and saved a score. The results screen showed both markers and their connecting line, distance/points, a completed one-photo round, “Score saved,” and Google's visible test banner. Retrying reused the same score document.

With explicit owner approval, only that temporary challenge, its JPEG, and its single score were deleted in Firebase Console. Both original shared challenge records remained. No production rules or service configuration changed during this migration.

## Upgrade and saved-data verification

The application ID remains edu.umd.geoguessr; the existing debug signing certificate is retained. Maps credentials, google-services.json, and both Firebase rules files were checked against their before-migration hashes and remained byte-identical. Preference filenames/keys, round JSON fields, Firebase collection/field paths, and result IDs remain compatible.

The first connected-test run used the runner's default uninstall behavior, which reset the emulator's anonymous sign-in. This test-workflow issue was corrected with android.injected.androidTest.leaveApksInstalledAfterRun=true. A subsequent full test run retained the installed app and the original preferences/round. The pre-test emulator snapshot restored the original Firebase authentication data and Android keystore; a temporary on-device Firebase SDK probe confirmed that the original anonymous player ID was restored. That diagnostic probe was removed from the source. The updated APK was installed with -r, and original preferences and round were restored. Cloud user photos and existing scores were not migrated or deleted.

Local backups containing authentication material are kept outside the project and are excluded from Git and source archives. The non-sensitive validation summary is in docs/validation/class-migration.json. Earlier December 6 verification is archived separately.

## Remaining scope

Second-device synchronization, full offline/network-loss recovery, cloud-rule rejection matrices, older Android versions, release signing, and Play Store distribution were not verified during this migration. The live test completed a one-photo round; model tests cover larger rounds. The photo draft survives Activity recreation but is not a durable upload queue across process death. Client-computed scoring and anonymous accounts retain the prototype's original limitations.
