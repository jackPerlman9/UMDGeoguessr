# Implementation review against the supplied course slides

Test source/scripts and saved verification reports were removed at the group's request. Any validation discussion below describes checks performed before that cleanup; those test/report paths are no longer included in this project.

## Review scope

The supplied presentation text was extracted/indexed across every deck listed below, including the two legacy PPT files converted locally for reading. Architecture and API content relevant to the existing app was compared with the current Kotlin, layouts, configuration, and earlier class examples. This is a code/API review, not an exhaustive visual inspection of every screenshot or an instructor approval of project scope. The course decks and extracted text are not included in the repository.

## Changes made

- **Google Maps, slides 14 and 26:** use `com.google.android.gms.maps.model.LatLng` directly for campus coordinates, draft locations, guesses, challenge answers, and saved-round reconstruction. The custom model `GeoPoint` class and map conversion method were removed. Firestore's own SDK `GeoPoint` remains at the database boundary to preserve the existing records; it is not our former custom class.
- **GPS, slide 21:** use `android.location.Location.distanceTo` for meters instead of a custom Haversine implementation. This compares supplied points; it neither accesses device GPS nor needs a location permission. Android uses WGS84 distance, so future scores can differ slightly from the previous spherical calculation. Existing saved results retain their recorded meters/points and IDs.
- **Graphics and Animation, slides 110–113:** use `SoundPool.Builder`, a small original WAV resource, `load`, and `play` for guess feedback. Wait for asynchronous loading and release the pool after playback, even though guessing immediately closes its Activity.
- **Validation and testing:** validate JSON coordinates before `LatLng` can normalize them. Move the 22 model regression scenarios into Android device tests so they use real `LatLng` and `Location` behavior. Remove the option that silently supplied default Android SDK return values to local tests. Add distance, invalid-snapshot, and SoundPool checks.

## Patterns already consistent with the course

Tip Calculator slides 3 onward establish MVC: controllers accept input, ask the model to change/calculate, and display results. The four XML/Activity screens retain that flow. Named `initializeViews`, event handlers, and `updateView` methods keep the presentation path explicit.

Kotlin Basics slide 49 explicitly introduces data classes. `Challenge`, `GuessResult`, and `RoundState` therefore remain appropriate containers for this game's data. Kotlin Basics also teaches primary constructors, interfaces, inheritance, nullability, exceptions, and inner classes. Tic Tac Toe slide 46 teaches single-method listener lambdas, and its final version separates reusable View logic from the model. Our lambda listeners and shared map view helper use these concepts.

Mortgage slides 42 onward discuss shared models, including a singleton alternative; slide 53 calls for `updateView` when the screen starts. `GeoApplication` uses the standard Android Application lifecycle to create the shared model before any screen, including recreation after process death. This initialization location extends the demonstrated shared-model concept; it is not literally Mortgage's Activity companion object.

Mortgage slides 102 onward teach SharedPreferences; the Server JSON deck teaches JSONObject/JSONArray. Both remain the actual persistence tools. Existing preference filenames, keys, JSON field names, and result IDs are preserved for installed-player compatibility.

Google Maps retains SupportMapFragment, getMapAsync, OnMapReadyCallback, GoogleMap, CameraUpdateFactory, LatLng, and MarkerOptions. The map helper keeps this repeated view code in one place. Touches/Graphics support custom Views and touch dispatch; the map touch container keeps drags from scrolling the page.

Permissions/Camera use ActivityResultLauncher, contracts, callbacks, Uri, Bitmap, and ImageView. Our OpenDocument contract selects an existing photo through that same framework. The app does not capture the camera or read device GPS, so it does not add unrelated camera/location permissions.

Threads/Server Tasks require background network work and UI-thread view updates. PhotoModel now uses named PhotoLoadTask/PhotoImportTask Thread subclasses and PhotoResult/ImportResult Runnable classes, following ServerTask and UIThread. Handler posting is supporting SDK usage beyond the example's Activity.runOnUiThread; they avoid retaining an Activity across an image import.

Banner Advertising slides 67 onward specify AdView pause/resume/destroy ordering. ResultsActivity already follows it and uses official Google test IDs. XML styles, colors, resource strings, findViewById, Intents, Toast, and lifecycle methods continue the earlier examples. Bindings is an optional alternative in the slides, so findViewById remains valid.

## Explicit app-specific extensions

