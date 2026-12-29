# Party-Project

Singroom is an Android karaoke app in development. Stage 1 sends live vocals from the phone microphone to a Bluetooth media speaker. YouTube playback and recording are planned for later stages.

## Try Stage 1

Version 0.1.1 fixes a crash when Android loads the microphone button. If you installed 0.1, download the APK again and choose **Update**.

1. Download [Singroom-Stage-1.apk](https://github.com/Mriganka69/Party-Project/raw/refs/heads/main/Singroom-Stage-1.apk) on an Android 7.0 or newer phone and open it to install the debug build.
2. Pair a Bluetooth speaker and select it for media playback. Start with the speaker volume low.
3. Open Singroom, tap the microphone and allow microphone access. Speak or sing with the phone away from the speaker. Raise the mic volume gradually.
4. Tap again to stop. Leaving the app or disconnecting the speaker also stops the mic.

Bluetooth delay varies by phone and speaker. Try a short phrase before turning up the volume. If you hear feedback, tap stop and move farther from the speaker.

## Build from source

Open the project in Android Studio with JDK 17 and Android SDK Platform 35 installed. Sync Gradle, then run the app on a phone. To build and check the project in PowerShell with the Android SDK configured, run

```powershell
.\gradlew.bat assembleDebug lintDebug testDebugUnitTest
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. To run the audio checks with JDK 17 on your PATH, use

```powershell
javac -d app/build/checks app/src/main/java/app/singroom/mic/Voice.java checks/VoiceTest.java
java -ea -cp app/build/checks app.singroom.mic.VoiceTest
```
