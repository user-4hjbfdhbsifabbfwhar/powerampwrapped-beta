# Poweramp Wrapped

Companion Android app (Kotlin + Compose) that logs Poweramp playback via its broadcast API
(com.maxmpz.audioplayer.TRACK_CHANGED / STATUS_CHANGED) and shows a swipeable year-in-review.

Build: open in Android Studio (Ladybug+), let Gradle sync, run on a device.
Open the app once so the logging service starts, then use Poweramp normally.
Disable battery optimization for the app so Android doesn't kill the service.

## No PC / no Android Studio
1. Create a GitHub repo and upload this folder's contents (keep the .github folder).
2. Open the Actions tab, run "Build APK", then download the `poweramp-wrapped-apk` artifact.
3. Unzip it on your phone, install app-debug.apk (allow "install unknown apps"), open it once.