The course does not supply a campus-photo game, round model, points rule, or upload pipeline. Those domain classes/calculations must be implemented by the group. The exponential points rule remains our game rule, while geographic distance is delegated to Android.

The repository/store interfaces and named model event listeners organize that domain code using interfaces and functions taught in class. Their exact architecture, cancellation/version guards, immutable round copies, and retry guards are application design choices, not named frameworks copied from the slides. They protect stale replies, shared screens, and existing data; removing them solely to reduce line count would lose behavior.

Firestore, Cloud Storage, Anonymous Authentication, JPEG compression, EXIF correction, size limits, and upload cleanup extend the small Realtime Database classroom example. Firestore remains configured while the group considers whether to migrate. Realtime Database can store titles, coordinates, photo URLs, and scores; actual photos should continue in Cloud Storage. Switching database products would require record migration, different listeners/queries, new rules, and verification for both installs. No database migration or rules publication was done in this review.

SeekBar and ProgressBar remain intentionally new-to-class controls identified for the project rubric. Course alignment cannot honestly mean using only APIs already shown while also satisfying the requirement to demonstrate new components. Edge-to-edge insets, image safety limits, and lifecycle cleanup remain standard Android support code, with comments explaining them.

## Validation

Build, lint, the 22 on-device model scenarios, and 9 Android compatibility/integration scenarios passed (31 tests, no failures/errors/skips). The device tests use fake repositories or isolated preferences/files and do not write shared Firebase data. Lint reports zero errors and 17 warnings. Read-only emulator smoke checks verify the live challenge browser, difficulty selection, campus map pin, local validation, and Android photo picker. See TESTING.md for current evidence and limits.

## Supplied deck inventory

- `app 10: Advertising/9A-BannerAdvertising.pptx`: 73 slides.
- `app 10: Advertising/9B-InterstitialAds.pptx`: 29 slides.
- `app 11: Google Maps/10A-GoogleMaps.pptx`: 57 slides.
- `app 11: Google Maps/10B-MiniUber.pptx`: 43 slides.
- `app 11: Google Maps/10C_GPS.ppt`: 24 slides.
- `app 12: Permissions, Camera/14-AskingForAPermission.pptx`: 43 slides.
- `app 12: Permissions, Camera/15-UsingTheCamera1.pptx`: 27 slides.
- `app 12: Permissions, Camera/16 - AskingForSeveralPermissions.pptx`: 31 slides.
- `app 12: Permissions, Camera/18 - UsingTheCamera2.pptx`: 50 slides.
- `app 13: Email/19 - Email.pptx`: 14 slides.
- `app 1: Intro, Hello Android app/0-CMSC436Overview.pptx`: 19 slides.
- `app 1: Intro, Hello Android app/1-HelloAndroid.pptx`: 103 slides.
- `app 2: Kotlin, Tip Calculator/2A-KotlinBasics.pptx`: 54 slides.
- `app 2: Kotlin, Tip Calculator/2B-TipCalculator.pptx`: 108 slides.
- `app 2: Kotlin, Tip Calculator/Bindings.pptx`: 9 slides.
- `app 3: Tic Tac Toe/3-TicTacToe.pptx`: 121 slides.
- `app 4: Mortgage/4-Mortgage.pptx`: 128 slides.
- `app 4: Mortgage/Bindings.pptx`: 9 slides.
- `app 4: Mortgage/Toast.pptx`: 6 slides.
- `app 4: Mortgage/WebView.pptx`: 6 slides.
- `app 5: Touches and Gestures/5-Touches.pptx`: 72 slides.
- `app 6: Duck Hunting/6-GraphicsAndAnimation.pptx`: 120 slides.
- `app 7: Server Tasks/7C_UsingAThreadToAccessTheServer.pptx`: 44 slides.
- `app 7: Server Tasks/8A_Threads.pptx`: 25 slides.
- `app 7: Server Tasks/8B_UIThread.pptx`: 5 slides.
- `app 7: Server Tasks/8D_JSON.pptx`: 13 slides.
- `app 9: Firebase/8-Firebase.ppt`: 36 slides.

## Follow-up: explicit listener and organization review

The function-valued observer collection was replaced with `ArrayList<GameListener>`. `GameHandler.onGameChanged` is the named event method, with explicit registration/removal and duplicate prevention. The snapshot list protects notification when a handler unregisters itself. These are game-specific names applying Tic Tac Toe's three-step event pattern (slides 38–45), rather than a claim that the course supplied a GameListener API.

