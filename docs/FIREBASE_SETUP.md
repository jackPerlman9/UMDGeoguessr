# Firebase setup for UMD Geoguessr

Updated December 6, 2026. This is the current Firebase setup guide for the single Firebase app. The older Word guide is archived.

## What Firebase does

Firebase is the shared backend for the live app. When one student submits a campus photo, other phones can load it as a challenge.

- Cloud Storage holds the JPEG photo files.
- Cloud Firestore holds challenge titles, photo URLs, campus coordinates, difficulty, and each player's scores.
- Firebase Authentication gives each installation an anonymous player ID automatically. Players do not need to type a username or password. The rules use that ID to restrict score access to the owner. Clearing app data can lose that anonymous identity and its score history.

Google Maps is a separate service. Firebase does not display the map. Difficulty, sound, and the current round are saved locally on the phone.

## Completed for your project

- Firebase project ID: `umdgeoguessr`.
- The supported Android package is `edu.umd.geoguessr`. The earlier demo registration may remain in Firebase, but the project no longer builds a demo app.
- `app/google-services.json` includes the supported Android client. The Google services Gradle plugin is installed, and the live service factory uses its generated configuration automatically. No manual copying of Firebase keys into properties is needed.
- Anonymous sign-in is enabled. Automatic deletion of anonymous accounts remains disabled.
- The default standard-edition Firestore database was created in `us-east1` (South Carolina), initially in production mode.
- The contents of `firebase/firestore.rules` were published successfully. Authenticated players can read shared challenges and create valid challenge records; players can read/write only their own valid scores. Other client access is denied.
- The owner enabled Blaze. The default bucket `umdgeoguessr.firebasestorage.app` is now created in `us-east1`, matching the app configuration.
- The contents of `firebase/storage.rules` were published with the owner's approval. Signed-in players can read shared photos; JPEG uploads up to 5 MiB and cleanup deletes are limited to the player's own folder.
- Firestore campus validation now correctly calls `latitude()` and `longitude()` on rule geopoints; valid campus submissions are accepted while the same campus bounds remain enforced.

## Verified photo upload

The photo already selected in the emulator, titled "Aephi", was retried successfully. Its JPEG uploaded to Storage, its challenge document was saved in Firestore, and it appeared as **Photo 1 · easy**. After installing the latest app build without clearing data and restarting, the challenge still appeared and the uploaded image displayed on the guessing screen.

The console's Storage Files tab also contains the `photos` folder. Rules Playground denied an unsigned read and allowed a signed-in read. The initial metadata write exposed an incorrect coordinate accessor in the original Firestore rules; that was corrected and published before the successful retry. Failed-attempt cleanup removed the image from the rejected attempt.

## Submit another campus photo

1. Run the **app** configuration with the **debug** build in Android Studio.
2. On the home screen choose the photo's difficulty, then tap **Submit a campus photo**.
3. Enter a title and use **Choose photo**. To copy a Mac image into the emulator, drag it onto the emulator screen, then select it from Downloads in the file picker.
4. Tap the actual photo location on the UMD College Park map, then tap **Submit photo**.
5. Return to the same difficulty. The new challenge appears automatically; use Refresh challenges if needed.
6. Play it and check `players/{playerId}/scores/{resultId}` in Firestore for score persistence. Score writes were verified during the December 10 migration test; second-device synchronization still needs verification.

## View the saved data

- [Storage → Files](https://console.firebase.google.com/project/umdgeoguessr/storage/umdgeoguessr.firebasestorage.app/files): `photos/{playerId}/{challengeId}.jpg`.
- [Firestore → Data](https://console.firebase.google.com/project/umdgeoguessr/firestore/databases/-default-/data): `challenges/{challengeId}` for title, photo URL, campus coordinates, difficulty, creator ID, and creation timestamp.
- Authentication → Users: anonymous player identities.

The app imports selected images as JPEGs before upload. Source files above 20 MiB and encoded JPEGs above 5 MiB are rejected. Clearing app data can lose the anonymous identity and its score history; updating the existing install preserves it.

## If uploads fail again

- **Object does not exist / photo storage could not be found:** confirm the default bucket exists and matches `project_info.storage_bucket` in `app/google-services.json`. That field alone does not create a bucket. The original missing-bucket failure was resolved by enabling Blaze and creating Storage.
- **Storage permission denied:** compare deployed Storage rules with `firebase/storage.rules` and confirm Anonymous Authentication remains enabled.
- **Firestore permission denied after upload:** compare deployed Firestore rules with `firebase/firestore.rules`, including the `latitude()` and `longitude()` calls. The repository deletes the uploaded file if saving challenge metadata fails, and keeps the photo draft for retry.

For the debug build, the Maps API key must authorize package `edu.umd.geoguessr` with your debug SHA-1. The key was previously restricted to the retired demo package; its Android restriction was corrected to `edu.umd.geoguessr` on December 6, 2026. See [MAPS_SETUP.md](MAPS_SETUP.md).

## How the pieces connect

The activities send user actions to `GameModel`. The model calls the live `FirebaseRepository`; the repository signs in anonymously, listens to Firestore challenge changes, uploads images to Storage, and writes challenge metadata and scores to Firestore. Activities do not call Firebase directly.

Photo files are stored under `photos/{playerId}/{challengeId}.jpg`. Challenges are documents at `challenges/{challengeId}`. Scores are documents at `players/{playerId}/scores/{resultId}`. Firestore collections appear on the first document write, so an empty console after initial setup is expected.

This starter computes scores on the device. The rules validate fields and ownership but do not prevent a modified client from inventing a score. It is suitable for the course prototype; public competitive use needs server-side score verification.

Do not commit filled local configuration files or put service-account/Admin SDK credentials into the Android app. The Firebase project and the Google Maps Cloud project can be separate; do not replace the working Maps key with the Firebase configuration key.

## Official references

- [Add Firebase to Android](https://firebase.google.com/docs/android/setup)
- [Anonymous Authentication on Android](https://firebase.google.com/docs/auth/android/anonymous-auth)
- [Cloud Storage setup and billing requirement](https://firebase.google.com/docs/storage/android/start)
