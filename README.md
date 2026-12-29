# Party-Project

Singroom plays a YouTube karaoke video on your Android phone and sends your phone microphone to a Bluetooth speaker. Version 0.2.4 adds a delay comparison and calibrated protection against repeating vocals.

## Test the speaker

1. Download [Singroom 0.2.4](./Singroom-Echo-0.2.4.apk) on your Android phone. Open the APK and choose **Update** if you already have Stage 2.
2. Select the Bluetooth speaker for media playback. Set a comfortable volume. Keep the phone close to your mouth and aim the speaker away from the phone.
3. With the mic off, scroll to **Test delay & echo**, tap **Start test** and grant microphone access. Stay quiet for six short tones, about eight seconds. Tap the mic to cancel.
4. Read the Stage 2 and short buffer times in milliseconds. Send a screenshot of both readings along with the phone and speaker models if the delay is distracting. If the result is unclear, retry in a quieter room.
5. Tap the mic and say one word, then listen for repeats. Raise mic gain gradually. Stop if feedback builds. Repeat the test after moving, reconnecting or changing speaker volume.

## How to read the test

The phone plays three sweeps per setting and listens for each return without forwarding the microphone. The readings estimate the time through the audio pipeline, speaker, room and phone mic. They include Bluetooth buffering. A shorter app buffer can only reduce part of that time. Each run compares the default audio queue against a request for a 60 ms queue. Android can clamp the requested size. A setting that repeatedly runs out of audio is excluded. One inconsistent tone is allowed when the other two agree within 20 ms and the third is outside both readings. The app compares consistent returns and keeps Stage 2 timing when both readings are available and the advantage is under 3 ms.

A successful test turns on Echo guard. Singroom estimates how much speaker sound comes back, caps mic gain and reduces output when the detected mic level matches a predicted repeat. This can soften quiet vocals. The test runs locally in memory. Results apply to the current speaker and setup. The first delayed copy can still be audible even if the repeats stop.

## Sing with YouTube

1. Tap the mic after the test to start live vocals.
2. Copy a karaoke video link from YouTube. Tap **+ YouTube**, paste the link, tap **Load video**, then press play in the video. Some videos only play on YouTube. Try another link if embedding is disabled.
3. Adjust **Song** and **Mic gain** independently. For a wider picture, turn the phone sideways before starting. Leaving the app pauses the video and stops the mic.

Mic gain starts at 25% (1×). At 50% it is about 2.5× and the uncalibrated maximum is 16×. The app rounds loud peaks to limit clipping. More gain also increases room noise and feedback. Bluetooth delay varies by phone and speaker.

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
