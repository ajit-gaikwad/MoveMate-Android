# MoveMate Android app

MoveMate is a native Android shifting checklist built with Kotlin and XML.

## Features
- Add belongings by typing or Android speech recognition.
- Voice phrases such as `Add passport`, `Packed passport`, and `Mark passport packed`.
- Tick items to mark them packed; packed items are struck through.
- All / Pending / Packed filters.
- Live packing progress percentage.
- Offline persistence using Android SharedPreferences.
- Delete individual items.

## Build an APK
1. Install Android Studio (Koala or newer) and Android SDK Platform 35.
2. Open this folder (`MoveMate`) in Android Studio.
3. Allow Gradle sync to finish.
4. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. The debug APK will be at `app/build/outputs/apk/debug/app-debug.apk`.

Command line (with Gradle installed):
```bash
gradle assembleDebug
```

## Voice input
The app launches Android's speech-recognition service. Availability and offline speech support depend on the speech service and language packs installed on the phone. The app itself stores the checklist offline; speech recognition may require a network connection.

## Package
`com.movemate.app`
