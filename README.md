# Party-Project

Singroom plays a YouTube karaoke video on your Android phone and sends your phone microphone to a Bluetooth or wired speaker. Stage 3 adds a song queue, full-screen video and a mic switch that works while the video plays.

## Install Stage 3

Download [Singroom 0.3.3](./Singroom-Stage-3.apk) on your Android phone and open the APK. Choose **Update** if you have an earlier version. Run **Test delay & echo** after updating to calibrate for the current speaker volume and phone position.

## Run a karaoke session

1. Tap **+ YouTube**, paste a karaoke video link and choose **Load video**. Press Play inside the video. If the video blocks embedding, try another link.
2. Use **Start mic** and **Mute mic** to switch your voice on and off while the video continues. Muting stops capture. Starting again uses your current gain.
3. Tap **+ YouTube** again to enter a second link. Give it a song or singer name if you like, then choose **Add to queue**. **Load now** replaces the current video immediately.
4. Open **Queue** and tap an entry to load it, move it to the front or remove it. The queue holds up to 50 videos for the current session.
5. Tap **Full screen** and turn the phone sideways for a wider picture. **Next** skips to the next queued video. When a video ends, Singroom asks the existing YouTube player to load the next video and waits for the requested video ID before removing it from the queue. If loading fails, open **Queue** to retry or remove it. Tap Play in the player to begin.
6. Use **Exit full screen** or Android Back to return to the mixer. Adjust **Song** and **Mic gain** separately. Leaving the app pauses the player and stops the microphone.

## Test the speaker

1. Connect the speaker as your media output. Keep the phone close to your mouth, with the speaker facing away. Start at a comfortable volume.
2. Start a video with at least 15 seconds of steady playback left. Leave the mic off, scroll down to **Test delay & echo** and choose **Test with song**. If you only see **Start test**, press Play in the video and check the Song slider first.
3. Stay quiet for up to nine tones. During the test Singroom replaces your mic signal with the test tones, so you can keep YouTube playing. You can also use **Quiet test** for a comparison without music.
4. Singroom selects the faster stable setting and turns on Echo guard when it has a clear return. If the result is unclear, lower **Song** and try again. Retest after switching speakers, moving or changing speaker volume.
5. Start the mic with low gain, sing one short phrase and raise the gain gradually. Stop if feedback builds.

## When your voice still comes back late

Singroom starts with a short audio queue even after a cold launch. If the speaker blocks playback, the app discards stale mic samples and smooths the transition back to live vocals. The phone and speaker still add their own delay. The measured delay is the total time for a tone to travel from the phone through the speaker and back to the mic. The requested queue size is only one part of that time.

If your speaker has AUX, connecting a cable from the phone to the speaker gives you another route to test. Select the wired device for media output and use the same delay test. Singroom still requires the phone microphone. If you only have Bluetooth, tap **Mute mic** to keep singing along with the track without a delayed amplified copy.

## How to read the test

Singroom compares Android’s default queue with a 60 ms Bluetooth request. When that pass produces a reliable return, it also tries 40 ms. On a wired connection it compares the default with a 15 ms request. Android may adjust these requests to the hardware minimum. A setting with repeated underruns or inconsistent readings is excluded. When two readings differ by less than 3 ms, Singroom favors the larger buffer for stability. The comparison measures a round trip, including speaker and room delay. It does not measure the speaker’s Bluetooth delay separately.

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
