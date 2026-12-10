# Set up the project on a teammate's computer

This repository contains one Kotlin/XML Android app: UMD Geoguessr. Everyone uses the same Firebase project, `umdgeoguessr`, so photos submitted by one group member are available to the others. The application ID is `edu.umd.geoguessr`.

## Get the source from GitHub

1. Accept the private-repository invitation while signed in to your own GitHub account. A private repository link only works for people who have access.
2. Install Android Studio. On its welcome screen select **Get from VCS** or **Clone Repository**, choose Git, and paste this repository's HTTPS URL from GitHub's **Code** button. You can also use **Code → Download ZIP**, extract it, and open the extracted folder, but cloning lets you pull updates and share changes.
3. Open the folder containing `settings.gradle.kts`, `gradlew`, and `app/`.

Repository: [jackPerlman9/UMDGeoguessr](https://github.com/jackPerlman9/UMDGeoguessr). To clone from a terminal after accepting the invitation:

```sh
git clone https://github.com/jackPerlman9/UMDGeoguessr.git
```

## Add local configuration

The repository intentionally excludes the following local files. Obtain the two service configuration files from the project owner through your group's private sharing channel; do not paste keys into issues, commits, or pull requests.

- **`app/google-services.json`**: Use the Android client configuration for package `edu.umd.geoguessr` in the group's existing `umdgeoguessr` Firebase project. Copy it into the `app` folder with this exact filename. Do not create a separate Firebase project for each teammate.
- **`secrets.properties`**: Copy `secrets.properties.example` in the project root to this filename. Set `MAPS_API_KEY` to the group's Maps SDK for Android key. Leave the optional legacy `FIREBASE_*` entries blank; Firebase reads `app/google-services.json` automatically.
- **`local.properties`**: Android Studio creates this for your local Android SDK installation. Do not copy the owner's Mac SDK path onto another computer.

Firebase client configuration is not an Admin SDK credential. Never add a service-account file or private signing key to the Android app.

## Authorize Maps on your computer

Each computer normally has its own debug signing certificate. A key that works on the owner's emulator can show a gray map on another teammate's build until that certificate is authorized.

1. In Android Studio select its bundled JDK for Gradle, let the project sync, and install the requested Android SDK components. The project compiles against Android API 37; it runs on Android 7.0/API 24 or newer.
2. Run `./gradlew :app:signingReport` in the project terminal on macOS/Linux, or `gradlew.bat :app:signingReport` on Windows.
3. Send the **debug SHA-1** to the project owner. The SHA-1 is a certificate fingerprint, not your private signing key. Do not share your debug keystore.
4. The owner adds an Android application restriction to the existing Maps key for **`edu.umd.geoguessr` + your SHA-1**, retaining the other group members' entries and the API restrictions. Allow the Cloud setting time to propagate, then restart the app.

Teammates do not need Firebase console administrator access just to run the app. It signs players in anonymously, and its published rules control data access. Keep database/rule administration with the project owner unless the group deliberately assigns another administrator.

## Run the app

1. Use a Google Play/Google APIs emulator image with Google Play services and internet access, or connect an Android phone with USB debugging enabled.
2. Select the **app** run configuration and the **debug** build variant. There are no demo/live flavors.
3. Press **Run**. Open Easy to see the existing photo challenge, or submit another campus photo using its actual location on the map.

GitHub stores source code. An Android phone installs a built APK; downloading the source ZIP onto a phone does not install the app. To install on a phone, run it from Android Studio with the phone connected. The owner can also distribute a built debug APK privately; an APK built on the owner's computer uses the owner's already-authorized debug certificate.

## Pull changes and contribute

Pull `main` before starting work. Create a branch for your change, commit only relevant source changes, push the branch, and open a pull request. Keep Firebase reads and writes behind the model's repository interface.

```sh
git switch main
git pull
git switch -c feature/your-change
```

Before opening a pull request, run these checks from the project root:

```sh
./gradlew :app:assembleDebug :app:lintDebug
# With a running emulator, run the 34 model/compatibility tests:
./gradlew :app:connectedDebugAndroidTest
```

Use `gradlew.bat` on Windows. Generated APKs and reports are outside the source checkout; `./gradlew -q :app:printBuildDirectory` prints their location. The APK is under that directory's `outputs/apk/debug/`.

Do not redeploy Firebase rules to fix an Android build problem. Maps setup, local SDK setup, and Firebase data permissions are separate concerns. See [MAPS_SETUP.md](MAPS_SETUP.md), [FIREBASE_SETUP.md](FIREBASE_SETUP.md), and [TESTING.md](TESTING.md) for details.
