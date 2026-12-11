# UMD Geoguessr

A Kotlin/XML Android app with four screens, Model–View–Controller architecture, and an AppCompat/Material Views setup aligned with the class examples.

Private group repository: [jackPerlman9/UMDGeoguessr](https://github.com/jackPerlman9/UMDGeoguessr).

## Start here

**Joining the group? Start with [TEAM_SETUP.md](docs/TEAM_SETUP.md)** for GitHub access, Android Studio setup, the two local configuration files, and Maps authorization on your computer.

Open this directory in Android Studio, sync Gradle, select **debug** in Build Variants, and run the **app** configuration. The project now builds one Firebase-backed application, package `edu.umd.geoguessr`. The former demo and live flavors have been removed. Existing Firebase-app data is preserved because its package and signing certificate are unchanged.

The app uses Google Maps centered on **University of Maryland, College Park**, Firebase anonymous player IDs, Firestore challenges and scores, Cloud Storage photos, and a Google test banner. Difficulty, sound, and the current round persist locally. There are no built-in sample challenges: upload campus photos to populate the game.

Follow [MAPS_SETUP.md](docs/MAPS_SETUP.md) and [FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md) for configuration. The current Maps key must authorize `edu.umd.geoguessr` and your debug SHA-1. The older Word guide is retained under `docs/archive/` for its original architecture and rubric discussion; use the current Markdown guides for build and service setup.

For a code walkthrough and presentation notes, see [CLASS_ALIGNMENT.md](docs/CLASS_ALIGNMENT.md) and the [course slide review](docs/COURSE_SLIDE_ALIGNMENT.md). Activities now use named `GameHandler`, `ButtonHandler`, and result handlers following the implement/create/register pattern. Activities use `findViewById`, maps use `SupportMapFragment`, and photo selection uses an Activity Result launcher.

## Files to edit

```text
app/src/main/java/edu/umd/geoguessr/
  GeoApplication.kt                 shared model creation
  controller/
    BaseActivity.kt                 navigation and screen insets
    ChallengesActivity.kt           difficulty listener and challenge list
    GuessActivity.kt                photo, map selection, round progress
    ResultsActivity.kt              shared result and total
    SubmitActivity.kt               document chooser and submission actions
  model/
    GameTypes.kt                    data classes, scoring, interfaces
    GameModel.kt                    game rules, application state, observers
    LocalStores.kt                  preference and round persistence
    PhotoModel.kt                   image loading, orientation, JPEG import
app/src/main/res/
  layout/activity_*.xml              four XML views
  layout/view_campus_map.xml         shared map-fragment container
  values/                           labels, colors, and theme
  drawable/ic_map_pin.xml            original marker artwork
  mipmap-*/                         launcher icon variants
app/src/main/java/.../platform/MapPanel.kt  shared Google Map of UMD College Park
app/src/main/java/.../platform/      Firebase repository, service creation, and test ad
app/src/main/AndroidManifest.xml     Maps/test-ad metadata and network permissions
gradle/libs.versions.toml            dependency and plugin versions
firebase/                           Firestore and Storage rules and indexes
secrets.properties.example           configuration template
docs/FILE_MAP.md                     complete source and configuration list
```

Controllers register UI listeners, send changes to `GameModel`, and render model state. XML files define views. The model owns game state and uses private repository/store dependencies for reads and writes. `PhotoModel` owns image I/O. Firebase calls do not appear in the controllers. The platform package contains service adapters, including the implementation of the model's repository interface.

## Configure the live services

1. Follow [FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md) for the current setup status and remaining steps. Firebase shares campus photos and locations between phones and saves each player's scores.
2. Register Android package `edu.umd.geoguessr` in Firebase and place its downloaded configuration at `app/google-services.json`. The app uses that file automatically; manual `FIREBASE_*` properties are optional legacy settings.
3. Enable Anonymous Authentication and create a standard Firestore database, then publish `firebase/firestore.rules`. These steps were completed for `umdgeoguessr` on December 6, 2026. The owner enabled Blaze, the default Storage bucket was created in `us-east1`, and `firebase/storage.rules` were published. The first real photo upload and subsequent image loading are verified.
4. Enable Maps SDK for Android in Google Cloud. Create an Android-restricted API key using the SHA-1 from `./gradlew :app:signingReport`. Authorize `edu.umd.geoguessr` for the debug build. Add it as `MAPS_API_KEY` in the properties file and rebuild. See [MAPS_SETUP.md](docs/MAPS_SETUP.md).
5. Run **debug**. Set a difficulty, submit real campus photos with map locations, and test synchronization on a second install. The results screen already uses Google's test app and banner IDs.

Do not commit filled configuration files. Client API configuration is included in APKs; Firebase rules provide database access control. Never put an Admin SDK credential or service-account JSON in this app.

## Build

On this Mac, set JAVA_HOME to `/Applications/Android Studio.app/Contents/jbr/Contents/Home`, then run:

```sh
./gradlew :app:assembleDebug
./gradlew :app:lintDebug
```

Generated test source, test scripts, and saved test reports were removed at the group's request. The Google test banner remains part of the app because it fulfills the advertising requirement.

Plugin and library versions are organized in `gradle/libs.versions.toml`. The toolchain remains AGP 9.4.1, Gradle 9.6.0, and Kotlin 2.5.0. Minimum API is 24 and compile/target API is 37.

## Generated build files

Gradle now places compiled resources, classes, APKs, and reports under its local user-home cache, outside Documents. This avoids reading the numbered duplicates that repeatedly appeared in the previous `app/build` folder, including `ic_map_pin 2.xml` and duplicate class files. The source icon is valid and does not need renaming. The origin of those duplicated generated files has not been confirmed.

Android Studio and `./gradlew :app:installDebug` use the configured output directory automatically. To locate it, run:

```sh
./gradlew -q :app:printBuildDirectory
```

The printed directory contains `outputs/apk/debug/`. After pulling this configuration change into an open Android Studio project, sync Gradle before running the app again.

## Next group work

Upload more campus photos; test two-device synchronization and additional denied-access rule cases; review empty and offline states; collect rubric evidence; and add actual group participation percentages. The Word guide and test report distinguish verified starter behavior from service checks still requiring your account.

Keep future reads and writes behind the model interfaces. Add moderation and server-verified scoring before using this as a public competitive game. The current client-computed scores and anonymous identities are intended for the course starter.