Every screen now declares ButtonHandler; challenge buttons use ChallengeHandler to retain their challenge ID. SoundHandler implements CompoundButton.OnCheckedChangeListener. Guess/submission MapHandler implements GoogleMap.OnMapClickListener; MapPanel's PoiHandler forwards building-label taps through that SDK listener. PhotoHandler and SubmissionHandler implement named result contracts. PhotoSelectionHandler, TitleHandler, DifficultyHandler, and BannerHandler retain the corresponding Android listener interfaces.

The former app callback declarations such as `(Bitmap?) -> Unit` and `(String?) -> Unit` now have named contracts in ServiceListeners.kt. The custom result contracts now use ordinary interfaces and named implementation classes; no Kotlin fun interface declarations remain. The controllers instantiate named handlers rather than using that shortcut for photo/submission results. Remaining SDK lambdas are listener implementations, not a second observer framework.

PhotoModel uses named Thread/Runnable classes following ServerTask and UIThread. Round selection, duplicate challenge validation, and pending score tracking use explicit loops/ArrayList. Named SDK callbacks and straight-line model actions retain stale-reply, retry-ID, and saved-round behavior.

### Source review coverage

- GeoApplication/BaseActivity: shared model startup, Intent navigation, AppCompat lifecycle, edge-to-edge insets. Application-owned initialization and WindowInsets remain documented Android support beyond the literal Mortgage example.
- ChallengesActivity: findViewById, initializeViews/initializeListeners/updateView, ButtonHandler/ChallengeHandler, SoundHandler, DifficultyHandler, GameHandler.
- GuessActivity: ButtonHandler, MapHandler, PhotoHandler, GameHandler, progress rendering, SoundPool and lifecycle guards.
- ResultsActivity: ButtonHandler, PhotoHandler, GameHandler, shared result rendering, banner lifecycle.
- SubmitActivity: ButtonHandler, MapHandler, PhotoHandler, SubmissionHandler, PhotoSelectionHandler, TitleHandler, GameHandler.
- GameModel/GameListener: named registration/notification, explicit round selection, validation, model state, retry/stale-reply protection.
- GameTypes/ServiceListeners: taught classes/interfaces/data containers and named operation results; game domain rules remain application code.
- LocalStores: SharedPreferences and JSONObject/JSONArray; stable existing field names retained.
- PhotoModel: named background tasks/UI delivery; streams, bitmap processing, JPEG/EXIF and size guards. EXIF and upload preparation remain required extensions.
- FirebaseRepository/ServiceFactory: SDK sign-in, reads, snapshot listeners, writes and error results behind the model; existing Firestore/Storage/Auth are still extensions beyond Realtime Database class examples.
- MapPanel/MapTouchFrameLayout: SupportMapFragment, OnMapReadyCallback, SDK map event handlers, markers/camera and touch dispatch. Bounds, result lines, and scroll interception support this game's UX.
- AdPanel: AdView/AdRequest, named BannerHandler, SDK initialization and lifecycle forwarding; official test IDs retained.
- XML layouts/resources/manifest/Gradle: stable IDs used by handlers, course styles/colors/string resources, permissions and service metadata; no storage/schema/configuration migration.

This review covers the hand-written application source and its view/configuration connections. It does not claim every line or app-specific helper appears verbatim in a slide, or that the instructor has approved all extensions. The requirements for photo sharing and two new UI components still need APIs beyond the lecture demonstrations. Those differences are recorded rather than presented as taught material.

Validation after this follow-up: 32 device tests, 9 live read-only smoke checks, successful build, and zero lint errors. See TESTING.md.

## Explicit getter and syntax follow-up

See [SYNTAX_REVIEW.md](SYNTAX_REVIEW.md) for the updated accessor methods, removed shorthand, and an explicit inventory of remaining language/API extensions. This supersedes earlier references to round copy() and singleton object utilities.

## Constants and ordinary interfaces follow-up

The remaining Difficulty enum and Kotlin functional-interface declarations have been removed from both application and device-test source. Difficulty uses Int constants and explicit storage conversion methods. Model/service callbacks use named classes implementing ordinary interfaces. All 34 device tests pass, including every stored difficulty name and invalid-input rejection.
