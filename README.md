# Mr Gun Bot — Android diagnostic prototype v0.7

Target device: Realme 11 (Android 11+).

## What this test build does
- Uses Android Accessibility Service screenshot capture.
- Runs ML Kit OCR to recognize broad screen labels.
- Proposes possible white head regions and tracks them across frames.
- Writes detected screen state, candidate coordinates and confidence values to Android logcat.
- Restricts accessibility events to the Mr Gun package and enables window inspection.

## Important
This is a diagnostic prototype, not a finished autonomous player. The visual detector has not yet been validated on the Realme 11 against live gameplay. False head detections are possible. Boss handling, roulette selection and automatic restart are not implemented. Do not treat this build as a reliable player or leave any experimental touch automation armed.

## Install and test
1. Download the `MrGunBot-debug-apk` artifact from the latest completed GitHub Actions run.
2. Install the APK on the Realme 11.
3. Open Mr Gun Bot and enable its Accessibility Service in Android Settings.
4. Open Mr Gun and play a short test round.
5. For diagnostic output, connect the phone to a computer with Android platform-tools and run:
   `adb logcat -s MrGunBot`

GitHub Actions builds a debug APK on pushes to `main`. A queued or running workflow does not yet have a downloadable APK.
