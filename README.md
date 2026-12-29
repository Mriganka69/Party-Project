# Party-Project

Singroom plays a YouTube karaoke video on your Android phone and sends your phone microphone to a Bluetooth speaker. Stage 3 adds a song queue, full-screen video and a mic switch that works while the video plays.

## Install Stage 3

Download [Singroom 0.3.1](./Singroom-Stage-3.apk) on your Android phone and open the APK. Choose **Update** if you have an earlier version. Run **Test delay & echo** after updating to calibrate for the current speaker volume and phone position.

## Run a karaoke session

1. Tap **+ YouTube**, paste a karaoke video link and choose **Load video**. Press Play inside the video. If the video blocks embedding, try another link.
2. Use **Start mic** and **Mute mic** to switch your voice on and off while the video continues. Muting stops capture. Starting again uses your current gain.
3. Tap **+ YouTube** again to enter a second link. Give it a song or singer name if you like, then choose **Add to queue**. **Load now** replaces the current video immediately.
4. Open **Queue** and tap an entry to load it, move it to the front or remove it. The queue holds up to 50 videos for the current session.
5. Tap **Full screen** and turn the phone sideways for a wider picture. **Next** skips to the next queued video. When a video ends, Singroom asks the existing YouTube player to load the next video and waits for the requested video ID before removing it from the queue. If loading fails, open **Queue** to retry or remove it. Tap Play in the player to begin.
6. Use **Exit full screen** or Android Back to return to the mixer. Adjust **Song** and **Mic gain** separately. Leaving the app pauses the player and stops the microphone.

## Test the speaker

1. Select the Bluetooth speaker for media playback. Set a comfortable volume. Keep the phone close to your mouth and aim the speaker away from the phone.
2. With the mic off, scroll to **Test delay & echo**, tap **Start test** and grant microphone access. Stay quiet for six short tones, about eight seconds. Tap the mic to cancel.
3. Read the Stage 2 and short buffer times in milliseconds. Send a screenshot of both readings along with the phone and speaker models if the delay is distracting. If the result is unclear, retry in a quieter room.
4. Tap the mic and say one word, then listen for repeats. Raise mic gain gradually. Stop if feedback builds. Repeat the test after moving, reconnecting or changing speaker volume.

## How to read the test

The phone plays three sweeps per setting and listens for each return without forwarding the microphone. The readings estimate the time through the audio pipeline, speaker, room and phone mic. They include Bluetooth buffering. A shorter app buffer can only reduce part of that time. Each run compares the default audio queue against a request for a 60 ms queue. Android can clamp the requested size. A setting that repeatedly runs out of audio is excluded. One inconsistent tone is allowed when the other two agree within 20 ms and the third is outside both readings. The app compares consistent returns and keeps Stage 2 timing when both readings are available and the advantage is under 3 ms.

A successful test turns on Echo guard. Singroom estimates how much speaker sound comes back, caps mic gain and reduces output when the detected mic level matches a predicted repeat. This can soften quiet vocals. The test runs locally in memory. Results apply to the current speaker and setup. The first delayed copy can still be audible even if the repeats stop.

Mic gain starts at 25% (1×). At 50% it is about 2.5× and the uncalibrated maximum is 16×. The app rounds loud peaks to limit clipping. More gain also increases room noise and feedback. Bluetooth delay varies by phone and speaker.

Video playback requires internet access and Android System WebView. The mic works offline. Singroom processes vocals locally and does not save recordings.

## Check the player

Run `node checks/player-queue.cjs` to exercise the embedded player callback with a simulated YouTube player. The test checks that the player ignores an old video ID and confirms the requested one.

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
