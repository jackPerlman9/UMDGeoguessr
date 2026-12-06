# Validation record

## Firebase connection update — December 6, 2026

The live service factory now uses the Google services plugin's configuration from `app/google-services.json`, with the original manual properties retained as a fallback. `assembleLiveDebug`, `assembleDemoDebug`, and `testLiveDebugUnitTest` passed; all 15 live model tests passed with no failures, errors, or skips.

Anonymous sign-in was enabled and a standard default Firestore database was created in `us-east1`. The local `firebase/firestore.rules` contents were accepted and published by the Firebase console. The live APK was installed on the emulator and displayed `LIVE SERVICES · Student photos from Firebase` and `No challenges at this difficulty. Submit the first photo.` without a configuration or permission error. Cloud Storage is not provisioned because it requires the project owner's billing upgrade. Photo uploads, cross-device synchronization, score writes, and denied-access rule scenarios remain unverified. See `FIREBASE_SETUP.md` for current setup status; the older record below describes earlier runs.

Validated locally on December 5, 2026 using Android Studio's bundled JDK and the connected Android emulator.

## Build checks

`assembleDemoDebug` and `assembleLiveDebug` completed successfully with the shared Google Maps SDK. Both debug APKs were generated. Release signing and distribution were not tested.

## Unit tests

- testDemoDebugUnitTest: 15 passed, 0 failures, 0 errors, 0 skipped.
- testLiveDebugUnitTest: 15 passed, 0 failures, 0 errors, 0 skipped.

These are the same 15 model scenarios compiled and run for each variant. They test scoring, bounds, state transitions, persistence through the store interface, stale-listener protection, validation, and score-retry identity. They use a fake repository and do not authenticate against Firebase. Raw JUnit records are in validation/.

## Android lint

Both lint tasks completed with abortOnError enabled.

- lint-results-demoDebug: 39 warning. Categories: ExifInterface (2), AndroidGradlePluginVersion (1), DataExtractionRules (1), UnusedResources (13), MonochromeLauncherIcon (1), Autofill (1), SetTextI18n (20).
- lint-results-liveDebug: 28 warning. Categories: ExifInterface (2), AndroidGradlePluginVersion (1), DataExtractionRules (1), UnusedResources (1), Autofill (1), SetTextI18n (22).

The remaining diagnostics are warnings, including English-only dynamic labels, platform EXIF usage, optional autofill/backup metadata, pinned-toolchain update suggestions, variant-specific unused resources, and accessibility suggestions for map touch input. The app is a course starter; complete an accessibility and localization review before public release. No lint baseline or global suppression was added.

## Emulator checks

- PASS: Challenge browser displays local demo label
- PASS: SeekBar listener filters to hard challenges
- PASS: Difficulty persists across process restart
- PASS: Sound preference persists across process restart
- PASS: Guess is disabled before selecting a pin
- PASS: College Park campus is explicitly named
- PASS: Missing Maps key shows setup instructions
- PASS: Setup panel cannot place a fake guess
- PASS: Photo submission also uses the shared map setup panel
- PASS: Incomplete photo submission shows validation
- NOT RUN: Google map tiles, tap selection, result markers, and complete rounds require a configured Maps SDK for Android key.

The current UI test exercises the actual demo APK using adb. Since no Maps API key has been provided, it verifies College Park labeling, configuration guidance, saved preferences, validation, and that the missing-key panel cannot place a fake guess. The earlier grid-based gameplay results do not verify this new map implementation.

To repeat the test, install the demoDebug APK, connect a running emulator, then run `python3 tools/demo_smoke_test.py`. Set ANDROID_SERIAL or ADB if needed. Test output goes to build/ui-smoke/. The test changes difficulty and sound preferences and creates a new round in the demo install.

## Service checks requiring your project

- Configure Anonymous Authentication, Firestore, Storage, and the Maps SDK key.
- Publish and test Firebase rules. Rule syntax and authorization have not been exercised against a Firebase emulator or deployed project.
- Submit a real campus photo and verify it is read on a second install. Confirm live difficulty filtering and listener updates.
- Verify persistent score writes, personal-best reads, and same-ID score retry after a simulated failure.
- Verify real Google Maps tiles, pin selection, and both result markers using a restricted API key.
- Verify a visible Google Test Ad on the results screen, including a network failure case.
- Test portrait/landscape, a second screen size, large fonts, document selection, an empty difficulty, and slow/offline networking with the live services configured.

## Known starter limits

- Demo uploaded challenge metadata and personal-best history are in memory; they reset with the app process. Preferences and round snapshots persist locally.
- The unfinished photo draft survives rotation but not process death. Source images larger than 20 MiB and imported JPEGs larger than 5 MiB are rejected.
- The latest failed score can be retried. There is no persistent retry queue for older failed scores or an upload-resume feature.
- Challenges are limited to 100 per difficulty in the browser. The list is a simple scrolling view intended for a small class demo.
- Scores are client computed. Rules validate fields and user ownership; they do not prevent a modified client from reporting arbitrary points in the allowed range.
- Anonymous accounts are tied to the app installation. Clearing data or reinstalling can create a new UID.
- The actual-location data is available to the client. Moderation, anti-cheat, identity recovery, and alternative accessible map input are future product work.

## Additional runtime checks

- Live build shows a Firebase configuration message without crashing
- Live submission shows a missing Maps API key explanation without crashing
