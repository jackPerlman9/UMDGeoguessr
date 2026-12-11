# Explaining the class-aligned project

Test source/scripts and saved verification reports were removed at the group's request. Any validation discussion below describes checks performed before that cleanup; those test/report paths are no longer included in this project.

Updated December 10, 2026. Difficulty now uses integer constants, and custom result interfaces use named implementation classes. The app keeps its original package (`edu.umd.geoguessr`), Firebase project, user identities, collection paths, and saved-round format.

For the newer slide-by-slide API review, changes, and explicit scope extensions, see [COURSE_SLIDE_ALIGNMENT.md](COURSE_SLIDE_ALIGNMENT.md).

Locations now use Google Maps `LatLng`, distance uses Android `Location.distanceTo`, and short sound feedback uses `SoundPool`, following the Maps, GPS, and Graphics slides.

## How it matches the class examples

The activities extend `BaseActivity`, which now extends `AppCompatActivity`. Each screen calls `setContentView`, initializes named controls using `findViewById`, attaches listeners, and updates the view in a named `updateView` method. This is the same controller organization used by Tip Calculator and Mortgage.

The XML theme is `Theme.Material3.DayNight.NoActionBar`, matching the later class examples. UMD red and gold remain the app's colors. XML attributes and string resource names are expanded and descriptive. `gradle/libs.versions.toml` lists dependency and plugin versions, and Gradle accesses them using `libs` aliases. There is still only one app with debug and release build types.

Maps uses `SupportMapFragment` and `OnMapReadyCallback`, as in GoogleMapsV1 and UberPassenger. `MapPanel` shares marker and camera code across the guessing, results, and submission screens. The fragment manages map lifecycle and saved camera state. `MapTouchFrameLayout` prevents a map drag from scrolling its containing page; it does not implement a fake map.

The photo picker uses an `ActivityResultLauncher` with `ActivityResultContracts.OpenDocument`, following the launcher/callback pattern in the Permissions example. The title's `TitleHandler` is a named `TextWatcher`, like Tip Calculator V4. Difficulty uses a named `SeekBar.OnSeekBarChangeListener`.

## Suggested presentation walkthrough

Start with `ChallengesActivity`. Its `initializeViews` finds controls, `initializeListeners` connects user actions, and `updateView` displays model state. `DifficultyHandler` asks the model to change difficulty. `updateChallengeButtons` creates buttons from loaded challenges, similar to TicTacToe's generated board buttons.

Next show `GuessActivity.selectLocation` and `submitGuess`. The controller accepts a Google Maps LatLng and asks `GameModel` to score it. The model's `submitGuess` has explicit steps: get the current challenge and guess, compute distance, calculate points, append a result, save the round, and request a cloud score write.

Then show `ResultsActivity.updateView`. It reads the same round and challenge from the model, displays distance and total points, and asks the shared map adapter to show both pins. The ad wrapper follows BannerAdvertisingV4's `AdView`, `AdRequest`, and pause/resume/destroy pattern, with Google's test IDs.

Finally show photo submission. `PhotoSelectionHandler` receives the selected document. `PhotoModel` reads and prepares it off the UI thread. The player chooses a map location, and `GameModel.submitPhoto` validates the draft before asking `FirebaseRepository` to upload it.

## What each model file does

- `GameTypes.kt`: Data containers, difficulty names, campus bounds, scoring, and the small service contracts.
- `GameModel.kt`: Game actions, current round, draft validation, model listeners, and calls to persistence/services.
- `LocalStores.kt`: SharedPreferences and JSON reads/writes. This combines the preferences concept from Mortgage V3 with JSON from the Server examples.
- `PhotoModel.kt`: Bounded image reads, resizing, orientation correction, and JPEG preparation. Named Thread subclasses run slow work in the background; named Runnable classes deliver the result through a main-thread Handler, following the same principle as ServerTask's `runOnUiThread`.

## Explain the extra concepts plainly

A **data class** is a container for related values. For example, a `Challenge` holds an ID, title, photo URL, location, and difficulty. Kotlin supplies equality for these containers. The app explicitly calls the RoundState constructor to build the next snapshot; it no longer uses copy().

A **model listener** is an object implementing `GameListener`. Each Activity has a named `GameHandler` whose `onGameChanged` method calls `updateView`. Activities create their handler once, register it using `addGameListener` in `onStart`, and remove it in `onStop`. This resembles a class event listener: an event happens, then the registered handler runs. The extra layer is needed because a Firebase reply can arrive after the original button click.

A **repository** is the model's Firebase adapter. `GameModel` calls its simple operations without knowing SDK details. Tests can supply an in-memory replacement. Keeping this adapter behind the model supports the project's requirement that application-data access go through the model.

`GeoApplication` creates one shared model for the process. This serves the same purpose as Mortgage's shared model, but avoids tying it to a particular Activity. Kotlin Basics slide 49 explicitly teaches data classes, and interfaces are also taught. The exact repository organization and immutable round copies remain app-specific design choices that protect shared state and testability.

## Firebase remains an intentional extension

Class uses Realtime Database. This working app retains Firestore for challenge details and scores, Cloud Storage for JPEG files, and Anonymous Authentication for player IDs. Changing Android templates does not require moving data to another database.

In `FirebaseRepository`, `uploadPhoto` uploads the JPEG and retrieves its URL. `saveChallenge` saves title, URL, location, difficulty, creator, and server timestamp. If saving metadata fails, the adapter deletes that new image and leaves the draft available for retry. `saveScore` reuses the result ID when retrying, preventing duplicate score documents for one result.

Published rules, Firebase configuration, Maps credentials, preference file/key names, and JSON field names were preserved. The app never needs a service-account credential.

## Behaviors worth mentioning during questions

The browse version counter ignores late replies for an earlier difficulty. The upload flag prevents double submission. A set of in-flight score IDs prevents duplicate pending score writes. A round contains up to five distinct photos; if fewer are available, it contains fewer. A selected pin and completed results persist through process restart using the saved JSON snapshot.

The photo draft survives Activity rotation in the shared model; it is still not a durable upload queue and does not survive process death. Scores are computed on the client, so the course prototype does not provide server-side anti-cheat.

## Files to open during the presentation

1. `controller/ChallengesActivity.kt`: familiar views and listeners.
2. `controller/GuessActivity.kt` and `model/GameModel.kt`: input, model update, view update.
3. `model/GameTypes.kt`: explain Android distanceTo and the game points rule.
4. `controller/ResultsActivity.kt`: shared data across screens and advertising.
5. `controller/SubmitActivity.kt`, `model/PhotoModel.kt`, and `platform/FirebaseRepository.kt`: photo submission.
6. `model/LocalStores.kt`: local persistence and restore.

SeekBar and ProgressBar remain the two components your group identified as new to class. SeekBar selects difficulty, and ProgressBar displays completed guesses.

The course comparison was based on the provided export, including its intermediate versions. The app uses features beyond those examples where required for shared photos and reliable state.

Getter syntax now follows Mortgage: getDifficulty(), getSound(), getRound(), getCurrent(), isComplete(), and getTotalPoints(). State fields are private, and ordinary methods expose reads. See SYNTAX_REVIEW.md for the complete construct checklist.
