# Party-Project

Singroom plays a YouTube karaoke video on your Android phone and sends your phone microphone to a Bluetooth speaker. Stage 2 adds separate song and voice controls.

## Try Stage 2

1. Download [Singroom Stage 2 (0.2.0)](https://github.com/Mriganka69/Party-Project/raw/refs/heads/main/Singroom-Stage-2.apk) on Android 7.0 or newer. Open the APK and choose **Update** if you already have Stage 1.
2. Choose the Bluetooth speaker as your phone’s media output. Start with the speaker volume low.
3. In Singroom, tap the mic and allow microphone access. Say a few words. Raise **Mic gain** gradually, keeping your phone away from the speaker. Tap the mic to stop if you hear feedback.
4. Copy a karaoke video link from YouTube. Tap **+ YouTube**, paste the link, tap **Load video**, then press play in the video. Some videos only play on YouTube. Try another link if embedding is disabled.
5. Adjust **Song** and **Mic gain** independently. For a wider picture, turn the phone sideways before starting. Leaving the app pauses the video and stops the mic.

Mic gain starts at 25% (1×). At 50% it is about 2.5× and at 100% it reaches 16×. The app rounds loud peaks to limit clipping. More gain also increases room noise and feedback. Bluetooth delay varies by phone and speaker.

Video playback requires internet access and Android System WebView. The mic works offline. Singroom processes vocals locally and does not save recordings.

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
