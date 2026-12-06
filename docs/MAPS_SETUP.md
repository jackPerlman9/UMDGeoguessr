# Google Maps for UMD College Park

The single app uses the Google Maps SDK for Android for guesses, results, and photo submission. Run **debug** in Android Studio. Its package is `edu.umd.geoguessr`.

The map centers on latitude 38.9869, longitude -76.9426. Pan and zoom, then tap the map or a building label to place a pin. The game bounds are approximately 38.975–39.002 north and -76.957–-76.925 east; these are gameplay limits, not an official campus boundary.

## Current correction

On December 6, 2026, the Maps key was found to authorize only the retired demo package. With the owner's approval, its Android restriction was changed to `edu.umd.geoguessr` with this Mac's debug certificate:

```text
A8:E5:20:4A:13:44:56:B5:C7:E4:69:6A:46:EE:7C:2F:AB:04:7C:C4
```

This preserves the key and existing API restrictions. Cloud changes may take up to five minutes to take effect. Restart the app after propagation. Firebase configuration is separate from the Maps key.

## Set up another computer

1. In Google Cloud, enable Maps SDK for Android in the project containing the Maps key and complete the required Maps billing setup.
2. Under APIs & Services → Credentials, open the Maps key. Keep application restrictions set to Android apps.
3. Run `./gradlew :app:signingReport` with Android Studio's bundled JDK. Add package `edu.umd.geoguessr` with that computer's debug SHA-1. For release distribution, add the release signing certificate separately.
4. Ensure the API restrictions permit Maps SDK for Android.
5. Copy `secrets.properties.example` to `secrets.properties` if needed, and set `MAPS_API_KEY=YOUR_ANDROID_MAPS_API_KEY` without quotes. Do not replace it with a Firebase API key.
6. Sync Gradle, run **debug**, and open **Submit a campus photo** to verify the map even before the database contains challenges.

A setup message means the manifest key is blank. A gray map can mean a package/SHA-1 mismatch, SDK/billing setup issue, or network failure. Check Logcat for Maps authorization errors. Rebuild after changing local properties because the key is inserted into the manifest at build time. A key-restriction change in Cloud does not require changing the app's key.

[Official setup guide](https://developers.google.com/maps/documentation/android-sdk/get-api-key) · [Troubleshooting](https://developers.google.com/maps/documentation/android-sdk/start)
